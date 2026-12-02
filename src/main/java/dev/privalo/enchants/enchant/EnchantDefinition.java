package dev.privalo.enchants.enchant;

import dev.privalo.enchants.effect.EffectType;
import dev.privalo.enchants.effect.EnchantEffect;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One enchantment of enchants.yml, already validated. Levels are 1-based; every {@code *-per-level} value is added once
 * for each level above I.
 */
public record EnchantDefinition(
        String id,
        String name,
        List<String> description,
        Tier tier,
        int maxLevel,
        Set<Category> categories,
        Set<Trigger> triggers,
        double chance,
        double chancePerLevel,
        long cooldownMillis,
        Set<String> conflicts,
        boolean obtainable,
        int costLevels,
        int costLevelsPerLevel,
        double costMoney,
        double costMoneyPerLevel,
        EffectType effectType,
        EnchantEffect effect,
        String sound,
        String particle,
        boolean announce,
        Conditions conditions) {

    /** Activation chance in percent for a level (0-100). */
    public double chance(int level) {
        return Math.max(0, Math.min(100, chance + chancePerLevel * Math.max(0, level - 1)));
    }

    /** XP levels it costs to apply this level from the enchanting GUI. */
    public int levelCost(int level) {
        return Math.max(0, costLevels + costLevelsPerLevel * Math.max(0, level - 1));
    }

    /** Money it costs to apply this level from the enchanting GUI (only when Vault is enabled). */
    public double moneyCost(int level) {
        return Math.max(0, costMoney + costMoneyPerLevel * Math.max(0, level - 1));
    }

    /** Whether an item of this base category can hold the enchantment. */
    public boolean accepts(Category category) {
        return category != null && categories.contains(category);
    }

    public boolean conflictsWith(String other) {
        return conflicts.contains(other);
    }

    /** Effect values of a level, for %placeholders% in description lines and GUI lore. */
    public Map<String, String> values(int level) {
        Map<String, String> out = new HashMap<>();
        effect.placeholders(level, out);
        conditions.placeholders(out);
        out.put("chance", dev.privalo.enchants.util.Text.number(chance(level)));
        out.put("cooldown", dev.privalo.enchants.util.Text.time(cooldownMillis / 1000));
        return out;
    }
}
