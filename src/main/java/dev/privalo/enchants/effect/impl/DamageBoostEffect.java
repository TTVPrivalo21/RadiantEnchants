package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Map;

/** Increases the damage of the hit by a percentage, optionally only while the holder is below a health %. */
public final class DamageBoostEffect implements EnchantEffect {

    private final Scaled percent;
    private final Scaled belowHealth;

    public DamageBoostEffect(ConfigurationSection section) {
        this.percent = Scaled.read(section, "percent", 15);
        this.belowHealth = Scaled.read(section, "below-health-percent", 100);
        if (percent.base() <= 0) {
            throw new IllegalArgumentException("percent debe ser > 0");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        Player player = context.player();
        double ratio = player.getHealth() / HealOnHitEffect.maxHealth(player) * 100;
        if (ratio > belowHealth.at(level) || context.damage() <= 0) {
            return false;
        }
        context.damage(context.damage() * (1 + percent.at(level) / 100.0));
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("percent", percent.text(level));
        out.put("below_health", belowHealth.text(level));
    }
}
