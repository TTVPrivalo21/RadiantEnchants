package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;

import java.util.Map;

/** Sets the target on fire for a number of seconds (never shortens an existing fire). */
public final class IgniteEffect implements EnchantEffect {

    private final Scaled seconds;

    public IgniteEffect(ConfigurationSection section) {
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
        int ticks = (int) Math.round(seconds.at(level) * 20);
        if (target.getFireTicks() >= ticks) {
            return false;
        }
        target.setFireTicks(ticks);
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("seconds", seconds.text(level));
    }
}
