package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Map;

/** Multiplies the experience dropped by mobs or blocks. */
public final class XpMultiplierEffect implements EnchantEffect {

    private final Scaled multiplier;

    public XpMultiplierEffect(ConfigurationSection section) {
        this.multiplier = Scaled.read(section, "multiplier", 1.5);
        if (multiplier.base() <= 1) {
            throw new IllegalArgumentException("multiplier debe ser > 1");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        if (context.simulated()) {
            context.player().giveExp((int) Math.round(10 * multiplier.at(level)));
            return true;
        }
        if (context.exp() <= 0) {
            return false;
        }
        context.exp((int) Math.round(context.exp() * multiplier.at(level)));
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("multiplier", multiplier.text(level));
    }
}
