package dev.privalo.enchants.enchant;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.util.Text;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Endermite;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Silverfish;
import org.bukkit.entity.SkeletonHorse;
import org.bukkit.entity.Spider;
import org.bukkit.entity.WaterMob;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Zoglin;
import org.bukkit.entity.Zombie;
import org.bukkit.entity.ZombieHorse;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Optional requirements of an enchantment (enchants.yml → conditions), checked before the activation chance.
 * Every key is optional; an empty section always passes.
 */
public record Conditions(
        String time,
        double holderBelowHealth,
        double holderAboveHealth,
        double targetBelowHealth,
        Set<String> targets,
        Boolean critical,
        Boolean sneaking,
        Boolean inWater,
        Boolean gliding,
        Boolean blocking,
        Boolean raining,
        Set<World.Environment> dimensions,
        Set<EntityDamageEvent.DamageCause> causes) {

    /** Keys accepted in a conditions section (also used by validate-yaml.sh). */
    public static final List<String> KEYS = List.of("time", "holder-below-health-percent", "holder-above-health-percent",
            "target-below-health-percent", "targets", "critical", "sneaking", "in-water", "gliding", "blocking", "raining",
            "dimensions", "causes");

    /** Target groups accepted by "targets". */
    public static final Set<String> TARGET_TYPES = Set.of("PLAYER", "MONSTER", "ANIMAL", "UNDEAD", "ARTHROPOD", "AQUATIC", "BOSS");

    public static final Conditions NONE = new Conditions("any", 100, 0, 100, Set.of(), null, null, null, null, null, null,
            Set.of(), Set.of());

    /** Parses a section; throws IllegalArgumentException with a readable reason. Null section = no conditions. */
    public static Conditions parse(ConfigurationSection section) {
        if (section == null) {
            return NONE;
        }
        for (String key : section.getKeys(false)) {
            if (!KEYS.contains(key)) {
                throw new IllegalArgumentException("conditions: clave desconocida '" + key + "'");
            }
        }
        String time = section.getString("time", "any").trim().toLowerCase(Locale.ROOT);
        if (!time.equals("any") && !time.equals("day") && !time.equals("night")) {
            throw new IllegalArgumentException("conditions.time debe ser any, day o night");
        }
        Set<String> targets = new HashSet<>();
        for (String raw : section.getStringList("targets")) {
            String type = raw.trim().toUpperCase(Locale.ROOT);
            if (!TARGET_TYPES.contains(type)) {
                throw new IllegalArgumentException("conditions.targets: '" + raw + "' desconocido (" + TARGET_TYPES + ")");
            }
            targets.add(type);
        }
        Set<World.Environment> dimensions = EnumSet.noneOf(World.Environment.class);
        for (String raw : section.getStringList("dimensions")) {
            try {
                dimensions.add(World.Environment.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("conditions.dimensions: '" + raw + "' no es NORMAL, NETHER ni THE_END", ex);
            }
        }
        Set<EntityDamageEvent.DamageCause> causes = EnumSet.noneOf(EntityDamageEvent.DamageCause.class);
        for (String raw : section.getStringList("causes")) {
            try {
                causes.add(EntityDamageEvent.DamageCause.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("conditions.causes: '" + raw + "' no es una causa de daño", ex);
            }
        }
        return new Conditions(time,
                section.getDouble("holder-below-health-percent", 100),
                section.getDouble("holder-above-health-percent", 0),
                section.getDouble("target-below-health-percent", 100),
                Collections.unmodifiableSet(targets),
                bool(section, "critical"), bool(section, "sneaking"), bool(section, "in-water"),
                bool(section, "gliding"), bool(section, "blocking"), bool(section, "raining"),
                Collections.unmodifiableSet(dimensions), Collections.unmodifiableSet(causes));
    }

    private static Boolean bool(ConfigurationSection section, String key) {
        return section.contains(key) ? section.getBoolean(key) : null;
    }

    /** Whether the context meets every condition. Simulated activations (admin tests) skip them. */
    public boolean test(EffectContext context) {
        if (this == NONE || context.simulated()) {
            return true;
        }
        Player player = context.player();
        World world = player.getWorld();
        if (!time.equals("any")) {
            long ticks = world.getTime();
            boolean night = ticks >= 13000 && ticks < 23000;
            if (night != time.equals("night")) {
                return false;
            }
        }
        double holder = percent(player);
        if (holder > holderBelowHealth || holder < holderAboveHealth) {
            return false;
        }
        LivingEntity target = context.target();
        if (targetBelowHealth < 100 && (target == null || percent(target) > targetBelowHealth)) {
            return false;
        }
        if (!targets.isEmpty() && (target == null || !matchesTarget(target))) {
            return false;
        }
        if (critical != null && critical != isCritical(player)) {
            return false;
        }
        if (sneaking != null && sneaking != player.isSneaking()) {
            return false;
        }
        if (inWater != null && inWater != player.isInWater()) {
            return false;
        }
        if (gliding != null && gliding != player.isGliding()) {
            return false;
        }
        if (blocking != null && blocking != player.isBlocking()) {
            return false;
        }
        if (raining != null && raining != world.hasStorm()) {
            return false;
        }
        if (!dimensions.isEmpty() && !dimensions.contains(world.getEnvironment())) {
            return false;
        }
        return causes.isEmpty() || (context.cause() != null && causes.contains(context.cause()));
    }

    private boolean matchesTarget(LivingEntity entity) {
        for (String type : targets) {
            boolean match = switch (type) {
                case "PLAYER" -> entity instanceof Player;
                case "MONSTER" -> entity instanceof Enemy;
                case "ANIMAL" -> entity instanceof Animals;
                case "UNDEAD" -> entity instanceof Zombie || entity instanceof AbstractSkeleton || entity instanceof Phantom
                        || entity instanceof Wither || entity instanceof Zoglin || entity instanceof SkeletonHorse
                        || entity instanceof ZombieHorse;
                case "ARTHROPOD" -> entity instanceof Spider || entity instanceof Silverfish || entity instanceof Endermite
                        || entity instanceof Bee;
                case "AQUATIC" -> entity instanceof WaterMob;
                case "BOSS" -> entity instanceof Boss;
                default -> false;
            };
            if (match) {
                return true;
            }
        }
        return false;
    }

    /** Vanilla critical hit: falling, not on the ground, not climbing, swimming or flying. */
    private static boolean isCritical(Player player) {
        return player.getFallDistance() > 0 && !player.isOnGround() && !player.isClimbing() && !player.isInWater()
                && !player.isGliding() && !player.isFlying();
    }

    private static double percent(LivingEntity entity) {
        AttributeInstance max = entity.getAttribute(Attribute.MAX_HEALTH);
        double limit = max == null ? 20 : max.getValue();
        return limit <= 0 ? 0 : entity.getHealth() / limit * 100;
    }

    /** Placeholders for description lines: %holder_health%, %holder_min_health%, %target_health%. */
    public void placeholders(Map<String, String> out) {
        out.put("holder_health", Text.number(holderBelowHealth));
        out.put("holder_min_health", Text.number(holderAboveHealth));
        out.put("target_health", Text.number(targetBelowHealth));
    }
}
