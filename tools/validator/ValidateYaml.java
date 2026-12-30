import dev.privalo.enchants.effect.EffectType;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.enchant.Category;
import dev.privalo.enchants.enchant.Conditions;
import dev.privalo.enchants.enchant.EnchantRegistry;
import dev.privalo.enchants.enchant.Tier;
import dev.privalo.enchants.enchant.Trigger;
import dev.privalo.enchants.util.Durations;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline validation of RadiantEnchants' shipped YAML (no server needed): syntax, required keys, durations, enums,
 * materials, tiers, categories, trigger/effect combinations, effect parameters, potions, particles, sounds,
 * MiniMessage, description placeholders, conflicts and that every key used in the code exists in the YAML files.
 *
 * Usage: java ValidateYaml &lt;resources-dir&gt; &lt;comma-separated-literals-from-code&gt;
 */
public final class ValidateYaml {

    private static final List<String> errors = new ArrayList<>();
    private static final List<String> warnings = new ArrayList<>();
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Pattern PLACEHOLDER = Pattern.compile("%([a-z_]+)%");

    /** Vanilla potion effect keys (the registry is not available offline). */
    private static final Set<String> POTIONS = Set.of("speed", "slowness", "haste", "mining_fatigue", "strength",
            "instant_health", "instant_damage", "jump_boost", "nausea", "regeneration", "resistance", "fire_resistance",
            "water_breathing", "invisibility", "blindness", "night_vision", "hunger", "weakness", "poison", "wither",
            "health_boost", "absorption", "saturation", "glowing", "levitation", "luck", "unluck", "slow_falling",
            "conduit_power", "dolphins_grace", "bad_omen", "hero_of_the_village", "darkness", "trial_omen", "raid_omen",
            "wind_charged", "weaving", "oozing", "infested");

    /** Particles without extra data that are safe for "particle:". */
    private static final Pattern PARTICLE = Pattern.compile("[A-Za-z_]+");

    /** Placeholders every enchantment text can use (besides the effect's own values). */
    private static final Set<String> COMMON = Set.of("id", "name", "color", "tier", "tier_color", "level", "level_number",
            "max", "max_number", "categories", "chance", "cooldown");

    /** Dash literals of the code that are not YAML keys (permission parts, thread names...). */
    private static final Set<String> CODE_ONLY_LITERALS = Set.of();

    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        String[] literals = args.length > 1 && !args[1].isBlank() ? args[1].split(",") : new String[0];

        YamlConfiguration config = load(dir, "config.yml");
        YamlConfiguration enchants = load(dir, "enchants.yml");
        YamlConfiguration menus = load(dir, "menus.yml");
        YamlConfiguration plugin = load(dir, "plugin.yml");
        if (!errors.isEmpty()) {
            finish();
            return;
        }

        // plugin.yml
        require(plugin, "plugin.yml", "name", "version", "main", "api-version");
        for (String command : List.of("enchants", "disenchant", "enchantgive")) {
            if (!plugin.isConfigurationSection("commands." + command)) {
                errors.add("plugin.yml: falta el comando '" + command + "'");
            }
        }
        for (String permission : List.of("use", "table", "disenchant", "books", "give", "admin")) {
            if (!plugin.isConfigurationSection("permissions.radiantenchants." + permission)) {
                errors.add("plugin.yml: falta el permiso radiantenchants." + permission);
            }
        }

        validateConfig(config);
        validateEnchants(enchants);
        validateMenus(menus);

