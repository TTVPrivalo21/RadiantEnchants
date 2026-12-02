package dev.privalo.enchants.listener;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.InternalDamage;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.enchant.Keys;
import dev.privalo.enchants.enchant.Trigger;
import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** ATTACK, PROJECTILE_HIT, DEFEND, HURT, KILL and FATAL triggers. */
public final class CombatListener implements Listener {

    private final RadiantEnchants plugin;

    public CombatListener(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    /** Copies the bow/crossbow enchantments to the arrow, so they still count if the player switches items. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player) || !(event.getProjectile() instanceof Projectile projectile)) {
            return;
        }
        Map<String, Integer> enchants = plugin.items().raw(event.getBow());
        if (enchants.isEmpty()) {
            return;
        }
        StringBuilder encoded = new StringBuilder();
        for (Map.Entry<String, Integer> entry : enchants.entrySet()) {
            if (!encoded.isEmpty()) {
                encoded.append(',');
            }
            encoded.append(entry.getKey()).append(':').append(entry.getValue());
        }
        projectile.getPersistentDataContainer().set(Keys.PROJECTILE, PersistentDataType.STRING, encoded.toString());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (InternalDamage.active() || !(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }
        Entity damager = event.getDamager();
        // ── attacker side ──
        if (damager instanceof Player attacker && attack(event.getCause()) && plugin.engine().active(attacker)) {
            ItemStack hand = attacker.getInventory().getItemInMainHand();
            Map<EnchantDefinition, Integer> enchants = plugin.engine().collect(Trigger.ATTACK, hand);
            fireDamage(event, attacker, victim, Trigger.ATTACK, enchants, List.of(hand));
        } else if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter
                && !shooter.equals(victim) && plugin.engine().active(shooter)) {
            List<ItemStack> sources = projectile instanceof Trident trident ? List.of(trident.getItemStack()) : List.of();
            fireDamage(event, shooter, victim, Trigger.PROJECTILE_HIT, projectileEnchants(projectile), sources);
        }
        // ── defender side ──
        if (victim instanceof Player defender && plugin.engine().active(defender)) {
            LivingEntity attacker = attacker(damager);
            if (attacker != null && !attacker.equals(defender)) {
                List<ItemStack> worn = defense(defender);
                Map<EnchantDefinition, Integer> enchants = plugin.engine().collect(Trigger.DEFEND, worn.toArray(ItemStack[]::new));
                fireDamage(event, defender, attacker, Trigger.DEFEND, enchants, worn);
            }
        }
    }

    /** Armor plus a raised shield (main or off hand): the pieces that defend the player. */
    private static List<ItemStack> defense(Player player) {
        PlayerInventory inventory = player.getInventory();
        List<ItemStack> items = new ArrayList<>(Arrays.asList(armor(inventory)));
        if (player.isBlocking()) {
            ItemStack main = inventory.getItemInMainHand();
            items.add(main.getType() == Material.SHIELD ? main : inventory.getItemInOffHand());
        }
        return items;
    }

    private void fireDamage(EntityDamageByEntityEvent event, Player player, LivingEntity other, Trigger trigger,
                            Map<EnchantDefinition, Integer> enchants, List<ItemStack> sources) {
        if (enchants.isEmpty()) {
            return;
        }
        EffectContext context = new EffectContext(player, trigger, false).target(other).damage(event.getDamage())
                .cause(event.getCause()).sources(sources);
        plugin.engine().fire(context, enchants);
        if (Math.abs(context.damage() - event.getDamage()) > 1.0E-6) {
            event.setDamage(context.damage());
        }
    }

    private static boolean attack(EntityDamageEvent.DamageCause cause) {
        return cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK || cause == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK;
    }

    private static LivingEntity attacker(Entity damager) {
        if (damager instanceof LivingEntity living) {
            return living;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof LivingEntity shooter) {
            return shooter;
        }
        return null;
    }

    /** Enchantments of the launcher: a thrown trident carries its own item, arrows carry the copy made when shot. */
    private Map<EnchantDefinition, Integer> projectileEnchants(Projectile projectile) {
        if (projectile instanceof Trident trident) {
            return plugin.engine().collect(Trigger.PROJECTILE_HIT, trident.getItemStack());
        }
        Map<EnchantDefinition, Integer> out = new LinkedHashMap<>();
        if (!(projectile instanceof AbstractArrow)) {
            return out;
        }
        String encoded = projectile.getPersistentDataContainer().get(Keys.PROJECTILE, PersistentDataType.STRING);
        if (encoded == null || encoded.isBlank()) {
            return out;
        }
        for (String part : encoded.split(",")) {
            String[] pair = part.split(":");
            if (pair.length != 2) {
                continue;
            }
            EnchantDefinition definition = plugin.registry().get(pair[0]);
            if (definition == null || !definition.triggers().contains(Trigger.PROJECTILE_HIT)) {
                continue;
            }
            if (pair[1].matches("\\d{1,3}")) {
                out.put(definition, Math.max(1, Math.min(Integer.parseInt(pair[1]), definition.maxLevel())));
            }
        }
        return out;
    }

    static ItemStack[] armor(PlayerInventory inventory) {
        return new ItemStack[]{inventory.getHelmet(), inventory.getChestplate(), inventory.getLeggings(), inventory.getBoots()};
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || killer.equals(event.getEntity()) || !plugin.engine().active(killer)) {
            return;
        }
        ItemStack weapon = killer.getInventory().getItemInMainHand();
        Map<EnchantDefinition, Integer> enchants = plugin.engine().collect(Trigger.KILL, weapon);
        if (enchants.isEmpty()) {
            return;
        }
        List<ItemStack> drops = event.getDrops();
        EffectContext context = new EffectContext(killer, Trigger.KILL, false)
                .target(event.getEntity()).drops(drops).exp(event.getDroppedExp()).sources(List.of(weapon));
        plugin.engine().fire(context, enchants);
        int exp = context.exp();
        // a killed player's inventory is never duplicated: copies only apply to mob loot
        if (context.extraDrops() > 0 && !(event.getEntity() instanceof Player)) {
            List<ItemStack> copies = new ArrayList<>();
            for (ItemStack drop : drops) {
                if (drop != null && drop.getType() != Material.AIR) {
                    for (int i = 0; i < context.extraDrops(); i++) {
                        copies.add(drop.clone());
                    }
                }
            }
            drops.addAll(copies);
        }
        // a killed player's inventory is PvP loot: telepathy only takes it when the server allows it
        boolean playerLoot = event.getEntity() instanceof Player && !plugin.getConfig().getBoolean("effects.telepathy-player-kills", false);
        if (context.telepathy() && !playerLoot) {
            Iterator<ItemStack> iterator = drops.iterator();
            while (iterator.hasNext()) {
                ItemStack drop = iterator.next();
                if (drop == null || drop.getType() == Material.AIR) {
                    continue;
                }
                Map<Integer, ItemStack> leftover = killer.getInventory().addItem(drop.clone());
                if (leftover.isEmpty()) {
                    iterator.remove();
                } else {
                    drop.setAmount(leftover.values().iterator().next().getAmount());
                }
            }
            if (context.telepathyExp() && exp > 0) {
                killer.giveExp(exp, true);
                exp = 0;
            }
        }
        event.setDroppedExp(exp);
    }

