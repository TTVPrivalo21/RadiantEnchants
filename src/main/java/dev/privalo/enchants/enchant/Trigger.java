package dev.privalo.enchants.enchant;

import java.util.Locale;

/** When an enchantment is evaluated, and which item(s) it is read from. */
public enum Trigger {
    /** Melee hit on an entity (main hand). */
    ATTACK,
    /** Arrow, bolt or thrown trident hitting an entity (the bow/crossbow/trident that fired it). */
    PROJECTILE_HIT,
    /** The wearer is hurt by an entity (armor pieces). */
    DEFEND,
    /** The holder kills an entity (main hand). */
    KILL,
    /** The holder breaks a block (main hand). */
    BLOCK_BREAK,
    /** Damage that would kill the wearer (armor pieces). */
    FATAL,
    /** Every few ticks while held (tools/weapons) or worn (armor). */
    PASSIVE,
    /** Any damage the wearer receives: fall, fire, explosions, projectiles... (armor pieces). */
    HURT,
    /** The item itself is about to lose durability (only that item). */
    DURABILITY,
    /** A fish or treasure is caught with the rod (main or off hand). */
    FISH;

    public static Trigger parse(String name) {
        if (name == null) {
            return null;
        }
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
