package dev.privalo.enchants.hook;

import dev.privalo.enchants.enchant.Category;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Soft compatibility with RadiantItems: its items are recognised by the "radiantitems:id" PDC string (no API
 * or compile-time dependency). They can be blacklisted or given their own categories in config.yml → radiantitems.
 */
public final class RadiantItemsHook {

    private static final NamespacedKey ITEM_ID = new NamespacedKey("radiantitems", "id");

    private boolean present;
    private boolean enabled = true;
    private Set<String> blacklist = Set.of();
    private Map<String, Set<Category>> overrides = Map.of();

    public void reload(FileConfiguration config, Logger logger) {
        boolean wasPresent = present;
        present = Bukkit.getPluginManager().getPlugin("RadiantItems") != null;
        enabled = config.getBoolean("radiantitems.enabled", true);
        Set<String> black = new HashSet<>();
        for (String id : config.getStringList("radiantitems.blacklist")) {
            black.add(id.trim().toLowerCase(Locale.ROOT));
        }
        blacklist = Collections.unmodifiableSet(black);
        Map<String, Set<Category>> map = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("radiantitems.categories");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                Set<Category> categories = EnumSet.noneOf(Category.class);
                for (String raw : section.getStringList(id)) {
                    Category category = Category.parse(raw);
                    if (category == null) {
                        logger.warning("config.yml → radiantitems.categories." + id + ": categoría '" + raw + "' desconocida.");
                    } else {
                        categories.addAll(category.expand());
                    }
                }
                if (!categories.isEmpty()) {
                    map.put(id.toLowerCase(Locale.ROOT), Collections.unmodifiableSet(categories));
                }
            }
        }
        overrides = Collections.unmodifiableMap(map);
        if (present && !wasPresent) {
            logger.info("RadiantItems detectado: sus ítems aceptan encantamientos personalizados"
                    + (enabled ? "." : " (desactivado en config.yml)."));
        }
    }

    public boolean present() {
        return present;
    }

    /** RadiantItems id of the item, or null for vanilla items. Works even when RadiantItems is not loaded. */
    public String id(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        return meta.getPersistentDataContainer().get(ITEM_ID, PersistentDataType.STRING);
    }

    /** True when the item is a RadiantItems item that must not receive enchantments. */
    public boolean blocked(ItemStack item) {
        String id = id(item);
        return id != null && (!enabled || blacklist.contains(id.toLowerCase(Locale.ROOT)));
    }

    /** Categories configured for this RadiantItems item, or null to use its material. */
    public Set<Category> categories(ItemStack item) {
        String id = id(item);
        return id == null ? null : overrides.get(id.toLowerCase(Locale.ROOT));
    }
}
