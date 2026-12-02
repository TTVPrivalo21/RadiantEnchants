package dev.privalo.enchants.enchant;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.util.Messages;
import dev.privalo.enchants.util.Roman;
import dev.privalo.enchants.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Reads and writes custom enchantments on items (PDC), keeps the plugin's own lore lines in sync without touching
 * anyone else's lore (RadiantItems included), and builds enchant books and disenchant scrolls.
 */
public final class ItemEnchants {

    /** Outcome of checking whether an enchantment level can go on an item. */
    public enum Result { OK, NOT_ENCHANTABLE, BLOCKED, INCOMPATIBLE, MAX_LEVEL, ALREADY_HAS, CONFLICT, LIMIT }

    /** Result plus the conflicting enchantment (only for CONFLICT) and the level the item would end with. */
    public record Check(Result result, EnchantDefinition conflict, int newLevel) {
        public boolean ok() {
            return result == Result.OK;
        }
    }

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final RadiantEnchants plugin;

    public ItemEnchants(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration config() {
        return plugin.getConfig();
    }

    // ── reading ──

    /** Raw id → level map stored on the item (unknown/disabled ids included), in insertion order. */
    public Map<String, Integer> raw(ItemStack item) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (item == null || !item.hasItemMeta()) {
            return out;
        }
        PersistentDataContainer container = item.getItemMeta().getPersistentDataContainer()
                .get(Keys.ENCHANTS, PersistentDataType.TAG_CONTAINER);
        if (container == null) {
            return out;
        }
        for (NamespacedKey key : container.getKeys()) {
            Integer level = container.get(key, PersistentDataType.INTEGER);
            if (level != null && level > 0 && key.getNamespace().equals(Keys.NS)) {
                out.put(key.getKey(), level);
            }
        }
        return out;
    }

    /** Loaded enchantments on the item with their level (clamped to the current max-level), strongest tier first. */
    public Map<EnchantDefinition, Integer> active(ItemStack item) {
        Map<EnchantDefinition, Integer> out = new LinkedHashMap<>();
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(raw(item).entrySet());
        for (Map.Entry<String, Integer> entry : entries) {
            EnchantDefinition definition = plugin.registry().get(entry.getKey());
            if (definition != null) {
                out.put(definition, Math.min(entry.getValue(), definition.maxLevel()));
            }
        }
        List<Map.Entry<EnchantDefinition, Integer>> sorted = new ArrayList<>(out.entrySet());
        sorted.sort(Comparator.comparing((Map.Entry<EnchantDefinition, Integer> e) -> e.getKey().tier()).reversed()
                .thenComparing(e -> e.getKey().id()));
        Map<EnchantDefinition, Integer> ordered = new LinkedHashMap<>();
        for (Map.Entry<EnchantDefinition, Integer> entry : sorted) {
            ordered.put(entry.getKey(), entry.getValue());
        }
        return ordered;
    }

    public int level(ItemStack item, String id) {
        Integer level = raw(item).get(id);
        return level == null ? 0 : level;
    }

