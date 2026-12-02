package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.util.Vector;

import java.util.Map;

/**
 * Attracts dropped items (that the holder may pick up) and experience orbs within "radius" towards the holder.
 * "orbs: false" leaves experience alone.
 */
public final class MagnetEffect implements EnchantEffect {

    private final Scaled radius;
    private final boolean orbs;

    public MagnetEffect(ConfigurationSection section) {
        this.radius = Scaled.read(section, "radius", 4).capped(16);
        this.orbs = section.getBoolean("orbs", true);
        if (radius.base() <= 0 || radius.base() > 16) {
            throw new IllegalArgumentException("radius debe estar entre 0 y 16 (con -per-level nunca pasa de 16)");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        double range = radius.at(level);
        Location center = context.player().getLocation().add(0, 0.5, 0);
        int moved = 0;
        for (Entity entity : context.player().getNearbyEntities(range, range, range)) {
            boolean pickable = entity instanceof Item item && item.getPickupDelay() <= 0 && item.canPlayerPickup()
                    && (item.getOwner() == null || item.getOwner().equals(context.player().getUniqueId()));
            if (!pickable && !(orbs && entity instanceof ExperienceOrb)) {
                continue;
            }
            Vector pull = center.toVector().subtract(entity.getLocation().toVector());
            if (pull.lengthSquared() < 0.5) {
                continue;
            }
            entity.setVelocity(pull.normalize().multiply(0.45));
            moved++;
        }
        return moved > 0;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("radius", radius.text(level));
    }
}
