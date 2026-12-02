package dev.privalo.enchants.util;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;

/** Native sounds, particles and potion effect types parsed from config strings. */
public final class Fx {

    private Fx() {
        throw new AssertionError("Clase de utilidades: no se instancia");
    }

    /** "entity.player.levelup:1:1.2" → plays it for one player at their position. */
    public static void sound(Player player, String spec) {
        Sound parsed = Sound.parse(spec);
        if (parsed != null) {
            player.playSound(player.getLocation(), parsed.key(), parsed.volume(), parsed.pitch());
        }
    }

    /** Plays a sound in the world at a location (everyone nearby hears it). */
    public static void sound(Location location, String spec) {
        Sound parsed = Sound.parse(spec);
        if (parsed != null && location.getWorld() != null) {
            location.getWorld().playSound(location, parsed.key(), parsed.volume(), parsed.pitch());
        }
    }

    /** Parsed sound spec "key:volume:pitch". */
    public record Sound(String key, float volume, float pitch) {

        public static Sound parse(String spec) {
            if (spec == null || spec.isBlank()) {
                return null;
            }
            String[] parts = spec.trim().split(":");
            int index = 0;
            String key = parts[index++].toLowerCase(Locale.ROOT);
            if (key.equals("minecraft") && parts.length > 1) {
                key = parts[index++].toLowerCase(Locale.ROOT);
            }
            float volume = 1f;
            float pitch = 1f;
            try {
                if (parts.length > index) {
                    volume = Float.parseFloat(parts[index++]);
                }
                if (parts.length > index) {
                    pitch = Float.parseFloat(parts[index]);
                }
            } catch (NumberFormatException ex) {
                return null;
            }
            return new Sound(key, volume, pitch);
        }
    }

    /** Particle by name (FLAME, heart...); only particles that need no extra data. */
    public static Particle particle(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        NamespacedKey key = NamespacedKey.fromString(name.trim().toLowerCase(Locale.ROOT));
        Particle particle = key == null ? null : Registry.PARTICLE_TYPE.get(key);
        if (particle == null || particle.getDataType() != Void.class) {
            return null;
        }
        return particle;
    }

    public static void burst(Location location, Particle particle, int count) {
        World world = location.getWorld();
        if (world != null && particle != null) {
            world.spawnParticle(particle, location, count, 0.4, 0.6, 0.4, 0.05);
        }
    }

    /** Potion effect type by vanilla key ("slowness", "minecraft:haste"), or null. */
    public static PotionEffectType potion(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        NamespacedKey key = NamespacedKey.fromString(name.trim().toLowerCase(Locale.ROOT));
        return key == null ? null : Registry.EFFECT.get(key);
    }
}
