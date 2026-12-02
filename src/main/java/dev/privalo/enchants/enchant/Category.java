package dev.privalo.enchants.enchant;

import org.bukkit.Material;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Item categories an enchantment accepts. Base categories match by material name (so new tiers of
 * swords/armor added by future versions work without changes); group categories combine several.
 */
public enum Category {
    SWORD, AXE, PICKAXE, SHOVEL, HOE, BOW, CROSSBOW, TRIDENT, MACE,
    HELMET, CHESTPLATE, LEGGINGS, BOOTS, ELYTRA, SHIELD, FISHING_ROD,
    /** Swords, axes, maces and tridents. */
    WEAPON,
    /** Pickaxes, axes, shovels and hoes. */
    TOOL,
    /** Bows, crossbows and tridents. */
    RANGED,
    /** Helmets, chestplates, leggings and boots. */
    ARMOR,
    /** Any item that has a category. */
    ALL;

    /** Base categories each group expands to. */
    public Set<Category> expand() {
        return switch (this) {
            case WEAPON -> EnumSet.of(SWORD, AXE, MACE, TRIDENT);
            case TOOL -> EnumSet.of(PICKAXE, AXE, SHOVEL, HOE);
            case RANGED -> EnumSet.of(BOW, CROSSBOW, TRIDENT);
            case ARMOR -> EnumSet.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS);
            case ALL -> EnumSet.range(SWORD, FISHING_ROD);
            default -> EnumSet.of(this);
        };
    }

    public boolean isGroup() {
        return ordinal() >= WEAPON.ordinal();
    }

    /** Base category of a material, or null when it is not an enchantable item. */
    public static Category of(Material material) {
        if (material == null) {
            return null;
        }
        String name = material.name();
        if (name.endsWith("_SWORD")) {
            return SWORD;
        }
        if (name.endsWith("_PICKAXE")) {
            return PICKAXE;
        }
        if (name.endsWith("_AXE")) {
            return AXE;
        }
        if (name.endsWith("_SHOVEL")) {
            return SHOVEL;
        }
        if (name.endsWith("_HOE")) {
            return HOE;
        }
        if (name.endsWith("_HELMET") || name.equals("TURTLE_HELMET")) {
            return HELMET;
        }
        if (name.endsWith("_CHESTPLATE")) {
            return CHESTPLATE;
        }
        if (name.endsWith("_LEGGINGS")) {
            return LEGGINGS;
        }
        if (name.endsWith("_BOOTS")) {
            return BOOTS;
        }
        return switch (name) {
            case "BOW" -> BOW;
            case "CROSSBOW" -> CROSSBOW;
            case "TRIDENT" -> TRIDENT;
            case "MACE" -> MACE;
            case "ELYTRA" -> ELYTRA;
            case "SHIELD" -> SHIELD;
            case "FISHING_ROD" -> FISHING_ROD;
            default -> null;
        };
    }

    /** Whether the base category is worn in an armor slot (its enchantments act from there, not from the hand). */
    public boolean worn() {
        return this == HELMET || this == CHESTPLATE || this == LEGGINGS || this == BOOTS || this == ELYTRA;
    }

    /** Category by name (case-insensitive), or null. */
    public static Category parse(String name) {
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
