package dev.privalo.enchants.enchant;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.data.PlayerData;
import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.util.Fx;
import dev.privalo.enchants.util.Text;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Decides which enchantments activate: trigger filter, activation chance, per-enchantment cooldown and the
 * admin test mode (100% chance, no cooldown). Gives feedback (action bar, sound, particles) and counts activations.
 */
public final class EnchantEngine implements Listener {

    private final RadiantEnchants plugin;
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Set<UUID> testMode = new HashSet<>();

    public EnchantEngine(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    /** Whether effects can run for this player right now (global switch + disabled worlds). */
    public boolean active(Player player) {
        return plugin.getConfig().getBoolean("effects.enabled", true) && !plugin.disabledWorld(player.getWorld());
    }

    /**
     * Enchantments with the trigger found on the given items; when several items carry the same enchantment
     * (two armor pieces) only the highest level counts.
     */
    public Map<EnchantDefinition, Integer> collect(Trigger trigger, ItemStack... items) {
        Map<EnchantDefinition, Integer> out = new LinkedHashMap<>();
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
                continue;
            }
            for (Map.Entry<EnchantDefinition, Integer> entry : plugin.items().active(item).entrySet()) {
                if (entry.getKey().triggers().contains(trigger)) {
                    out.merge(entry.getKey(), entry.getValue(), Math::max);
                }
            }
        }
        return out;
    }

    /** Evaluates every enchantment for the context; returns how many activated. */
    public int fire(EffectContext context, Map<EnchantDefinition, Integer> enchants) {
        int count = 0;
        for (Map.Entry<EnchantDefinition, Integer> entry : enchants.entrySet()) {
            if (tryActivate(context, entry.getKey(), entry.getValue())) {
                count++;
            }
        }
        return count;
    }

    private boolean tryActivate(EffectContext context, EnchantDefinition definition, int level) {
        Player player = context.player();
        boolean test = testing(player);
        if (!definition.conditions().test(context)) {
            return false;
        }
        if (!test) {
            if (cooldownLeft(player, definition.id()) > 0) {
                return false;
            }
            if (ThreadLocalRandom.current().nextDouble(100) >= definition.chance(level)) {
                return false;
            }
        }
        context.current(definition.id());
        if (!definition.effect().apply(context, level)) {
            return false;
        }
        if (!test && definition.cooldownMillis() > 0) {
            cooldowns.computeIfAbsent(player.getUniqueId(), id -> new HashMap<>())
                    .put(definition.id(), System.currentTimeMillis() + definition.cooldownMillis());
        }
        if (context.trigger() != Trigger.PASSIVE && context.trigger() != Trigger.DURABILITY) {
            plugin.data().add(player, PlayerData.Stat.PROCS, 1);
            feedback(context, definition, level);
        }
        return true;
    }

    private void feedback(EffectContext context, EnchantDefinition definition, int level) {
        Player player = context.player();
        if (definition.announce() && plugin.getConfig().getBoolean("effects.proc-actionbar", true)) {
            plugin.msg().sendBar(player, "proc", plugin.items().placeholders(definition, level));
        }
        String sound = definition.sound().isBlank() ? plugin.getConfig().getString("effects.default-sound", "") : definition.sound();
        Fx.sound(player, sound);
        if (plugin.getConfig().getBoolean("effects.particles", true)) {
            Particle particle = Fx.particle(definition.particle());
            LivingEntity target = context.target();
            Location at = (target != null ? target.getLocation() : player.getLocation()).add(0, 1, 0);
            Fx.burst(at, particle, 12);
        }
    }

    /** Milliseconds left on the player's cooldown for an enchantment (0 when ready). */
    public long cooldownLeft(Player player, String id) {
        Map<String, Long> map = cooldowns.get(player.getUniqueId());
        Long until = map == null ? null : map.get(id);
        return until == null ? 0 : Math.max(0, until - System.currentTimeMillis());
    }

    public String cooldownText(Player player, String id) {
        return Text.time((cooldownLeft(player, id) + 999) / 1000);
    }

    public boolean testing(Player player) {
        return testMode.contains(player.getUniqueId());
    }

    /** Toggles admin test mode; returns the new state. */
    public boolean toggleTest(Player player) {
        UUID uuid = player.getUniqueId();
        if (!testMode.remove(uuid)) {
            testMode.add(uuid);
            cooldowns.remove(uuid);
            return true;
        }
        return false;
    }

    /**
     * Forces an enchantment's effect from the admin menu, without a real event: the target is the nearest living
     * entity within 10 blocks. Mining effects only mark themselves (they act when a block is broken).
     *
     * @return true when the effect did something
     */
    public boolean simulate(Player player, EnchantDefinition definition, int level) {
        Trigger trigger = definition.triggers().iterator().next();
        EffectContext context = new EffectContext(player, trigger, true).damage(6);
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (Entity entity : player.getNearbyEntities(10, 6, 10)) {
            if (entity instanceof LivingEntity living && !entity.equals(player) && !living.isDead()) {
                double distance = entity.getLocation().distanceSquared(player.getLocation());
                if (distance < best) {
                    best = distance;
                    nearest = living;
                }
            }
        }
        context.target(nearest);
        context.current(definition.id());
        boolean done = definition.effect().apply(context, level);
        if (done) {
            feedback(context, definition, level);
        }
        return done;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        cooldowns.remove(uuid);
        testMode.remove(uuid);
    }
}