        // literals used in the code: every dash key must exist somewhere in the YAML files
        Set<String> keys = new HashSet<>();
        for (YamlConfiguration yaml : List.of(config, enchants, menus, plugin)) {
            for (String path : yaml.getKeys(true)) {
                keys.add(path.substring(path.lastIndexOf('.') + 1));
            }
        }
        for (String literal : literals) {
            String key = literal.trim();
            if (key.isEmpty() || CODE_ONLY_LITERALS.contains(key)) {
                continue;
            }
            if (!keys.contains(key)) {
                errors.add("código: la clave '" + key + "' se usa en el código pero no existe en ningún YAML");
            }
        }
        finish();
    }

    // ── config.yml ──

    private static void validateConfig(YamlConfiguration config) {
        String file = "config.yml";
        oneOf(config, file, "lore.position", "top", "bottom");
        oneOf(config, file, "disenchant.require", "book", "scroll", "none");
        oneOf(config, file, "update-checker.source", "github", "spigot");
        duration(config, file, "storage.save-interval", "effects.passive-interval");
        if (!config.getString("update-checker.github-repo", "").matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) {
            errors.add(file + ": update-checker.github-repo debe ser usuario/repositorio");
        }
        if (!config.isInt("update-checker.spigot-resource-id")) {
            errors.add(file + ": update-checker.spigot-resource-id debe ser un número entero");
        }
        if (!config.getString("update-checker.spigot-author-url", "").matches("https://www\\.spigotmc\\.org/resources/authors/[^/]*\\.\\d+/?")) {
            errors.add(file + ": update-checker.spigot-author-url no tiene el formato .../authors/nombre.ID/");
        }
        for (String path : List.of("table.block", "disenchant.block")) {
            String value = config.getString(path, "");
            if (!value.equalsIgnoreCase("NONE") && !block(value)) {
                errors.add(file + ": " + path + " = '" + value + "' no es un bloque (o NONE)");
            }
        }
        for (String path : List.of("books.material", "scroll.material", "disenchant.book-material")) {
            material(file + " " + path, config.getString(path));
        }
        range(config, file, "books.success-min", 0, 100);
        range(config, file, "books.success-max", 0, 100);
        if (config.getInt("books.success-min") > config.getInt("books.success-max")) {
            errors.add(file + ": books.success-min no puede ser mayor que books.success-max");
        }
        range(config, file, "books.fail-destroy-item-chance", 0, 100);
        range(config, file, "disenchant.refund-percent", 0, 100);
        range(config, file, "disenchant.item-break-chance", 0, 100);
        range(config, file, "disenchant.book-success", -1, 100);
        range(config, file, "disenchant.level-loss", 0, 100);
        range(config, file, "limits.max-enchants-per-item", 0, 1000);
        if (config.getDouble("books.price-multiplier", -1) < 0) {
            errors.add(file + ": books.price-multiplier debe ser >= 0");
        }
        for (Tier tier : Tier.values()) {
            String base = "tiers." + tier.name();
            if (!config.isConfigurationSection(base)) {
                errors.add(file + ": falta " + base);
                continue;
            }
            miniMessage(file + " " + base + ".name", config.getString(base + ".name"));
            miniMessage(file + " " + base + ".color", config.getString(base + ".color"));
        }
        for (Category category : Category.values()) {
            if (!config.isString("categories." + category.name())) {
                warnings.add(file + ": categories." + category.name() + " sin nombre (se mostrará el id)");
            }
        }
        ConfigurationSection riCategories = config.getConfigurationSection("radiantitems.categories");
        if (riCategories != null) {
            for (String id : riCategories.getKeys(false)) {
                for (String raw : riCategories.getStringList(id)) {
                    if (Category.parse(raw) == null) {
                        errors.add(file + ": radiantitems.categories." + id + ": categoría '" + raw + "' desconocida");
                    }
                }
            }
        }
        ConfigurationSection sounds = config.getConfigurationSection("sounds");
        if (sounds != null) {
            for (String key : sounds.getKeys(false)) {
                sound(file + " sounds." + key, sounds.getString(key));
            }
        }
        sound(file + " effects.default-sound", config.getString("effects.default-sound"));
        miniMessage(file + " lore.format", config.getString("lore.format"));
        miniMessage(file + " books.name", config.getString("books.name"));
        for (String line : config.getStringList("books.lore")) {
            miniMessage(file + " books.lore", line);
        }
        miniMessage(file + " scroll.name", config.getString("scroll.name"));
        for (String line : config.getStringList("scroll.lore")) {
            miniMessage(file + " scroll.lore", line);
        }
        ConfigurationSection messages = config.getConfigurationSection("messages");
        if (messages == null) {
            errors.add(file + ": falta la sección messages");
        } else {
            for (String key : messages.getKeys(false)) {
                miniMessage(file + " messages." + key, messages.getString(key));
            }
        }
    }

    // ── enchants.yml ──

    private static void validateEnchants(YamlConfiguration yaml) {
        ConfigurationSection root = yaml.getConfigurationSection("enchants");
        if (root == null || root.getKeys(false).isEmpty()) {
            errors.add("enchants.yml: no hay encantamientos en 'enchants'");
            return;
        }
        Set<String> ids = root.getKeys(false);
        for (String id : ids) {
            String where = "enchants.yml " + id;
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                errors.add(where + ": debe ser una sección");
                continue;
            }
            if (!id.matches(EnchantRegistry.ID_PATTERN)) {
                errors.add(where + ": el id solo admite a-z, 0-9 y _ (máx. 32)");
            }
            Set<String> known = Set.of("enabled", "name", "description", "tier", "max-level", "categories", "trigger", "chance",
                    "chance-per-level", "cooldown", "conflicts", "obtainable", "cost", "sound", "particle", "notify", "effect",
                    "conditions");
            for (String key : s.getKeys(false)) {
                if (!known.contains(key)) {
                    errors.add(where + ": clave desconocida '" + key + "'");
                }
            }
            if (Tier.parse(s.getString("tier")) == null) {
                errors.add(where + ".tier: '" + s.getString("tier") + "' inválido (COMMON, RARE, EPIC, LEGENDARY)");
            }
            int max = s.getInt("max-level", 0);
            if (max < 1 || max > 100) {
                errors.add(where + ".max-level: debe estar entre 1 y 100");
            }
            List<String> categories = s.getStringList("categories");
            if (categories.isEmpty()) {
                errors.add(where + ".categories: vacío");
            }
            for (String raw : categories) {
                if (Category.parse(raw) == null) {
                    errors.add(where + ".categories: '" + raw + "' desconocida");
                }
            }
            List<String> rawTriggers = s.isList("trigger") ? s.getStringList("trigger") : List.of(s.getString("trigger", ""));
            Set<Trigger> triggers = new HashSet<>();
            for (String raw : rawTriggers) {
                Trigger trigger = Trigger.parse(raw);
                if (trigger == null) {
                    errors.add(where + ".trigger: '" + raw + "' desconocido");
                } else {
                    triggers.add(trigger);
                }
            }
            double chance = s.getDouble("chance", 100);
            if (chance < 0 || chance > 100) {
                errors.add(where + ".chance: debe estar entre 0 y 100");
            }
            String cooldown = s.getString("cooldown", "0s");
            if (!Durations.valid(cooldown)) {
                errors.add(where + ".cooldown: '" + cooldown + "' no es una duración");
            }
            for (String conflict : s.getStringList("conflicts")) {
                if (!ids.contains(conflict)) {
                    errors.add(where + ".conflicts: '" + conflict + "' no existe");
                } else if (conflict.equals(id)) {
                    errors.add(where + ".conflicts: no puede entrar en conflicto consigo mismo");
                }
            }
            for (String cost : List.of("cost.xp-levels", "cost.xp-levels-per-level", "cost.money", "cost.money-per-level")) {
                if (s.contains(cost) && (!s.isInt(cost) && !s.isDouble(cost) || s.getDouble(cost) < 0)) {
                    errors.add(where + "." + cost + ": debe ser un número >= 0");
                }
            }
            sound(where + ".sound", s.getString("sound"));
            String particle = s.getString("particle");
            if (particle != null && !particle.isEmpty() && !PARTICLE.matcher(particle).matches()) {
                errors.add(where + ".particle: nombre inválido '" + particle + "'");
            }
            miniMessage(where + ".name", s.getString("name"));
            Set<String> placeholders = new HashSet<>(COMMON);
            ConfigurationSection effectSection = s.getConfigurationSection("effect");
            if (effectSection == null) {
                errors.add(where + ": falta la sección effect");
            } else {
                validateEffect(where + ".effect", effectSection, triggers, max, placeholders);
            }
            if (s.contains("conditions") && !s.isConfigurationSection("conditions")) {
                errors.add(where + ".conditions: debe ser una sección (claves: " + String.join(", ", Conditions.KEYS) + ")");
            }
            try {
                Map<String, String> values = new HashMap<>();
                Conditions.parse(s.getConfigurationSection("conditions")).placeholders(values);
                placeholders.addAll(values.keySet());
            } catch (IllegalArgumentException ex) {
                errors.add(where + ".conditions: " + ex.getMessage());
            }
            if (s.contains("obtainable") && !s.isBoolean("obtainable")) {
                errors.add(where + ".obtainable: debe ser true o false");
            }
            for (String line : s.getStringList("description")) {
                miniMessage(where + ".description", line);
                Matcher matcher = PLACEHOLDER.matcher(line);
                while (matcher.find()) {
                    if (!placeholders.contains(matcher.group(1))) {
                        errors.add(where + ".description: %" + matcher.group(1) + "% no existe para este efecto (válidos: "
                                + String.join(", ", new java.util.TreeSet<>(placeholders)) + ")");
                    }
                }
            }
        }
    }

    private static void validateEffect(String where, ConfigurationSection section, Set<Trigger> triggers, int maxLevel, Set<String> placeholders) {
        EffectType type = EffectType.parse(section.getString("type"));
        if (type == null) {
            errors.add(where + ".type: '" + section.getString("type") + "' desconocido");
            return;
        }
        for (Trigger trigger : triggers) {
            if (!type.triggers().contains(trigger)) {
                errors.add(where + ": " + type + " no funciona con el trigger " + trigger + " (válidos: " + type.triggers() + ")");
            }
        }
        for (String param : type.params()) {
            for (String key : List.of(param, param + "-per-level")) {
                if (section.contains(key) && !section.isInt(key) && !section.isDouble(key)) {
                    errors.add(where + "." + key + ": debe ser un número");
                }
            }
        }
        if (type == EffectType.POTION_SELF || type == EffectType.POTION_TARGET) {
            String potion = section.getString("potion", "").toLowerCase(Locale.ROOT).replace("minecraft:", "");
            if (!POTIONS.contains(potion)) {
                errors.add(where + ".potion: '" + potion + "' no es un efecto de poción vanilla");
            }
        }
        if (type == EffectType.PHOENIX) {
            for (String spec : section.getStringList("effects")) {
                String potion = spec.split(":")[0].toLowerCase(Locale.ROOT).replace("minecraft:", "");
                if (!POTIONS.contains(potion)) {
                    errors.add(where + ".effects: '" + spec + "' usa un efecto desconocido");
                }
            }
        }
        if (type == EffectType.VEINMINER || type == EffectType.MULTIPLY_DROPS) {
            for (String glob : section.getStringList("blocks")) {
                Pattern pattern = Pattern.compile(glob.trim().toUpperCase(Locale.ROOT).replace("*", "[A-Z0-9_]*"));
                boolean any = false;
                for (Material material : Material.values()) {
                    if (!material.isLegacy() && pattern.matcher(material.name()).matches()) {
                        any = true;
                        break;
                    }
                }
                if (!any) {
                    errors.add(where + ".blocks: '" + glob + "' no coincide con ningún bloque");
                }
            }
        }
        try {
            EnchantEffect effect = type.create(section);
            Map<String, String> values = new HashMap<>();
            for (int level = 1; level <= Math.max(1, maxLevel); level++) {
                effect.placeholders(level, values);
            }
            placeholders.addAll(values.keySet());
        } catch (IllegalArgumentException ex) {
            errors.add(where + ": " + ex.getMessage());
        }
    }

    // ── menus.yml ──

    private static final List<String> TITLES = List.of("enchant", "books", "disenchant", "admin", "admin-catalog", "inspect", "options");

    private static void validateMenus(YamlConfiguration menus) {
        String file = "menus.yml";
        material(file + " filler", menus.getString("filler"));
        for (String title : TITLES) {
            if (!menus.isString("titles." + title)) {
                errors.add(file + ": falta titles." + title);
            }
            miniMessage(file + " titles." + title, menus.getString("titles." + title));
        }
        for (String value : List.of("values.on", "values.off")) {
            if (!menus.isString(value)) {
                errors.add(file + ": falta " + value);
            }
            miniMessage(file + " " + value, menus.getString(value));
        }
        ConfigurationSection status = menus.getConfigurationSection("status");
        if (status == null) {
            errors.add(file + ": falta la sección status");
        } else {
            for (String key : status.getKeys(false)) {
                miniMessage(file + " status." + key, status.getString(key));
            }
        }
        ConfigurationSection items = menus.getConfigurationSection("items");
        if (items == null) {
            errors.add(file + ": falta la sección items");
            return;
        }
        for (String key : items.getKeys(false)) {
            ConfigurationSection item = items.getConfigurationSection(key);
            if (item == null) {
                errors.add(file + " items." + key + ": debe ser una sección");
                continue;
            }
            if (item.contains("material")) {
                material(file + " items." + key + ".material", item.getString("material"));
            }
            if (item.contains("locked-material")) {
                material(file + " items." + key + ".locked-material", item.getString("locked-material"));
            }
            miniMessage(file + " items." + key + ".name", item.getString("name"));
            for (String line : item.getStringList("lore")) {
                miniMessage(file + " items." + key + ".lore", line);
            }
        }
    }

    // ── helpers ──

    private static YamlConfiguration load(File dir, String name) {
        File file = new File(dir, name);
        YamlConfiguration yaml = new YamlConfiguration();
        if (!file.isFile()) {
            errors.add(name + ": no existe");
            return yaml;
        }
        try {
            yaml.load(file);
        } catch (Exception ex) {
            errors.add(name + ": YAML inválido: " + ex.getMessage());
        }
        return yaml;
    }

    private static void require(YamlConfiguration yaml, String file, String... paths) {
        for (String path : paths) {
            if (!yaml.contains(path)) {
                errors.add(file + ": falta '" + path + "'");
            }
        }
    }

    private static void oneOf(YamlConfiguration yaml, String file, String path, String... allowed) {
        String value = yaml.getString(path);
        if (value == null) {
            errors.add(file + ": falta '" + path + "'");
            return;
        }
        for (String option : allowed) {
            if (option.equalsIgnoreCase(value)) {
                return;
            }
        }
        errors.add(file + ": " + path + " = '" + value + "' (válidos: " + String.join(", ", allowed) + ")");
    }

    private static void duration(YamlConfiguration yaml, String file, String... paths) {
        for (String path : paths) {
            String value = yaml.getString(path);
            if (value == null) {
                errors.add(file + ": falta la duración '" + path + "'");
            } else if (!Durations.valid(value)) {
                errors.add(file + ": " + path + " = '" + value + "' no es una duración (15s, 2m, 1h30m)");
            }
        }
    }

    private static void range(YamlConfiguration yaml, String file, String path, int min, int max) {
        if (!yaml.contains(path)) {
            errors.add(file + ": falta '" + path + "'");
            return;
        }
        double value = yaml.getDouble(path);
        if (value < min || value > max) {
            errors.add(file + ": " + path + " = " + value + " (debe estar entre " + min + " y " + max + ")");
        }
    }

    private static void material(String where, String name) {
        Material material = name == null ? null : Material.matchMaterial(name);
        if (material == null || material.name().endsWith("AIR")) {
            errors.add(where + ": material '" + name + "' inválido");
        }
    }

    private static boolean block(String name) {
        Material material = Material.matchMaterial(name);
        return material != null && !material.name().endsWith("AIR");
    }

    private static void miniMessage(String where, String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        try {
            String probe = text.replaceAll("%[a-z_]+%", "x");
            MM.deserialize(probe);
            int open = probe.length() - probe.replace("<", "").length();
            int close = probe.length() - probe.replace(">", "").length();
            if (open != close) {
                errors.add(where + ": '<' y '>' desequilibrados");
            }
        } catch (RuntimeException ex) {
            errors.add(where + ": MiniMessage inválido: " + ex.getMessage());
        }
    }

    private static void sound(String where, String spec) {
        if (spec == null || spec.isEmpty()) {
            return;
        }
        if (!spec.matches("(minecraft:)?[a-z0-9_.]+(:\\d+(\\.\\d+)?){0,2}")) {
            errors.add(where + ": sonido '" + spec + "' debe ser clave.del.sonido:volumen:tono");
        }
    }

    private static void finish() {
        for (String warning : warnings) {
            System.out.println("AVISO  " + warning);
        }
        for (String error : errors) {
            System.out.println("ERROR  " + error);
        }
        if (!errors.isEmpty()) {
            System.out.println("VALIDACIÓN FALLIDA: " + errors.size() + " error(es)");
            System.exit(1);
        }
        System.out.println("YAML OK: config.yml, enchants.yml, menus.yml, plugin.yml");
    }
}
