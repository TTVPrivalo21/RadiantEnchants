package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Map;

/** Restores hearts (and optionally hunger/saturation) when the holder kills something. */
public final class HealOnKillEffect implements EnchantEffect {

    private final Scaled hearts;
    private final Scaled saturation;

    public HealOnKillEffect(ConfigurationSection section) {
        this.hearts = Scaled.read(section, "hearts", 2);
        this.saturation = Scaled.read(section, "saturation", 0);
        if (hearts.base() <= 0 && saturation.base() <= 0) {
            throw new IllegalArgumentException("hearts o saturation debe ser > 0");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        Player player = context.player();
        boolean healed = HealOnHitEffect.heal(player, hearts.at(level) * 2);
        double extra = saturation.at(level);
        if (extra > 0) {
            player.setFoodLevel(Math.min(20, player.getFoodLevel() + (int) Math.ceil(extra)));
            player.setSaturation((float) Math.min(player.getFoodLevel(), player.getSaturation() + extra));
            return true;
        }
        return healed;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("hearts", hearts.text(level));
        out.put("saturation", saturation.text(level));
    }
}
