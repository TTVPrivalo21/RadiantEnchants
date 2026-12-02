package dev.privalo.enchants.enchant;

import java.util.Locale;

/** Rarity of an enchantment. Its name, colour and book icon come from config.yml → tiers.&lt;TIER&gt;. */
public enum Tier {
    COMMON("Común", "<#A3A3A3>"),
    RARE("Raro", "<#60A5FA>"),
    EPIC("Épico", "<#C084FC>"),
    LEGENDARY("Legendario", "<#FBBF24>");

    private final String defaultName;
    private final String defaultColor;

    Tier(String defaultName, String defaultColor) {
        this.defaultName = defaultName;
        this.defaultColor = defaultColor;
    }

    public String defaultName() {
        return defaultName;
    }

    public String defaultColor() {
        return defaultColor;
    }

    /** Tier by name (case-insensitive), or null. */
    public static Tier parse(String name) {
        if (name == null) {
            return null;
        }
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Next tier in a cycle that includes "no filter" (null): null → COMMON → … → LEGENDARY → null. */
    public static Tier cycle(Tier current) {
        if (current == null) {
            return COMMON;
        }
        int next = current.ordinal() + 1;
        return next >= values().length ? null : values()[next];
    }
}
