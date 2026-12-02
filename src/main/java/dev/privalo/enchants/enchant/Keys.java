package dev.privalo.enchants.enchant;

import org.bukkit.NamespacedKey;

/** Every PersistentDataContainer key RadiantEnchants writes (namespace "radiantenchants"). */
public final class Keys {

    public static final String NS = "radiantenchants";
    /** Nested container: one INTEGER entry per enchantment id with its level. */
    public static final NamespacedKey ENCHANTS = new NamespacedKey(NS, "enchants");
    /** Number of lore lines written by the plugin and a hash of their plain text (to find them again). */
    public static final NamespacedKey LORE_COUNT = new NamespacedKey(NS, "lore_count");
    public static final NamespacedKey LORE_HASH = new NamespacedKey(NS, "lore_hash");
    /** 0 = lines at the top of the lore, 1 = at the bottom. */
    public static final NamespacedKey LORE_POSITION = new NamespacedKey(NS, "lore_position");
    /** Present when the glint override was set by this plugin (and must be removed with the last enchantment). */
    public static final NamespacedKey GLINT = new NamespacedKey(NS, "glint");
    public static final NamespacedKey BOOK_ID = new NamespacedKey(NS, "book_id");
    public static final NamespacedKey BOOK_LEVEL = new NamespacedKey(NS, "book_level");
    public static final NamespacedKey BOOK_SUCCESS = new NamespacedKey(NS, "book_success");
    public static final NamespacedKey SCROLL = new NamespacedKey(NS, "scroll");
    /** Copy of the launcher's enchantments on an arrow/bolt entity. */
    public static final NamespacedKey PROJECTILE = new NamespacedKey(NS, "projectile");

    private Keys() {
        throw new AssertionError("Clase de utilidades: no se instancia");
    }

    public static NamespacedKey enchant(String id) {
        return new NamespacedKey(NS, id);
    }

    /** Stored level of one enchantment on an item (0 when absent); usable without the plugin instance. */
    public static int level(org.bukkit.inventory.ItemStack item, String id) {
        if (item == null || id == null || !item.hasItemMeta()) {
            return 0;
        }
        org.bukkit.persistence.PersistentDataContainer container = item.getItemMeta().getPersistentDataContainer()
                .get(ENCHANTS, org.bukkit.persistence.PersistentDataType.TAG_CONTAINER);
        Integer level = container == null ? null : container.get(enchant(id), org.bukkit.persistence.PersistentDataType.INTEGER);
        return level == null ? 0 : level;
    }
}
