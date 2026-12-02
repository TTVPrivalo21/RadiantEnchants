package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Map;

/** Sends block or mob drops straight to the inventory (what does not fit falls at the player's feet). */
public final class TelepathyEffect implements EnchantEffect {

    private final boolean includeExp;

    public TelepathyEffect(ConfigurationSection section) {
        this.includeExp = section.getBoolean("include-exp", true);
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        context.telepathy(includeExp);
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("include_exp", includeExp ? "sí" : "no");
    }
}
