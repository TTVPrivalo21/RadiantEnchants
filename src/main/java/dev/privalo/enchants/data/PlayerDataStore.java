package dev.privalo.enchants.data;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.util.Durations;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Player counters in plugins/RadiantEnchants/data/players/&lt;uuid&gt;.yml. Disk I/O runs on one dedicated thread
 * (ordered writes, never on the main thread); snapshots are taken on the main thread, files are written atomically
 * and everything pending is flushed on shutdown.
 */
public final class PlayerDataStore implements Listener {

    private final RadiantEnchants plugin;
    private final Path folder;
    private final Map<UUID, PlayerData> cache = new HashMap<>();
    private ExecutorService io;
    private BukkitTask autosave;

    public PlayerDataStore(RadiantEnchants plugin) {
        this.plugin = plugin;
        this.folder = plugin.getDataFolder().toPath().resolve("data").resolve("players");
    }

    public void start() {
        io = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "RadiantEnchants-IO");
            thread.setDaemon(true);
            return thread;
        });
        for (Player player : Bukkit.getOnlinePlayers()) {
            load(player.getUniqueId());
        }
        reload();
    }

    /** (Re)schedules the autosave with storage.save-interval. */
    public void reload() {
        if (autosave != null) {
            autosave.cancel();
        }
        long ticks = Durations.ticks(plugin.getConfig().getString("storage.save-interval", "5m"), 6000);
        autosave = Bukkit.getScheduler().runTaskTimer(plugin, this::saveDirty, ticks, ticks);
    }

    /** Counters of a player (online players are always cached; others get a temporary empty entry). */
    public PlayerData get(UUID uuid) {
        return cache.computeIfAbsent(uuid, id -> new PlayerData());
    }

    public void add(Player player, PlayerData.Stat stat, long amount) {
        get(player.getUniqueId()).add(stat, amount);
    }

    private void load(UUID uuid) {
        cache.computeIfAbsent(uuid, id -> new PlayerData());
        Path file = file(uuid);
        submit(() -> {
            PlayerData loaded = read(file);
            if (!plugin.isEnabled()) {
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                PlayerData current = cache.get(uuid);
                if (current != null && !current.loaded()) {
                    boolean wasDirty = current.dirty();
                    if (loaded != null) {
                        current.merge(loaded);
                    }
                    current.markLoaded();
                    if (!wasDirty) {
                        current.clean();
                    }
                }
            });
        });
    }

    /** Reads a player file on the I/O thread; null when it does not exist or is unreadable. */
    private PlayerData read(Path file) {
        if (!Files.isRegularFile(file)) {
            return null;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException ex) {
            plugin.getLogger().warning("No se pudo leer " + file.getFileName() + ": " + ex.getMessage());
            return null;
        }
        return PlayerData.parse(yaml);
    }

    private void save(UUID uuid, PlayerData data) {
        if (!data.dirty()) {
            return;
        }
        String name = Bukkit.getOfflinePlayer(uuid).getName();
        String label = name == null ? uuid.toString() : name;
        PlayerData snapshot = data.copy();
        data.clean();
        Path file = file(uuid);
        submit(() -> {
            if (!snapshot.loaded()) {
                // the disk copy was never merged (quick join/quit or offline counters): add it instead of overwriting
                PlayerData existing = read(file);
                if (existing != null) {
                    snapshot.merge(existing);
                }
            }
            write(file, snapshot.serialize(label));
        });
    }

    private void write(Path file, String content) {
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temp, content, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("No se pudo guardar " + file.getFileName() + ": " + ex.getMessage());
        }
    }

    /** Queues the save of every modified player and forgets players who are no longer online. */
    public void saveDirty() {
        for (Map.Entry<UUID, PlayerData> entry : Map.copyOf(cache).entrySet()) {
            save(entry.getKey(), entry.getValue());
            if (Bukkit.getPlayer(entry.getKey()) == null) {
                cache.remove(entry.getKey());
            }
        }
    }

    private void submit(Runnable task) {
        if (io == null || io.isShutdown()) {
            task.run();
            return;
        }
        try {
            io.execute(task);
        } catch (RejectedExecutionException ex) {
            task.run();
        }
    }

    /** Flushes everything and stops the I/O thread (waits up to 10 s). */
    public void shutdown() {
        if (autosave != null) {
            autosave.cancel();
            autosave = null;
        }
        saveDirty();
        if (io != null) {
            io.shutdown();
            try {
                if (!io.awaitTermination(10, TimeUnit.SECONDS)) {
                    plugin.getLogger().warning("El guardado de datos tardó más de 10 s; algunos cambios podrían perderse.");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            io = null;
        }
        cache.clear();
    }

    private Path file(UUID uuid) {
        return folder.resolve(uuid + ".yml");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        load(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        PlayerData data = cache.remove(uuid);
        if (data != null) {
            save(uuid, data);
        }
    }
}
