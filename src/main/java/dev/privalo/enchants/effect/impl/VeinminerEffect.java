package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Breaks the connected blocks of the same kind (ores, logs...). "blocks" accepts material names and
 * patterns with * ("*_ORE", "*_LOG"); deepslate and normal variants of an ore count as the same vein.
 */
public final class VeinminerEffect implements EnchantEffect {

    private final Scaled maxBlocks;
    private final boolean requireSneak;
    private final List<Pattern> patterns;

    public VeinminerEffect(ConfigurationSection section) {
        this.maxBlocks = Scaled.read(section, "max-blocks", 8);
        this.requireSneak = section.getBoolean("require-sneak", false);
        this.patterns = patterns(section);
        if (patterns.isEmpty()) {
            throw new IllegalArgumentException("blocks está vacío");
        }
        if (maxBlocks.base() < 1) {
            throw new IllegalArgumentException("max-blocks debe ser >= 1");
        }
    }

    /** Reads "blocks": material names and patterns with *. */
    static List<Pattern> patterns(ConfigurationSection section) {
        List<Pattern> patterns = new ArrayList<>();
        for (String raw : section.getStringList("blocks")) {
            String glob = raw.trim().toUpperCase(Locale.ROOT);
            if (!glob.matches("[A-Z0-9_*]+")) {
                throw new IllegalArgumentException("blocks: '" + raw + "' no es un material ni un patrón con *");
            }
            patterns.add(Pattern.compile(glob.replace("*", "[A-Z0-9_]*")));
        }
        return patterns;
    }

    public boolean accepts(Material material) {
        return matches(patterns, material);
    }

    static boolean matches(List<Pattern> patterns, Material material) {
        String name = material.name();
        for (Pattern pattern : patterns) {
            if (pattern.matcher(name).matches()) {
                return true;
            }
        }
        return false;
    }

    /** Same vein: identical material, or the deepslate/normal pair of the same ore. */
    public static boolean sameVein(Material origin, Material other) {
        return origin == other || strip(origin.name()).equals(strip(other.name()));
    }

    private static String strip(String name) {
        return name.startsWith("DEEPSLATE_") ? name.substring("DEEPSLATE_".length()) : name;
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        if (context.block() == null || (requireSneak && !context.player().isSneaking())) {
            return false;
        }
        Material origin = context.block().getType();
        if (!accepts(origin)) {
            return false;
        }
        context.vein(maxBlocks.intAt(level), material -> sameVein(origin, material));
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("max_blocks", maxBlocks.text(level));
        out.put("sneak", requireSneak ? "agachado" : "siempre");
    }
}
