package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Map;

/** Block drops come out already smelted (the server's furnace recipes, custom ones included). */
public final class AutoSmeltEffect implements EnchantEffect {

    private final boolean smeltExp;

    public AutoSmeltEffect(ConfigurationSection section) {
        this.smeltExp = section.getBoolean("smelt-exp", true);
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        context.smelt(smeltExp);
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("smelt_exp", smeltExp ? "sí" : "no");
    }
}