    /** Base categories the item counts as (RadiantItems overrides first, then its material). */
    public Set<Category> categories(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return Set.of();
        }
        Set<Category> override = plugin.radiantItems().categories(item);
        if (override != null) {
            return override;
        }
        Category category = Category.of(item.getType());
        return category == null ? Set.of() : EnumSet.of(category);
    }

    public boolean enchantable(ItemStack item) {
        return item != null && item.getAmount() == 1 && !categories(item).isEmpty()
                && !plugin.radiantItems().blocked(item) && !isBook(item) && !isScroll(item);
    }

    public boolean accepts(EnchantDefinition definition, ItemStack item) {
        for (Category category : categories(item)) {
            if (definition.accepts(category)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code level} of the enchantment can be put on the item. With {@code combine}, a book of the same
     * level as the item's upgrades it by one (anvil-like).
     */
    public Check check(ItemStack item, EnchantDefinition definition, int level, boolean combine) {
        if (item == null || item.getType().isAir() || categories(item).isEmpty() || isBook(item) || isScroll(item)) {
            return new Check(Result.NOT_ENCHANTABLE, null, 0);
        }
        if (item.getAmount() != 1) {
            return new Check(Result.NOT_ENCHANTABLE, null, 0);
        }
        if (plugin.radiantItems().blocked(item)) {
            return new Check(Result.BLOCKED, null, 0);
        }
        if (!accepts(definition, item)) {
            return new Check(Result.INCOMPATIBLE, null, 0);
        }
        Map<String, Integer> current = raw(item);
        int has = current.getOrDefault(definition.id(), 0);
        if (has >= definition.maxLevel()) {
            return new Check(Result.MAX_LEVEL, null, has);
        }
        int target;
        if (level > has) {
            target = Math.min(level, definition.maxLevel());
        } else if (combine && level == has) {
            target = has + 1;
        } else {
            return new Check(Result.ALREADY_HAS, null, has);
        }
        for (String other : current.keySet()) {
            EnchantDefinition otherDef = plugin.registry().get(other);
            if (otherDef != null && (definition.conflictsWith(other) || otherDef.conflictsWith(definition.id()))) {
                return new Check(Result.CONFLICT, otherDef, has);
            }
        }
        int limit = config().getInt("limits.max-enchants-per-item", 5);
        if (has == 0 && limit > 0 && current.size() >= limit) {
            return new Check(Result.LIMIT, null, has);
        }
        return new Check(Result.OK, null, target);
    }

    // ── writing ──

    /** Sets (level &gt; 0) or removes (level &lt;= 0) one enchantment and refreshes the lore. */
    public void set(ItemStack item, String id, int level) {
        Map<String, Integer> current = raw(item);
        if (level <= 0) {
            current.remove(id);
        } else {
            current.put(id, level);
        }
        write(item, current);
    }

    public void write(ItemStack item, Map<String, Integer> enchants) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (enchants.isEmpty()) {
            pdc.remove(Keys.ENCHANTS);
        } else {
            PersistentDataContainer container = pdc.getAdapterContext().newPersistentDataContainer();
            for (Map.Entry<String, Integer> entry : enchants.entrySet()) {
                container.set(Keys.enchant(entry.getKey()), PersistentDataType.INTEGER, entry.getValue());
            }
            pdc.set(Keys.ENCHANTS, PersistentDataType.TAG_CONTAINER, container);
        }
        item.setItemMeta(meta);
        refreshLore(item);
    }

    /**
     * Rewrites the plugin's lore lines. The previous lines are only removed when their hash still matches, so
     * lore written by another plugin after ours is never deleted by mistake.
     */
    public void refreshLore(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        Integer count = pdc.get(Keys.LORE_COUNT, PersistentDataType.INTEGER);
        Integer hash = pdc.get(Keys.LORE_HASH, PersistentDataType.INTEGER);
        Byte position = pdc.get(Keys.LORE_POSITION, PersistentDataType.BYTE);
        if (count != null && hash != null && count > 0 && count <= lore.size()) {
            boolean bottom = position != null && position == 1;
            List<Component> old = bottom ? lore.subList(lore.size() - count, lore.size()) : lore.subList(0, count);
            if (hash(old) == hash) {
                old.clear();
            }
        }
        List<Component> lines = loreLines(item);
        boolean bottom = "bottom".equalsIgnoreCase(config().getString("lore.position", "top"));
        if (bottom) {
            lore.addAll(lines);
        } else {
            lore.addAll(0, lines);
        }
        if (lines.isEmpty()) {
            pdc.remove(Keys.LORE_COUNT);
            pdc.remove(Keys.LORE_HASH);
            pdc.remove(Keys.LORE_POSITION);
        } else {
            pdc.set(Keys.LORE_COUNT, PersistentDataType.INTEGER, lines.size());
            pdc.set(Keys.LORE_HASH, PersistentDataType.INTEGER, hash(lines));
            pdc.set(Keys.LORE_POSITION, PersistentDataType.BYTE, (byte) (bottom ? 1 : 0));
        }
        meta.lore(lore.isEmpty() ? null : lore);
        boolean ours = pdc.has(Keys.GLINT, PersistentDataType.BYTE);
        if (!lines.isEmpty() && config().getBoolean("lore.glint", true)) {
            if (!meta.hasEnchantmentGlintOverride()) {
                meta.setEnchantmentGlintOverride(true);
                pdc.set(Keys.GLINT, PersistentDataType.BYTE, (byte) 1);
            }
        } else if (ours) {
            meta.setEnchantmentGlintOverride(null);
            pdc.remove(Keys.GLINT);
        }
        item.setItemMeta(meta);
    }

    /** True when the item has enchantments but its lore block is missing or outdated (e.g. rewritten by another plugin). */
    public boolean loreOutdated(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (!pdc.has(Keys.ENCHANTS, PersistentDataType.TAG_CONTAINER)) {
            return false;
        }
        List<Component> expected = loreLines(item);
        Integer hash = pdc.get(Keys.LORE_HASH, PersistentDataType.INTEGER);
        Integer count = pdc.get(Keys.LORE_COUNT, PersistentDataType.INTEGER);
        List<Component> lore = meta.lore() == null ? List.of() : meta.lore();
        if (hash == null || count == null || count != expected.size() || hash != hash(expected) || count > lore.size()) {
            return true;
        }
        Byte position = pdc.get(Keys.LORE_POSITION, PersistentDataType.BYTE);
        List<Component> present = position != null && position == 1 ? lore.subList(lore.size() - count, lore.size()) : lore.subList(0, count);
        return hash(present) != hash;
    }

    private List<Component> loreLines(ItemStack item) {
        List<Component> lines = new ArrayList<>();
        String format = config().getString("lore.format", "<!italic>%color%%name% %level%");
        for (Map.Entry<EnchantDefinition, Integer> entry : active(item).entrySet()) {
            lines.add(Text.parse(Messages.apply(format, placeholders(entry.getKey(), entry.getValue()))));
        }
        return lines;
    }

    private static int hash(List<Component> lines) {
        StringBuilder text = new StringBuilder();
        for (Component line : lines) {
            text.append(PLAIN.serialize(line)).append('\n');
        }
        return text.toString().hashCode();
    }

    // ── display helpers ──

    public String tierName(Tier tier) {
        return config().getString("tiers." + tier.name() + ".name", tier.defaultName());
    }

    public String tierColor(Tier tier) {
        return config().getString("tiers." + tier.name() + ".color", tier.defaultColor());
    }

    /** "Espadas, Hachas" — groups (Armadura, Herramientas...) are used when every member is accepted. */
    public String categoriesText(Set<Category> categories) {
        Set<Category> rest = EnumSet.noneOf(Category.class);
        rest.addAll(categories);
        List<String> names = new ArrayList<>();
        for (Category group : List.of(Category.ALL, Category.ARMOR, Category.TOOL, Category.RANGED, Category.WEAPON)) {
            Set<Category> members = group.expand();
            if (rest.containsAll(members)) {
                names.add(categoryName(group));
                rest.removeAll(members);
            }
        }
        for (Category category : rest) {
            names.add(categoryName(category));
        }
        return String.join(", ", names);
    }

    public String categoryName(Category category) {
        return config().getString("categories." + category.name(), category.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Common %placeholders% of an enchantment at a level (name, colour, roman level, tier, effect values...). */
    public String[] placeholders(EnchantDefinition definition, int level) {
        List<String> kv = new ArrayList<>(List.of(
                "id", definition.id(),
                "name", definition.name(),
                "color", tierColor(definition.tier()),
                "tier", tierName(definition.tier()),
                "tier_color", tierColor(definition.tier()),
                "level", Roman.of(level),
                "level_number", String.valueOf(level),
                "max", Roman.of(definition.maxLevel()),
                "max_number", String.valueOf(definition.maxLevel()),
                "categories", categoriesText(definition.categories())));
        for (Map.Entry<String, String> value : definition.values(level).entrySet()) {
            kv.add(value.getKey());
            kv.add(value.getValue());
        }
        return kv.toArray(String[]::new);
    }

    /** Description lines of the enchantment with its effect values for the level filled in. */
    public List<String> description(EnchantDefinition definition, int level) {
        String[] kv = placeholders(definition, level);
        List<String> out = new ArrayList<>();
        for (String line : definition.description()) {
            out.add(Messages.apply(line, kv));
        }
        return out;
    }

    /** Expands lore templates: a line that is exactly "%description%" becomes the description lines. */
    public List<Component> lore(List<String> templates, EnchantDefinition definition, int level, String... extra) {
        String[] base = placeholders(definition, level);
        String[] kv = new String[base.length + extra.length];
        System.arraycopy(base, 0, kv, 0, base.length);
        System.arraycopy(extra, 0, kv, base.length, extra.length);
        List<Component> out = new ArrayList<>();
        for (String template : templates) {
            if (template.trim().equals("%description%")) {
                for (String line : description(definition, level)) {
                    out.add(Text.parse("<!italic>" + line));
                }
            } else {
                out.add(Text.parse("<!italic>" + Messages.apply(template, kv)));
            }
        }
        return out;
    }

    // ── books and scrolls ──

    /** Random success chance between books.success-min and books.success-max. */
    public int randomSuccess() {
        int min = Math.max(0, Math.min(100, config().getInt("books.success-min", 60)));
        int max = Math.max(min, Math.min(100, config().getInt("books.success-max", 100)));
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    public ItemStack book(EnchantDefinition definition, int level, int success) {
        int clamped = Math.max(1, Math.min(level, definition.maxLevel()));
        int chance = Math.max(0, Math.min(100, success));
        ItemStack item = new ItemStack(material(config().getString("books.material", "ENCHANTED_BOOK"), Material.ENCHANTED_BOOK));
        ItemMeta meta = item.getItemMeta();
        String[] kv = placeholders(definition, clamped);
        meta.displayName(Text.parse("<!italic>" + Messages.apply(config().getString("books.name", "%color%%name% %level%"), kv)));
        meta.lore(lore(config().getStringList("books.lore"), definition, clamped, "success", String.valueOf(chance)));
        meta.addItemFlags(ItemFlag.values());
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(Keys.BOOK_ID, PersistentDataType.STRING, definition.id());
        pdc.set(Keys.BOOK_LEVEL, PersistentDataType.INTEGER, clamped);
        pdc.set(Keys.BOOK_SUCCESS, PersistentDataType.INTEGER, chance);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isBook(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(Keys.BOOK_ID, PersistentDataType.STRING);
    }

    /** Book contents, or null when it is not a book or its enchantment no longer exists. */
    public BookData bookData(ItemStack item) {
        if (!isBook(item)) {
            return null;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        EnchantDefinition definition = plugin.registry().get(pdc.get(Keys.BOOK_ID, PersistentDataType.STRING));
        Integer level = pdc.get(Keys.BOOK_LEVEL, PersistentDataType.INTEGER);
        Integer success = pdc.get(Keys.BOOK_SUCCESS, PersistentDataType.INTEGER);
        if (definition == null || level == null) {
            return null;
        }
        return new BookData(definition, Math.max(1, Math.min(level, definition.maxLevel())), success == null ? 100 : success);
    }

    /** What an enchant book holds. */
    public record BookData(EnchantDefinition definition, int level, int success) {
    }

    public ItemStack scroll(int amount) {
        ItemStack item = new ItemStack(material(config().getString("scroll.material", "PAPER"), Material.PAPER), Math.max(1, Math.min(64, amount)));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.parse("<!italic>" + config().getString("scroll.name", "Pergamino")));
        List<Component> lore = new ArrayList<>();
        for (String line : config().getStringList("scroll.lore")) {
            lore.add(Text.parse("<!italic>" + line));
        }
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(true);
        meta.addItemFlags(ItemFlag.values());
        meta.getPersistentDataContainer().set(Keys.SCROLL, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isScroll(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(Keys.SCROLL, PersistentDataType.BYTE);
    }

    private static Material material(String name, Material fallback) {
        Material material = name == null ? null : Material.matchMaterial(name);
        return material == null || material.isAir() || !material.isItem() ? fallback : material;
    }
}
