package dev.privalo.enchants;

import dev.privalo.enchants.command.DisenchantCommand;
import dev.privalo.enchants.command.EnchantGiveCommand;
import dev.privalo.enchants.command.EnchantsCommand;
import dev.privalo.enchants.data.PlayerDataStore;
import dev.privalo.enchants.enchant.EnchantEngine;
import dev.privalo.enchants.enchant.EnchantRegistry;
import dev.privalo.enchants.enchant.EnchantService;
import dev.privalo.enchants.enchant.ItemEnchants;
import dev.privalo.enchants.gui.MenuManager;
import dev.privalo.enchants.hook.RadiantItemsHook;
import dev.privalo.enchants.hook.VaultHook;
import dev.privalo.enchants.listener.CombatListener;
import dev.privalo.enchants.listener.ItemListener;
import dev.privalo.enchants.listener.MiningListener;
import dev.privalo.enchants.listener.PassiveTask;
import dev.privalo.enchants.listener.ToolListener;
import dev.privalo.enchants.update.UpdateChecker;
import dev.privalo.enchants.update.Versions;
import dev.privalo.enchants.util.ConfigFile;
import dev.privalo.enchants.util.Messages;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** RadiantEnchants: custom enchantments engine with GUIs, books and RadiantItems compatibility. */
public final class RadiantEnchants extends JavaPlugin {

    private final Messages messages = new Messages();
    private final ConfigFile enchantsFile = new ConfigFile(this, "enchants.yml");
    private final ConfigFile menusFile = new ConfigFile(this, "menus.yml");
    private final Set<String> disabledWorlds = new HashSet<>();
    private final VaultHook vault = new VaultHook();
    private final RadiantItemsHook radiantItems = new RadiantItemsHook();

    private EnchantRegistry registry;
    private ItemEnchants items;
    private EnchantEngine engine;
    private EnchantService service;
    private PlayerDataStore data;
    private MenuManager menus;
    private MiningListener mining;
    private PassiveTask passive;
    private UpdateChecker updates;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        checkVersion();

        registry = new EnchantRegistry(getLogger());
        items = new ItemEnchants(this);
        engine = new EnchantEngine(this);
        service = new EnchantService(this);
        data = new PlayerDataStore(this);
        menus = new MenuManager(this);
        mining = new MiningListener(this);
        passive = new PassiveTask(this);
        updates = new UpdateChecker(this);

        loadFiles();
        data.start();
        passive.reload();

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(engine, this);
        pm.registerEvents(data, this);
        pm.registerEvents(menus, this);
        pm.registerEvents(mining, this);
        pm.registerEvents(new CombatListener(this), this);
        pm.registerEvents(new ItemListener(this), this);
        pm.registerEvents(new ToolListener(this), this);
        pm.registerEvents(updates, this);

        register("enchants", new EnchantsCommand(this));
        register("disenchant", new DisenchantCommand(this));
        register("enchantgive", new EnchantGiveCommand(this));

        if (pm.getPlugin("PlaceholderAPI") != null) {
            try {
                new dev.privalo.enchants.hook.EnchantsExpansion(this).register();
                getLogger().info("PlaceholderAPI detectado: placeholders %radiantenchants_*% registrados.");
            } catch (LinkageError ex) {
                getLogger().warning("No se pudo registrar la expansión de PlaceholderAPI: " + ex.getMessage());
            }
        }
        // economy plugins may register their Vault provider after us: link again once the server finished loading
        getServer().getScheduler().runTask(this, () -> {
            if (!vault.available()) {
                vault.setup(getLogger());
            }
        });
        updates.check();
        getLogger().info("RadiantEnchants " + getPluginMeta().getVersion() + " activado.");
    }

    @Override
    public void onDisable() {
        if (menus != null) {
            menus.closeAll();
        }
        if (passive != null) {
            passive.shutdown();
        }
        if (data != null) {
            data.shutdown();
        }
    }

    private void register(String name, TabExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().severe("Comando /" + name + " no declarado en plugin.yml");
            return;
        }
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    private void loadFiles() {
        reloadConfig();
        messages.load(getConfig());
        enchantsFile.load();
        menusFile.load();
        disabledWorlds.clear();
        for (String world : getConfig().getStringList("disabled-worlds")) {
            disabledWorlds.add(world.toLowerCase(Locale.ROOT));
        }
        registry.load(enchantsFile.get());
        vault.setup(getLogger());
        radiantItems.reload(getConfig(), getLogger());
        mining.reload();
    }

    /** /enchants admin reload: every YAML file and module. Returns the time it took in ms. */
    public long reloadAll() {
        long start = System.currentTimeMillis();
        loadFiles();
        data.reload();
        passive.reload();
        updates.check();
        return System.currentTimeMillis() - start;
    }

    /**
     * Compares the jar version with plugins/RadiantEnchants/.last-version, prints "versión anterior -> versión nueva"
     * (or the first install) when it changed, and only then rewrites the file.
     */
    private void checkVersion() {
        String current = getPluginMeta().getVersion();
        File file = new File(getDataFolder(), ".last-version");
        try {
            Files.createDirectories(getDataFolder().toPath());
            if (!file.isFile()) {
                getLogger().info("RadiantEnchants " + current + " instalado por primera vez.");
            } else {
                String previous = Files.readString(file.toPath(), StandardCharsets.UTF_8).trim();
                if (previous.equals(current)) {
                    return;
                }
                String direction = Versions.compare(previous, current) > 0 ? "DOWNGRADE" : "ACTUALIZACIÓN";
                getLogger().warning("============================================================");
                getLogger().warning(" RadiantEnchants " + direction + " detectada: " + (previous.isEmpty() ? "desconocida" : previous) + " -> " + current);
                getLogger().warning(" Revisa el README. Las claves nuevas usan su valor por defecto");
                getLogger().warning(" hasta que las añadas a tus archivos .yml.");
                getLogger().warning("============================================================");
            }
            Files.writeString(file.toPath(), current, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            getLogger().warning("No se pudo leer/escribir .last-version: " + ex.getMessage());
        }
    }

    public boolean disabledWorld(World world) {
        return world != null && disabledWorlds.contains(world.getName().toLowerCase(Locale.ROOT));
    }

    // ── accessors ──

    public Messages msg() {
        return messages;
    }

    public YamlConfiguration enchantsConfig() {
        return enchantsFile.get();
    }

    public YamlConfiguration menusConfig() {
        return menusFile.get();
    }

    public EnchantRegistry registry() {
        return registry;
    }

    public ItemEnchants items() {
        return items;
    }

    public EnchantEngine engine() {
        return engine;
    }

    public EnchantService service() {
        return service;
    }

    public PlayerDataStore data() {
        return data;
    }

    public MenuManager menus() {
        return menus;
    }

    public VaultHook vault() {
        return vault;
    }

    public RadiantItemsHook radiantItems() {
        return radiantItems;
    }

    public UpdateChecker updates() {
        return updates;
    }
}
