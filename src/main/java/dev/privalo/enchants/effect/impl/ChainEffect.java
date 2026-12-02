package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.effect.InternalDamage;
import dev.privalo.enchants.enchant.Trigger;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * CHAIN: a spark jumps from the target to the nearest other entities (up to "targets" jumps within "radius"
 * of the previous one). SHOCKWAVE: every entity within "radius" of the target (or of the holder when there is no
 * target) takes the damage and a small push. Players are only hit when "hit-players" is true.
 */
public final class ChainEffect implements EnchantEffect {

    private final boolean wave;
    private final Scaled damage;
    private final Scaled radius;
    private final Scaled targets;
    private final boolean hitPlayers;

    public ChainEffect(ConfigurationSection section, boolean wave) {
        this.wave = wave;
        this.damage = Scaled.read(section, "damage", 3);
        this.radius = Scaled.read(section, "radius", wave ? 3 : 5).capped(16);
        this.targets = Scaled.read(section, "targets", 3);
        this.hitPlayers = section.getBoolean("hit-players", false);
        if (damage.base() <= 0) {
            throw new IllegalArgumentException("damage debe ser > 0");
        }
        if (radius.base() <= 0 || radius.base() > 16) {
            throw new IllegalArgumentException("radius debe estar entre 0 y 16 (con -per-level nunca pasa de 16)");
        }
    }

    private boolean valid(Entity entity, Player holder, Set<Entity> done) {
        return entity instanceof LivingEntity living && !living.isDead() && !entity.equals(holder) && !done.contains(entity)
                && (hitPlayers || !(entity instanceof Player)) && !(entity instanceof org.bukkit.entity.ArmorStand);
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        Player holder = context.player();
        LivingEntity origin = context.target();
        double range = radius.at(level);
        double amount = damage.at(level);
        Set<Entity> done = new HashSet<>();
        done.add(holder);
        if (origin != null) {
            done.add(origin);
        }
        if (wave) {
            // defensive waves start at the holder and also hit the attacker; offensive ones start at the target
            boolean defensive = context.trigger() == Trigger.DEFEND || context.trigger() == Trigger.HURT;
            if (defensive && origin != null) {
                done.remove(origin);
            }
            Location center = (origin != null && !defensive ? origin : holder).getLocation();
            int hit = 0;
            for (Entity entity : center.getWorld().getNearbyEntities(center, range, range / 2 + 1, range)) {
                if (valid(entity, holder, done)) {
                    LivingEntity living = (LivingEntity) entity;
                    InternalDamage.deal(living, amount, holder);
                    Vector push = living.getLocation().toVector().subtract(center.toVector()).setY(0);
                    if (push.lengthSquared() > 1.0E-4) {
                        living.setVelocity(living.getVelocity().add(push.normalize().multiply(0.5).setY(0.3)));
                    }
                    hit++;
                }
            }
            center.getWorld().spawnParticle(Particle.EXPLOSION, center.clone().add(0, 0.5, 0), 1);
            return hit > 0;
        }
        if (origin == null) {
            return false;
        }
        LivingEntity from = origin;
        int jumps = Math.max(1, targets.intAt(level));
        List<LivingEntity> chain = new ArrayList<>();
        for (int i = 0; i < jumps; i++) {
            LivingEntity next = null;
            double best = range * range;
            for (Entity entity : from.getNearbyEntities(range, range, range)) {
                double distance = entity.getLocation().distanceSquared(from.getLocation());
                if (valid(entity, holder, done) && distance <= best) {
                    best = distance;
                    next = (LivingEntity) entity;
                }
            }
            if (next == null) {
                break;
            }
            line(from.getLocation().add(0, 1, 0), next.getLocation().add(0, 1, 0));
            done.add(next);
            chain.add(next);
            from = next;
        }
        for (LivingEntity entity : chain) {
            InternalDamage.deal(entity, amount, holder);
        }
        return !chain.isEmpty();
    }

    private static void line(Location from, Location to) {
        Vector step = to.toVector().subtract(from.toVector());
        double length = step.length();
        if (length < 0.1) {
            return;
        }
        step.multiply(0.4 / length);
        Location point = from.clone();
        for (double travelled = 0; travelled < length; travelled += 0.4) {
            point.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, point, 1, 0, 0, 0, 0);
            point.add(step);
        }
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("damage", damage.text(level));
        out.put("radius", radius.text(level));
        out.put("targets", targets.text(level));
    }
}
