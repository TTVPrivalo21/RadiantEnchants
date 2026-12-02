package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Map;

/**
 * HEAL: restores a flat amount of hearts to the holder. FEED: restores hunger points and saturation.
 * Useful on PASSIVE (slow regeneration), DEFEND, KILL, BLOCK_BREAK or FISH.
 */
public final class HealEffect implements EnchantEffect {

    private final boolean food;
    private final Scaled amount;
    private final Scaled saturation;

    public HealEffect(ConfigurationSection section, boolean food) {
        this.food = food;
        this.amount = Scaled.read(section, food ? "food" : "hearts", 1);
        this.saturation = Scaled.read(section, "saturation", food ? 1 : 0);
        if (amount.base() <= 0) {
            throw new IllegalArgumentException((food ? "food" : "hearts") + " debe ser > 0");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        Player player = context.player();
        if (!food) {
            return HealOnHitEffect.heal(player, amount.at(level) * 2);
        }
        if (player.getFoodLevel() >= 20 && player.getSaturation() >= player.getFoodLevel()) {
            return false;
        }
        player.setFoodLevel(Math.min(20, player.getFoodLevel() + Math.max(1, amount.intAt(level))));
        player.setSaturation((float) Math.min(player.getFoodLevel(), player.getSaturation() + saturation.at(level)));
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put(food ? "food" : "hearts", amount.text(level));
        out.put("saturation", saturation.text(level));
    }
}
