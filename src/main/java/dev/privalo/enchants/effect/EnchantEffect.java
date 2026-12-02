package dev.privalo.enchants.effect;

import dev.privalo.enchants.util.Text;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Map;

/** What an enchantment does when it activates. Implementations are immutable and built from enchants.yml → effect. */
public interface EnchantEffect {

    /**
     * Applies the effect.
     *
     * @return true when it actually did something (counts as an activation: cooldown, stats, sound, particles)
     */
    boolean apply(EffectContext context, int level);

    /** Per-level values for the %placeholders% of the description lines (e.g. percent → "15"). */
    void placeholders(int level, Map<String, String> out);

    /** A value with {@code key} as base and {@code key-per-level} added for every level above I. */
    record Scaled(double base, double perLevel, double max) {

        public Scaled(double base, double perLevel) {
            this(base, perLevel, Double.POSITIVE_INFINITY);
        }

        public static Scaled read(ConfigurationSection section, String key, double defaultBase) {
            return new Scaled(section.getDouble(key, defaultBase), section.getDouble(key + "-per-level", 0));
        }

        /** Same scaling, but never above the given value at any level (safe ceiling for {@code -per-level}). */
        public Scaled capped(double ceiling) {
            return new Scaled(base, perLevel, ceiling);
        }

        public double at(int level) {
            return Math.min(max, base + perLevel * Math.max(0, level - 1));
        }

        public int intAt(int level) {
            return (int) Math.round(at(level));
        }

        public String text(int level) {
            return Text.number(at(level));
        }
    }
}
