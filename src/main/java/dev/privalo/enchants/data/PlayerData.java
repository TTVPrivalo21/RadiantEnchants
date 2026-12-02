package dev.privalo.enchants.data;

import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Locale;

/** Per-player counters (enchants applied, extracted, activations, books). Only touched on the main thread. */
public final class PlayerData {

    /** Counter names, also used as YAML keys and PlaceholderAPI suffixes. */
    public enum Stat {
        APPLIED, EXTRACTED, PROCS, BOOKS_SUCCESS, BOOKS_FAILED;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final long[] values = new long[Stat.values().length];
    private boolean dirty;
    private boolean loaded;

    /** True once the file on disk has been merged in (or there was no file). */
    public boolean loaded() {
        return loaded;
    }

    public void markLoaded() {
        loaded = true;
    }

    public PlayerData copy() {
        PlayerData copy = new PlayerData();
        System.arraycopy(values, 0, copy.values, 0, values.length);
        copy.loaded = loaded;
        return copy;
    }

    public long get(Stat stat) {
        return values[stat.ordinal()];
    }

    public void add(Stat stat, long amount) {
        if (amount != 0) {
            values[stat.ordinal()] += amount;
            dirty = true;
        }
    }

    public boolean dirty() {
        return dirty;
    }

    public void clean() {
        dirty = false;
    }

    /** Adds what was loaded from disk to the counters gathered while the load was running. */
    public void merge(PlayerData loaded) {
        for (Stat stat : Stat.values()) {
            values[stat.ordinal()] += loaded.get(stat);
        }
    }

    public String serialize(String name) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("name", name);
        for (Stat stat : Stat.values()) {
            yaml.set(stat.key(), get(stat));
        }
        return yaml.saveToString();
    }

    public static PlayerData parse(YamlConfiguration yaml) {
        PlayerData data = new PlayerData();
        for (Stat stat : Stat.values()) {
            data.values[stat.ordinal()] = Math.max(0, yaml.getLong(stat.key(), 0));
        }
        return data;
    }
}
