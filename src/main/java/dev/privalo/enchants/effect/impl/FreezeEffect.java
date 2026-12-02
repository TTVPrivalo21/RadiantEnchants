package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;

import java.util.Map;

/** Powder-snow freezing: the target shakes, slows down and takes vanilla freeze damage while it lasts. */
public final class FreezeEffect implements EnchantEffect {

    private final Scaled seconds;

    public FreezeEffect(ConfigurationSection section) {
        this.seconds = Scaled.read(section, "seconds", 3);
        if (seconds.base() <= 0) {
            throw new IllegalArgumentException("seconds debe ser > 0");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        LivingEntity target = context.target();
        if (target == null || target.isDead() || target.equals(context.player())) {
            return false;
        }
        // 140 ticks is the vanilla "fully frozen" point; extra seconds keep it frozen for longer
        int ticks = 140 + (int) Math.round(seconds.at(level) * 20);
        if (target.getFreezeTicks() >= ticks) {
            return false;
        }
        target.setFreezeTicks(ticks);
        target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.02);
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("seconds", seconds.text(level));
    }
}
