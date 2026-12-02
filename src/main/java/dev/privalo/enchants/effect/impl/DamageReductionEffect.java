package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.util.Text;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Map;

/** Reduces the damage the wearer receives from an entity by a percentage (capped at 90%). */
public final class DamageReductionEffect implements EnchantEffect {

    private static final double CAP = 90;

    private final Scaled percent;

    public DamageReductionEffect(ConfigurationSection section) {
        this.percent = Scaled.read(section, "percent", 10);
        if (percent.base() <= 0) {
            throw new IllegalArgumentException("percent debe ser > 0");
        }
    }

    private double reduction(int level) {
        return Math.min(CAP, percent.at(level));
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        if (context.damage() <= 0) {
            return false;
        }
        context.damage(context.damage() * (1 - reduction(level) / 100.0));
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("percent", Text.number(reduction(level)));
    }
}
