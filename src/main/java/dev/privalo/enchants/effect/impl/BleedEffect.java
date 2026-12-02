package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.effect.InternalDamage;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Map;

/** Damage over time: "damage" every "interval" seconds, "hits" times (stops if the target dies or leaves). */
public final class BleedEffect implements EnchantEffect {

    private static final Particle.DustOptions BLOOD = new Particle.DustOptions(Color.fromRGB(0x99, 0x1B, 0x1B), 1.2f);

    private final Scaled damage;
    private final Scaled hits;
    private final double interval;

    public BleedEffect(ConfigurationSection section) {
        this.damage = Scaled.read(section, "damage", 1);
        this.hits = Scaled.read(section, "hits", 3);
        this.interval = section.getDouble("interval", 1);
        if (damage.base() <= 0 || hits.base() < 1) {
            throw new IllegalArgumentException("damage debe ser > 0 y hits >= 1");
        }
        if (interval < 0.25 || interval > 10) {
            throw new IllegalArgumentException("interval debe estar entre 0.25 y 10 segundos");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        LivingEntity target = context.target();
        Player holder = context.player();
        if (target == null || target.isDead() || target.equals(holder)) {
            return false;
        }
        double amount = damage.at(level);
        int total = Math.max(1, hits.intAt(level));
        long period = Math.max(5, Math.round(interval * 20));
        new BukkitRunnable() {
            private int done;

            @Override
            public void run() {
                if (done++ >= total || !target.isValid() || target.isDead()) {
                    cancel();
                    return;
                }
                target.getWorld().spawnParticle(Particle.DUST, target.getLocation().add(0, 1, 0), 8, 0.3, 0.4, 0.3, 0, BLOOD);
                InternalDamage.deal(target, amount, holder.isOnline() ? holder : null);
            }
        }.runTaskTimer(JavaPlugin.getProvidingPlugin(BleedEffect.class), period, period);
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("damage", damage.text(level));
        out.put("hits", hits.text(level));
        out.put("interval", dev.privalo.enchants.util.Text.number(interval));
        out.put("total", dev.privalo.enchants.util.Text.number(damage.at(level) * Math.max(1, hits.intAt(level))));
    }
}
