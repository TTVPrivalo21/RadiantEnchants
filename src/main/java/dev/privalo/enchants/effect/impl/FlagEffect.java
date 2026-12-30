package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Effects that only ask the listener to do something with the event:
 * DURABILITY_SAVE (cancel the durability loss), MULTIPLY_DROPS ("copies" extra copies of every drop, optionally
 * only from "blocks"),
 * REPLANT (replant mature crops) and EXCAVATE (break a square of "radius" around the block).
 */
public final class FlagEffect implements EnchantEffect {

    /** What the flag does. */
    public enum Kind { DURABILITY_SAVE, MULTIPLY_DROPS, REPLANT, EXCAVATE }

    private final Kind kind;
    private final Scaled value;
    /** MULTIPLY_DROPS: blocks it works on (empty = any). */
    private final List<Pattern> blocks;

    public FlagEffect(ConfigurationSection section, Kind kind) {
        this.kind = kind;
        this.blocks = kind == Kind.MULTIPLY_DROPS ? VeinminerEffect.patterns(section) : List.of();
        this.value = switch (kind) {
            case MULTIPLY_DROPS -> Scaled.read(section, "copies", 1).capped(8);
            case EXCAVATE -> Scaled.read(section, "radius", 1).capped(3);
            default -> new Scaled(1, 0);
        };
        if (kind == Kind.MULTIPLY_DROPS && (value.base() < 1 || value.base() > 8)) {
            throw new IllegalArgumentException("copies debe estar entre 1 y 8 (con -per-level nunca pasa de 8)");
        }
        if (kind == Kind.EXCAVATE && (value.base() < 1 || value.base() > 3)) {
            throw new IllegalArgumentException("radius debe estar entre 1 y 3 (con -per-level nunca pasa de 3)");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        switch (kind) {
            case DURABILITY_SAVE -> context.cancelEvent();
            case MULTIPLY_DROPS -> {
                if (context.drops() == null && context.block() == null && !context.simulated()) {
                    return false;
                }
                if (!blocks.isEmpty() && context.block() != null
                        && !VeinminerEffect.matches(blocks, context.block().getType())) {
                    return false;
                }
                context.extraDrops(value.intAt(level));
            }
            case REPLANT -> {
                if (context.block() == null || !(context.block().getBlockData() instanceof org.bukkit.block.data.Ageable crop)
                        || crop.getAge() < crop.getMaximumAge()) {
                    return false;
                }
                context.replant(true);
            }
            case EXCAVATE -> {
                if (context.block() == null) {
                    return false;
                }
                context.area(value.intAt(level));
            }
        }
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        switch (kind) {
            case MULTIPLY_DROPS -> out.put("copies", value.text(level));
            case EXCAVATE -> {
                out.put("radius", value.text(level));
                int side = value.intAt(level) * 2 + 1;
                out.put("size", side + "x" + side);
            }
            default -> out.put("kind", kind.name().toLowerCase(java.util.Locale.ROOT));
        }
    }
}
