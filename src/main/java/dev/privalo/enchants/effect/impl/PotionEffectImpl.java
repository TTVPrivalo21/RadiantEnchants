package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.enchant.Trigger;
import dev.privalo.enchants.util.Fx;
import dev.privalo.enchants.util.Roman;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;
import java.util.Map;

/**
 * Applies a potion effect to the target (POTION_TARGET) or to the holder (POTION_SELF).
 * amplifier is the visible level (1 = I); duration is in seconds. PASSIVE effects are refreshed silently.
 */
public final class PotionEffectImpl implements EnchantEffect {

    private final boolean onTarget;
    private final String potionName;
    private final Scaled amplifier;
    private final Scaled duration;
    private PotionEffectType type;

    public PotionEffectImpl(ConfigurationSection section, boolean onTarget) {
        this.onTarget = onTarget;
        this.potionName = section.getString("potion", "").trim().toLowerCase(Locale.ROOT);
        this.amplifier = Scaled.read(section, "amplifier", 1);
        this.duration = Scaled.read(section, "duration", 5);
        if (!potionName.matches("(minecraft:)?[a-z_]+")) {
            throw new IllegalArgumentException("potion '" + potionName + "' no es un efecto válido");
        }
        if (duration.base() <= 0) {
            throw new IllegalArgumentException("duration debe ser > 0");
        }
    }

    /** Resolved on first use: the registry is only available on a running server. */
    private PotionEffectType type() {
        if (type == null) {
            type = Fx.potion(potionName);
        }
        return type;
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        PotionEffectType resolved = type();
        if (resolved == null) {
            return false;
        }
        LivingEntity entity = onTarget ? context.target() : context.player();
        if (entity == null || entity.isDead() || (onTarget && entity.equals(context.player()) && !context.simulated())) {
            return false;
        }
        int amp = Math.max(0, amplifier.intAt(level) - 1);
        boolean passive = context.trigger() == Trigger.PASSIVE;
        int ticks = (int) Math.max(20, Math.round(duration.at(level) * 20));
        PotionEffect current = entity.getPotionEffect(resolved);
        if (passive && current != null
                && (current.getAmplifier() > amp || (current.getAmplifier() == amp && current.getDuration() > ticks / 2))) {
            return false;
        }
        return entity.addPotionEffect(new PotionEffect(resolved, ticks, amp, passive, !passive, true));
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("potion", potionName.replace("minecraft:", "").replace('_', ' '));
        out.put("amplifier", Roman.of(Math.max(1, amplifier.intAt(level))));
        out.put("duration", duration.text(level));
    }
}
