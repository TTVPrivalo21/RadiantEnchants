package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Map;

/**
 * Steals experience points: from a player target they are taken from them (never more than they have);
 * from mobs they are simply granted ("mob-points", 0 = only players).
 */
public final class XpStealEffect implements EnchantEffect {

    private final Scaled points;
    private final Scaled mobPoints;

    public XpStealEffect(ConfigurationSection section) {
        this.points = Scaled.read(section, "points", 3);
        this.mobPoints = Scaled.read(section, "mob-points", 1);
        if (points.base() <= 0) {
            throw new IllegalArgumentException("points debe ser > 0");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        LivingEntity target = context.target();
        Player holder = context.player();
        if (target instanceof Player victim && !victim.equals(holder)) {
            int amount = Math.min(points.intAt(level), victim.calculateTotalExperiencePoints());
            if (amount <= 0) {
                return false;
            }
            victim.setExperienceLevelAndProgress(victim.calculateTotalExperiencePoints() - amount);
            holder.giveExp(amount);
            return true;
        }
        int amount = mobPoints.intAt(level);
        if (amount <= 0 || (target == null && !context.simulated())) {
            return false;
        }
        holder.giveExp(amount);
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("points", points.text(level));
        out.put("mob_points", mobPoints.text(level));
    }
}