    /**
     * HURT: armor enchantments that react to any damage (falls, fire, explosions, projectiles...). Damage dealt
     * by the plugin itself is ignored so effects cannot feed each other.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (InternalDamage.active() || !(event.getEntity() instanceof Player player) || !plugin.engine().active(player)) {
            return;
        }
        List<ItemStack> worn = defense(player);
        Map<EnchantDefinition, Integer> enchants = plugin.engine().collect(Trigger.HURT, worn.toArray(ItemStack[]::new));
        if (enchants.isEmpty()) {
            return;
        }
        EffectContext context = new EffectContext(player, Trigger.HURT, false).damage(event.getDamage())
                .cause(event.getCause()).sources(worn);
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            context.target(attacker(byEntity.getDamager()));
        }
        plugin.engine().fire(context, enchants);
        if (Math.abs(context.damage() - event.getDamage()) > 1.0E-6) {
            event.setDamage(Math.max(0, context.damage()));
        }
    }

    /** FATAL: armor enchantments that can prevent a death (phoenix_save). Vanilla totems in hand take precedence. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFatal(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !plugin.engine().active(player)) {
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.VOID || event.getCause() == EntityDamageEvent.DamageCause.KILL) {
            return;
        }
        if (event.getFinalDamage() < player.getHealth() + player.getAbsorptionAmount()) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        if (plugin.getConfig().getBoolean("effects.vanilla-totem-first", true)
                && (inventory.getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || inventory.getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING)) {
            return;
        }
        Map<EnchantDefinition, Integer> enchants = plugin.engine().collect(Trigger.FATAL, armor(inventory));
        if (enchants.isEmpty()) {
            return;
        }
        EffectContext context = new EffectContext(player, Trigger.FATAL, false).damage(event.getFinalDamage())
                .cause(event.getCause()).sources(Arrays.asList(armor(inventory)));
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            context.target(attacker(byEntity.getDamager()));
        }
        plugin.engine().fire(context, enchants);
        if (context.deathPrevented()) {
            event.setCancelled(true);
        }
    }
}
