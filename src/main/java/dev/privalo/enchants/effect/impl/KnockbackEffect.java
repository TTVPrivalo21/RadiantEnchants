package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

import java.util.Map;

/**
 * Pushes the target away from the holder (strength in blocks/tick, "lift" upwards).
 * With "pull: true" it does the opposite and drags the target towards the holder.
 */
public final class KnockbackEffect implements EnchantEffect {

    private final Scaled strength;
    private final Scaled lift;
    private final boolean pull;

    public KnockbackEffect(ConfigurationSection section, boolean pull) {
        this.strength = Scaled.read(section, "strength", 0.8).capped(6);
        this.lift = Scaled.read(section, "lift", 0.3);
        this.pull = pull;
        if (strength.base() <= 0 || strength.base() > 6) {
            throw new IllegalArgumentException("strength debe estar entre 0 y 6 (con -per-level nunca pasa de 6)");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        LivingEntity target = context.target();
        if (target == null || target.isDead() || target.equals(context.player())) {
            return false;
        }
        Vector direction = target.getLocation().toVector().subtract(context.player().getLocation().toVector()).setY(0);
        if (direction.lengthSquared() < 1.0E-4) {
            direction = context.player().getLocation().getDirection().setY(0);
        }
        if (direction.lengthSquared() < 1.0E-4) {
            return false;
        }
        direction.normalize().multiply(pull ? -strength.at(level) : strength.at(level));
        direction.setY(Math.min(1.5, lift.at(level)));
        target.setVelocity(target.getVelocity().add(direction));
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("strength", strength.text(level));
        out.put("lift", lift.text(level));
    }
}
