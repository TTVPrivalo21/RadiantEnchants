package dev.privalo.enchants.gui;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.util.Messages;
import dev.privalo.enchants.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** GUI texts and buttons from menus.yml (titles.*, items.*, status.*, values.*). */
public final class GuiItems {

    private final RadiantEnchants plugin;

    GuiItems(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    private YamlConfiguration yaml() {
        return plugin.menusConfig();
    }

    public String title(String key, String... kv) {
        return Messages.apply(yaml().getString("titles." + key, key), kv);
    }

    /** A status line template (status.&lt;key&gt;) with placeholders applied. */
    public String status(String key, String... kv) {
        return Messages.apply(yaml().getString("status." + key, ""), kv);
    }

    /** values.on / values.off. */
    public String state(boolean on) {
        return yaml().getString(on ? "values.on" : "values.off", on ? "ON" : "OFF");
    }

    public ItemStack filler() {
        ItemStack item = new ItemStack(material(yaml().getString("filler", "PURPLE_STAINED_GLASS_PANE"), Material.PURPLE_STAINED_GLASS_PANE));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(" "));
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack button(String key, String... kv) {
        ConfigurationSection section = yaml().getConfigurationSection("items." + key);
        String material = section == null ? "PAPER" : section.getString("material", "PAPER");
        return build(material, section == null ? key : section.getString("name", key),
                section == null ? List.of() : section.getStringList("lore"), kv);
    }

    /** Lore templates of items.&lt;key&gt;. */
    public List<String> lore(String key) {
        return yaml().getStringList("items." + key + ".lore");
    }

    public ItemStack build(String materialName, String name, List<String> lore, String... kv) {
        return decorate(new ItemStack(material(materialName, Material.PAPER)), name, lore, kv);
    }

    /** Sets name (when not null) and lore on an item; every line is parsed as MiniMessage without italics. */
    public ItemStack decorate(ItemStack item, String name, List<String> loreLines, String... kv) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        if (name != null) {
            meta.displayName(line(name, kv));
        }
        List<Component> lore = new ArrayList<>();
        for (String line : loreLines) {
            lore.add(line(line, kv));
        }
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    /** Copy of an item with extra lore lines appended (the item's own lore is kept). */
    public ItemStack append(ItemStack original, List<Component> extra) {
        ItemStack item = original.clone();
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.addAll(extra);
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    public static Component line(String template, String... kv) {
        return Text.parse("<!italic>" + Messages.apply(template, kv));
    }

    public static Material material(String name, Material fallback) {
        Material material = name == null ? null : Material.matchMaterial(name);
        return material == null || material.isAir() || !material.isItem() ? fallback : material;
    }
}
