package dev.privalo.enchants.listener;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.enchant.EnchantService;
import dev.privalo.enchants.enchant.ItemEnchants;
import dev.privalo.enchants.gui.Menu;
import dev.privalo.enchants.gui.menus.DisenchantMenu;
import dev.privalo.enchants.gui.menus.EnchantMenu;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Item-side interactions: enchanting/disenchanting blocks, drag-and-drop of books onto items, and lore repair
 * when another plugin rewrote an item's lore.
 */
public final class ItemListener implements Listener {

    private final RadiantEnchants plugin;

    public ItemListener(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    // ── configurable blocks ──

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null) {
            return;
        }
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        if (plugin.disabledWorld(block.getWorld())) {
            return;
        }
        if (matches(player, block, "table") && player.hasPermission("radiantenchants.table")) {
            event.setCancelled(true);
            new EnchantMenu(plugin, player, 0, null).open();
        } else if (matches(player, block, "disenchant") && player.hasPermission("radiantenchants.disenchant")) {
            event.setCancelled(true);
            new DisenchantMenu(plugin, player).open();
        }
    }

    /** table.block / disenchant.block ("NONE" disables it) and their require-sneak option. */
    private boolean matches(Player player, Block block, String section) {
        Material material = Material.matchMaterial(plugin.getConfig().getString(section + ".block", "NONE"));
        if (material == null || block.getType() != material) {
            return false;
        }
        return !plugin.getConfig().getBoolean(section + ".require-sneak", true) || player.isSneaking();
    }

    // ── drag-and-drop books ──

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBookDrop(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !plugin.getConfig().getBoolean("books.drag-and-drop", true)) {
            return;
        }
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory().getType() != InventoryType.PLAYER
                || event.getView().getTopInventory().getHolder(false) instanceof Menu) {
            return;
        }
        ItemStack cursor = event.getCursor();
        ItemStack target = event.getCurrentItem();
        ItemEnchants.BookData book = plugin.items().bookData(cursor);
        if (book == null || target == null || target.getType().isAir() || plugin.items().isBook(target)) {
            return;
        }
        event.setCancelled(true);
        if (!player.hasPermission("radiantenchants.books")) {
            plugin.msg().send(player, "no-permission");
            return;
        }
        if (cursor.getAmount() != 1) {
            plugin.msg().send(player, "book-stacked");
            return;
        }
        if (plugin.disabledWorld(player.getWorld())) {
            plugin.msg().send(player, "disabled-world");
            return;
        }
        if (plugin.service().applyBook(player, target, book) != EnchantService.Outcome.REJECTED) {
            event.setCurrentItem(target.getAmount() <= 0 ? null : target);
            event.getView().setCursor(null);
        }
        player.updateInventory();
    }

    // ── lore repair ──

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            for (ItemStack item : player.getInventory().getContents()) {
                repair(item);
            }
        }, 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        repair(event.getPlayer().getInventory().getItem(event.getNewSlot()));
    }

    private void repair(ItemStack item) {
        if (item != null && !item.getType().isAir() && plugin.items().loreOutdated(item)) {
            plugin.items().refreshLore(item);
        }
    }
}
