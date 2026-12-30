package dev.privalo.enchants.listener;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EffectType;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.enchant.Trigger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * BLOCK_BREAK trigger. The break event decides what happens (experience, veinminer); drops are changed in
 * BlockDropItemEvent, so fortune, silk touch and other plugins' drops are respected before smelting/telepathy.
 * Veinminer breaks the extra blocks one tick later through {@link Player#breakBlock}, so protection plugins
 * are asked about every block and tool durability is used normally.
 */
public final class MiningListener implements Listener {

    private record Pending(UUID player, boolean telepathy, boolean telepathyExp, boolean smelt, boolean smeltExp,
                           int copies, boolean replant) {
    }

    private final RadiantEnchants plugin;
    private final Map<Location, Pending> pending = new HashMap<>();
    private final Set<UUID> veining = new HashSet<>();
    private Map<Material, FurnaceRecipe> smelting;

    public MiningListener(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    /** Recipes may change on reload (datapacks, other plugins): the smelting table is rebuilt lazily. */
    public void reload() {
        smelting = null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (!plugin.engine().active(player)) {
            return;
        }
        ItemStack tool = player.getInventory().getItemInMainHand();
        Map<EnchantDefinition, Integer> enchants = plugin.engine().collect(Trigger.BLOCK_BREAK, tool);
        if (veining.contains(player.getUniqueId())) {
            // blocks broken by a vein or an excavation do not start another one
            enchants.keySet().removeIf(definition -> definition.effectType() == EffectType.VEINMINER
                    || definition.effectType() == EffectType.EXCAVATE);
        }
        if (enchants.isEmpty()) {
            return;
        }
        Block block = event.getBlock();
        EffectContext context = new EffectContext(player, Trigger.BLOCK_BREAK, false).block(block).exp(event.getExpToDrop())
                .sources(List.of(tool));
        plugin.engine().fire(context, enchants);
        int exp = context.exp();
        if (context.telepathy() && context.telepathyExp() && exp > 0) {
            player.giveExp(exp, true);
            exp = 0;
        }
        event.setExpToDrop(exp);
        if (context.telepathy() || context.smelt() || context.extraDrops() > 0 || context.replant()) {
            Location key = block.getLocation();
            pending.put(key, new Pending(player.getUniqueId(), context.telepathy(), context.telepathyExp(), context.smelt(),
                    context.smeltExp(), context.extraDrops(), context.replant()));
            // BlockDropItemEvent fires in this same tick; anything not consumed (drops disabled by others) is dropped
            Bukkit.getScheduler().runTask(plugin, () -> pending.remove(key));
        }
        if (context.replant() && block.getBlockData() instanceof Ageable crop) {
            Ageable young = (Ageable) crop.clone();
            young.setAge(0);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (block.getType().isAir() && young.isSupported(block)) {
                    block.setBlockData(young);
                }
            });
        }
        boolean guarded = veining.contains(player.getUniqueId());
        if (context.veinLimit() > 0 && !guarded) {
            List<Block> vein = vein(block, context.veinFilter(), context.veinLimit());
            if (!vein.isEmpty()) {
                Material toolType = tool.getType();
                Bukkit.getScheduler().runTask(plugin, () -> breakVein(player, toolType, vein, context.veinFilter()));
            }
        } else if (context.area() > 0 && !guarded) {
            List<Block> area = area(player, block, tool, context.area());
            if (!area.isEmpty()) {
                Material toolType = tool.getType();
                Bukkit.getScheduler().runTask(plugin, () -> breakVein(player, toolType, area, material -> !material.isAir()));
            }
        }
    }

    /**
     * Blocks of the square (2·radius+1) around the origin, on the plane the player is looking at: horizontal when
     * looking up or down, vertical otherwise. Only blocks the tool is meant for, never unbreakable ones or containers.
     */
    private static List<Block> area(Player player, Block origin, ItemStack tool, int radius) {
        List<Block> out = new ArrayList<>();
        float pitch = player.getLocation().getPitch();
        boolean horizontal = Math.abs(pitch) > 50;
        BlockFace facing = player.getFacing();
        boolean alongX = facing == BlockFace.NORTH || facing == BlockFace.SOUTH;
        for (int a = -radius; a <= radius; a++) {
            for (int b = -radius; b <= radius; b++) {
                if (a == 0 && b == 0) {
                    continue;
                }
                Block next = horizontal ? origin.getRelative(a, 0, b)
                        : alongX ? origin.getRelative(a, b, 0) : origin.getRelative(0, b, a);
                Material type = next.getType();
                if (type.isAir() || type == Material.BEDROCK || type.getHardness() < 0
                        || next.getState() instanceof Container || !next.isPreferredTool(tool)) {
                    continue;
                }
                out.add(next);
            }
        }
        return out;
    }

    /** Connected blocks (26 neighbours) accepted by the filter, closest first, origin excluded. */
    private static List<Block> vein(Block origin, Predicate<Material> filter, int limit) {
        List<Block> found = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        Deque<Block> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        while (!queue.isEmpty() && found.size() < limit) {
            Block current = queue.poll();
            for (int dx = -1; dx <= 1 && found.size() < limit; dx++) {
                for (int dy = -1; dy <= 1 && found.size() < limit; dy++) {
                    for (int dz = -1; dz <= 1 && found.size() < limit; dz++) {
                        Block next = current.getRelative(dx, dy, dz);
                        if (seen.add(next) && filter.test(next.getType())) {
                            found.add(next);
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return found;
    }

    private void breakVein(Player player, Material toolType, List<Block> blocks, Predicate<Material> filter) {
        if (!player.isOnline()) {
            return;
        }
        UUID uuid = player.getUniqueId();
        veining.add(uuid);
        try {
            for (Block block : blocks) {
                ItemStack tool = player.getInventory().getItemInMainHand();
                if (tool.getType() != toolType || !player.isOnline() || player.isDead()) {
                    break;
                }
                if (filter.test(block.getType())) {
                    player.breakBlock(block);
                }
            }
        } finally {
            veining.remove(uuid);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        Pending result = pending.remove(event.getBlock().getLocation());
        if (result == null || !result.player().equals(event.getPlayer().getUniqueId())) {
            return;
        }
        Player player = event.getPlayer();
        BlockData broken = event.getBlockState().getBlockData();
        if (result.replant()) {
            consumeSeed(event.getItems(), broken.getPlacementMaterial());
        }
        // a placed block that drops itself (silk-touched ores, logs, sugar cane...) is never copied, nor is the seed
        // of a crop that has not grown: only real loot and ripe crops
        boolean crop = isCrop(broken.getMaterial());
        boolean copy = !crop || (broken instanceof Ageable age && age.getAge() >= age.getMaximumAge());
        List<ItemStack> extras = new ArrayList<>();
        double furnaceExp = 0;
        Iterator<Item> iterator = event.getItems().iterator();
        while (iterator.hasNext()) {
            Item entity = iterator.next();
            ItemStack stack = entity.getItemStack();
            if (result.smelt()) {
                FurnaceRecipe recipe = smeltingTable().get(stack.getType());
                if (recipe != null && !stack.hasItemMeta()) {
                    ItemStack smelted = recipe.getResult().clone();
                    smelted.setAmount(Math.min(smelted.getMaxStackSize(), smelted.getAmount() * stack.getAmount()));
                    furnaceExp += recipe.getExperience() * stack.getAmount();
                    stack = smelted;
                    entity.setItemStack(stack);
                }
            }
            if (result.copies() > 0 && copy && (crop || stack.getType() != broken.getMaterial())) {
                for (int i = 0; i < result.copies(); i++) {
                    extras.add(stack.clone());
                }
            }
            if (result.telepathy()) {
                Map<Integer, ItemStack> leftover = player.getInventory().addItem(stack.clone());
                if (leftover.isEmpty()) {
                    iterator.remove();
                } else {
                    entity.setItemStack(leftover.values().iterator().next());
                }
            }
        }
        Location center = event.getBlock().getLocation().add(0.5, 0.5, 0.5);
        for (ItemStack extra : extras) {
            if (result.telepathy()) {
                for (ItemStack rest : player.getInventory().addItem(extra).values()) {
                    center.getWorld().dropItemNaturally(center, rest);
                }
            } else {
                center.getWorld().dropItemNaturally(center, extra);
            }
        }
        if (result.smeltExp() && furnaceExp > 0) {
            int exp = (int) furnaceExp;
            if (ThreadLocalRandom.current().nextDouble() < furnaceExp - exp) {
                exp++;
            }
            if (exp > 0) {
                if (result.telepathy() && result.telepathyExp()) {
                    player.giveExp(exp, true);
                } else {
                    Location at = event.getBlock().getLocation().add(0.5, 0.5, 0.5);
                    int amount = exp;
                    at.getWorld().spawn(at, ExperienceOrb.class, orb -> orb.setExperience(amount));
                }
            }
        }
    }

    /** Replanting costs one seed of the harvest when the drops include it. */
    /** Plants that ripen; sugar cane, cactus, kelp... also have an age but it says nothing about their drops. */
    private static boolean isCrop(Material material) {
        return Tag.CROPS.isTagged(material) || material == Material.NETHER_WART || material == Material.COCOA
                || material == Material.SWEET_BERRY_BUSH;
    }

    private static void consumeSeed(List<Item> items, Material seed) {
        for (Item entity : items) {
            ItemStack stack = entity.getItemStack();
            if (stack.getType() == seed && !stack.hasItemMeta()) {
                if (stack.getAmount() <= 1) {
                    items.remove(entity);
                } else {
                    stack.setAmount(stack.getAmount() - 1);
                    entity.setItemStack(stack);
                }
                return;
            }
        }
    }

    /** Furnace recipes by input material, built from the server's recipes on first use. */
    private Map<Material, FurnaceRecipe> smeltingTable() {
        if (smelting != null) {
            return smelting;
        }
        Map<Material, FurnaceRecipe> table = new EnumMap<>(Material.class);
        Iterator<Recipe> recipes = Bukkit.recipeIterator();
        while (recipes.hasNext()) {
            if (recipes.next() instanceof FurnaceRecipe furnace && furnace.getInputChoice() instanceof RecipeChoice.MaterialChoice choice) {
                for (Material material : choice.getChoices()) {
                    table.putIfAbsent(material, furnace);
                }
            }
        }
        smelting = table;
        return table;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        veining.remove(event.getPlayer().getUniqueId());
    }
}
