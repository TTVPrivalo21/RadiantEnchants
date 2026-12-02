package dev.privalo.enchants.enchant;

import dev.privalo.enchants.effect.EffectType;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.util.Durations;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Loads enchants.yml → enchants.&lt;id&gt;. An invalid entry is skipped with a clear console error; the rest keep
 * working. Disabled entries are kept out of the registry, so their PDC data stays on items untouched.
 */
public final class EnchantRegistry {

    /** Valid enchantment ids (they are also NamespacedKey paths). */
    public static final String ID_PATTERN = "[a-z0-9_]{1,32}";

    private final Logger logger;
    private Map<String, EnchantDefinition> enchants = Map.of();
    private List<EnchantDefinition> sorted = List.of();

    public EnchantRegistry(Logger logger) {
        this.logger = logger;
    }

    public void load(YamlConfiguration yaml) {
        Map<String, EnchantDefinition> loaded = new LinkedHashMap<>();
        ConfigurationSection root = yaml.getConfigurationSection("enchants");
        if (root == null) {
            logger.severe("enchants.yml no tiene la sección 'enchants'; no hay encantamientos cargados.");
        } else {
            for (String id : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(id);
                if (section == null || !section.getBoolean("enabled", true)) {
                    continue;
                }
                try {
                    loaded.put(id, parse(id, section));
                } catch (IllegalArgumentException ex) {
                    logger.severe("enchants.yml → " + id + ": " + ex.getMessage() + " (encantamiento omitido)");
                }
            }
        }
        for (EnchantDefinition definition : loaded.values()) {
            for (String conflict : definition.conflicts()) {
                if (!loaded.containsKey(conflict) && !root.isConfigurationSection(conflict)) {
                    logger.warning("enchants.yml → " + definition.id() + ": conflicto con '" + conflict + "', que no existe.");
                }
            }
        }
        List<EnchantDefinition> order = new ArrayList<>(loaded.values());
        order.sort(Comparator.comparing(EnchantDefinition::tier).thenComparing(EnchantDefinition::id));
        enchants = Collections.unmodifiableMap(loaded);
        sorted = List.copyOf(order);
        logger.info(enchants.size() + " encantamiento(s) personalizados cargados.");
    }

    private static EnchantDefinition parse(String id, ConfigurationSection s) {
        if (!id.matches(ID_PATTERN)) {
            throw new IllegalArgumentException("el id debe usar solo a-z, 0-9 y _ (máx. 32)");
        }
        Tier tier = Tier.parse(s.getString("tier", "COMMON"));
        if (tier == null) {
            throw new IllegalArgumentException("tier '" + s.getString("tier") + "' inválido (COMMON, RARE, EPIC, LEGENDARY)");
        }
        int maxLevel = s.getInt("max-level", 1);
        if (maxLevel < 1 || maxLevel > 100) {
            throw new IllegalArgumentException("max-level debe estar entre 1 y 100");
        }
        Set<Category> categories = EnumSet.noneOf(Category.class);
        for (String raw : s.getStringList("categories")) {
            Category category = Category.parse(raw);
            if (category == null) {
                throw new IllegalArgumentException("categoría '" + raw + "' desconocida");
            }
            categories.addAll(category.expand());
        }
        if (categories.isEmpty()) {
            throw new IllegalArgumentException("categories está vacío");
        }
        Set<Trigger> triggers = EnumSet.noneOf(Trigger.class);
        List<String> rawTriggers = s.isList("trigger") ? s.getStringList("trigger") : List.of(s.getString("trigger", ""));
        for (String raw : rawTriggers) {
            Trigger trigger = Trigger.parse(raw);
            if (trigger == null) {
                throw new IllegalArgumentException("trigger '" + raw + "' desconocido");
            }
            triggers.add(trigger);
        }
        if (triggers.isEmpty()) {
            throw new IllegalArgumentException("falta trigger");
        }
        ConfigurationSection effectSection = s.getConfigurationSection("effect");
        if (effectSection == null) {
            throw new IllegalArgumentException("falta la sección effect");
        }
        EffectType type = EffectType.parse(effectSection.getString("type"));
        if (type == null) {
            throw new IllegalArgumentException("effect.type '" + effectSection.getString("type") + "' desconocido");
        }
        for (Trigger trigger : triggers) {
            if (!type.triggers().contains(trigger)) {
                throw new IllegalArgumentException("el efecto " + type + " no funciona con el trigger " + trigger
                        + " (válidos: " + type.triggers() + ")");
            }
        }
        EnchantEffect effect = type.create(effectSection);
        String cooldownText = s.getString("cooldown", "0s");
        if (!Durations.valid(cooldownText)) {
            throw new IllegalArgumentException("cooldown '" + cooldownText + "' no es una duración (5s, 2m...)");
        }
        Set<String> conflicts = new LinkedHashSet<>();
        for (String conflict : s.getStringList("conflicts")) {
            conflicts.add(conflict.trim().toLowerCase(Locale.ROOT));
        }
        conflicts.remove(id);
        return new EnchantDefinition(
                id,
                s.getString("name", id),
                List.copyOf(s.getStringList("description")),
                tier,
                maxLevel,
                Collections.unmodifiableSet(categories),
                Collections.unmodifiableSet(triggers),
                s.getDouble("chance", 100),
                s.getDouble("chance-per-level", 0),
                Durations.millis(cooldownText, 0),
                Collections.unmodifiableSet(conflicts),
                s.getBoolean("obtainable", true),
                s.getInt("cost.xp-levels", 0),
                s.getInt("cost.xp-levels-per-level", 0),
                s.getDouble("cost.money", 0),
                s.getDouble("cost.money-per-level", 0),
                type,
                effect,
                s.getString("sound", ""),
                s.getString("particle", ""),
                s.getBoolean("notify", true),
                Conditions.parse(s.getConfigurationSection("conditions")));
    }

    public EnchantDefinition get(String id) {
        return id == null ? null : enchants.get(id.toLowerCase(Locale.ROOT));
    }

    /** Every loaded enchantment, ordered by tier and id. */
    public List<EnchantDefinition> all() {
        return sorted;
    }

    public Collection<String> ids() {
        return enchants.keySet();
    }

    public int size() {
        return enchants.size();
    }
}
