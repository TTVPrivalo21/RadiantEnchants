package dev.privalo.enchants.enchant;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.data.PlayerData;
import dev.privalo.enchants.util.Fx;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Player-facing operations shared by GUIs, commands and listeners: buying enchantments and books, applying books
 * and extracting enchantments. Every cost is checked before anything is taken.
 */
public final class EnchantService {

    /** Result of an operation that may consume an item (books). */
    public enum Outcome {
        /** Done. */
        APPLIED,
        /** The roll failed: the book is used up, the item keeps its enchantments. */
        FAILED,
        /** Not possible (reason already sent to the player): nothing was consumed. */
        REJECTED
    }

    private final RadiantEnchants plugin;

    public EnchantService(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration config() {
        return plugin.getConfig();
    }

    /** Vault costs apply only when economy.enabled is true and an economy provider is linked. */
    public boolean economy() {
        return config().getBoolean("economy.enabled", true) && plugin.vault().available();
    }

    public String money(double amount) {
        return plugin.vault().available() ? plugin.vault().format(amount) : dev.privalo.enchants.util.Text.number(amount);
    }

    /** Per-enchantment permission (radiantenchants.enchant.&lt;id&gt;) when limits.require-enchant-permission is on. */
    public boolean allowed(Player player, EnchantDefinition definition) {
        return !config().getBoolean("limits.require-enchant-permission", false)
                || player.hasPermission("radiantenchants.enchant." + definition.id())
                || player.hasPermission("radiantenchants.enchant.*");
    }

    private boolean combine() {
        return config().getBoolean("books.combine-equal-levels", true);
    }

    /** Message key explaining a failed check. */
    public static String reasonKey(ItemEnchants.Result result) {
        return switch (result) {
            case NOT_ENCHANTABLE -> "check-not-enchantable";
            case BLOCKED -> "check-blocked";
            case INCOMPATIBLE -> "check-incompatible";
            case MAX_LEVEL -> "check-max-level";
            case ALREADY_HAS -> "check-already-has";
            case CONFLICT -> "check-conflict";
            case LIMIT -> "check-limit";
            case OK -> "enchant-applied";
        };
    }

    public void reject(Player player, EnchantDefinition definition, ItemEnchants.Check check) {
        List<String> kv = new ArrayList<>(List.of(plugin.items().placeholders(definition, Math.max(1, check.newLevel()))));
        kv.add("conflict");
        kv.add(check.conflict() == null ? "" : check.conflict().name());
        kv.add("limit");
        kv.add(String.valueOf(config().getInt("limits.max-enchants-per-item", 5)));
        plugin.msg().send(player, reasonKey(check.result()), kv.toArray(String[]::new));
        Fx.sound(player, config().getString("sounds.deny", ""));
    }

    // ── costs ──

    /** Checks and takes XP levels and money; creative players pay nothing. False (with message) if they cannot pay. */
    private boolean pay(Player player, int levels, double money) {
        if (player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }
        if (levels > 0 && player.getLevel() < levels) {
            plugin.msg().send(player, "not-enough-levels", "levels", String.valueOf(levels), "have", String.valueOf(player.getLevel()));
            Fx.sound(player, config().getString("sounds.deny", ""));
            return false;
        }
        boolean chargeMoney = money > 0 && economy();
        if (chargeMoney && !plugin.vault().has(player, money)) {
            plugin.msg().send(player, "not-enough-money", "money", money(money));
            Fx.sound(player, config().getString("sounds.deny", ""));
            return false;
        }
        if (chargeMoney && !plugin.vault().withdraw(player, money)) {
            plugin.msg().send(player, "not-enough-money", "money", money(money));
            return false;
        }
        if (levels > 0) {
            player.giveExpLevels(-levels);
        }
        return true;
    }

    // ── enchanting GUI ──

    /** Next level the item can get from the table (current + 1), or 0 when maxed / not applicable. */
    public int nextLevel(ItemStack item, EnchantDefinition definition) {
        int current = plugin.items().level(item, definition.id());
        return current >= definition.maxLevel() ? 0 : current + 1;
    }

    /** Applies the next level of the enchantment to the item in hand, paying the table cost. */
    public boolean purchase(Player player, ItemStack item, EnchantDefinition definition) {
        if (!allowed(player, definition)) {
            plugin.msg().send(player, "no-enchant-permission", plugin.items().placeholders(definition, 1));
            return false;
        }
        int next = Math.max(1, nextLevel(item, definition));
        ItemEnchants.Check check = plugin.items().check(item, definition, next, false);
        if (!check.ok()) {
            reject(player, definition, check);
            return false;
        }
        if (!pay(player, definition.levelCost(check.newLevel()), definition.moneyCost(check.newLevel()))) {
            return false;
        }
        plugin.items().set(item, definition.id(), check.newLevel());
        plugin.data().add(player, PlayerData.Stat.APPLIED, 1);
        plugin.msg().send(player, "enchant-applied", plugin.items().placeholders(definition, check.newLevel()));
        Fx.sound(player, config().getString("sounds.apply", ""));
        return true;
    }

    /** Buys a book of the level (cost of that level) with a random success chance. */
    public boolean buyBook(Player player, EnchantDefinition definition, int level) {
        if (!allowed(player, definition)) {
            plugin.msg().send(player, "no-enchant-permission", plugin.items().placeholders(definition, 1));
            return false;
        }
        int clamped = Math.max(1, Math.min(level, definition.maxLevel()));
        double multiplier = Math.max(0, config().getDouble("books.price-multiplier", 1.0));
        int levels = (int) Math.ceil(definition.levelCost(clamped) * multiplier);
        double money = definition.moneyCost(clamped) * multiplier;
        if (!pay(player, levels, money)) {
            return false;
        }
        int success = plugin.items().randomSuccess();
        give(player, plugin.items().book(definition, clamped, success));
        String[] base = plugin.items().placeholders(definition, clamped);
        String[] kv = java.util.Arrays.copyOf(base, base.length + 2);
        kv[base.length] = "success";
        kv[base.length + 1] = String.valueOf(success);
        plugin.msg().send(player, "book-bought", kv);
        Fx.sound(player, config().getString("sounds.apply", ""));
        return true;
    }

    /** Puts an item in the inventory, dropping what does not fit at the player's feet. */
    public void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        if (!leftover.isEmpty()) {
            for (ItemStack rest : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
            }
            plugin.msg().send(player, "inventory-full-dropped");
        }
    }

    // ── books ──

    /** Applies a book to an item, rolling its success chance. The caller removes the book unless REJECTED. */
    public Outcome applyBook(Player player, ItemStack target, ItemEnchants.BookData book) {
        EnchantDefinition definition = book.definition();
        if (!allowed(player, definition)) {
            plugin.msg().send(player, "no-enchant-permission", plugin.items().placeholders(definition, 1));
            return Outcome.REJECTED;
        }
        ItemEnchants.Check check = plugin.items().check(target, definition, book.level(), combine());
        if (!check.ok()) {
            reject(player, definition, check);
            return Outcome.REJECTED;
        }
        String[] kv = plugin.items().placeholders(definition, check.newLevel());
        if (player.getGameMode() != GameMode.CREATIVE && ThreadLocalRandom.current().nextInt(100) >= book.success()) {
            plugin.data().add(player, PlayerData.Stat.BOOKS_FAILED, 1);
            double breakChance = config().getDouble("books.fail-destroy-item-chance", 0);
            if (breakChance > 0 && ThreadLocalRandom.current().nextDouble(100) < breakChance) {
                target.setAmount(0);
                plugin.msg().send(player, "book-failed-item-lost", kv);
            } else {
                plugin.msg().send(player, "book-failed", kv);
            }
            Fx.sound(player, config().getString("sounds.fail", ""));
            return Outcome.FAILED;
        }
        plugin.items().set(target, definition.id(), check.newLevel());
        plugin.data().add(player, PlayerData.Stat.BOOKS_SUCCESS, 1);
        plugin.data().add(player, PlayerData.Stat.APPLIED, 1);
        plugin.msg().send(player, "book-applied", kv);
        Fx.sound(player, config().getString("sounds.apply", ""));
        return Outcome.APPLIED;
    }

    // ── disenchanting ──

    /** "book", "scroll" or "none" (disenchant.require). */
    public String requirement() {
        String value = config().getString("disenchant.require", "book").trim().toLowerCase(java.util.Locale.ROOT);
        return value.equals("scroll") || value.equals("none") ? value : "book";
    }

    /** Slot of an item that satisfies the requirement, -1 if none (-2 when nothing is required). */
    public int requirementSlot(Player player) {
        String requirement = requirement();
        if (requirement.equals("none") || player.getGameMode() == GameMode.CREATIVE) {
            return -2;
        }
        Material bookMaterial = Material.matchMaterial(config().getString("disenchant.book-material", "BOOK"));
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType().isAir()) {
                continue;
            }
            if (requirement.equals("scroll") ? plugin.items().isScroll(item)
                    : item.getType() == bookMaterial && !plugin.items().isBook(item) && !plugin.items().isScroll(item)) {
                return slot;
            }
        }
        return -1;
    }

    /** Level the extracted book will have (0 = the enchantment is lost). */
    public int extractedLevel(int level) {
        return Math.max(0, level - Math.max(0, config().getInt("disenchant.level-loss", 0)));
    }

    /** XP levels refunded when extracting this level (refund-percent of what applying it cost). */
    public int refund(EnchantDefinition definition, int level) {
        double percent = Math.max(0, Math.min(100, config().getDouble("disenchant.refund-percent", 0)));
        return (int) Math.floor(definition.levelCost(level) * percent / 100.0);
    }

    /** Removes the enchantment from the item and turns it into a book, following config.yml → disenchant. */
    public boolean extract(Player player, ItemStack item, EnchantDefinition definition) {
        int level = plugin.items().level(item, definition.id());
        if (level <= 0) {
            plugin.msg().send(player, "disenchant-missing", plugin.items().placeholders(definition, 1));
            return false;
        }
        int slot = requirementSlot(player);
        if (slot == -1) {
            plugin.msg().send(player, requirement().equals("scroll") ? "disenchant-need-scroll" : "disenchant-need-book");
            Fx.sound(player, config().getString("sounds.deny", ""));
            return false;
        }
        if (!pay(player, config().getInt("disenchant.xp-levels", 0), config().getDouble("disenchant.money", 0))) {
            return false;
        }
        if (slot >= 0) {
            ItemStack used = player.getInventory().getItem(slot);
            if (used != null) {
                used.setAmount(used.getAmount() - 1);
            }
        }
        int out = Math.min(extractedLevel(level), definition.maxLevel());
        String[] kv = plugin.items().placeholders(definition, Math.max(1, Math.min(level, definition.maxLevel())));
        double breakChance = config().getDouble("disenchant.item-break-chance", 0);
        boolean broken = player.getGameMode() != GameMode.CREATIVE && breakChance > 0
                && ThreadLocalRandom.current().nextDouble(100) < breakChance;
        if (broken) {
            item.setAmount(0);
        } else {
            plugin.items().set(item, definition.id(), 0);
        }
        if (out > 0) {
            int success = config().getInt("disenchant.book-success", -1);
            give(player, plugin.items().book(definition, out, success < 0 ? plugin.items().randomSuccess() : success));
            plugin.msg().send(player, "disenchanted", plugin.items().placeholders(definition, out));
        } else {
            plugin.msg().send(player, "disenchant-lost", kv);
        }
        if (broken) {
            plugin.msg().send(player, "disenchant-item-broken", kv);
        }
        int refund = player.getGameMode() == GameMode.CREATIVE ? 0 : refund(definition, level);
        if (refund > 0) {
            player.giveExpLevels(refund);
            plugin.msg().send(player, "disenchant-refund", "levels", String.valueOf(refund));
        }
        plugin.data().add(player, PlayerData.Stat.EXTRACTED, 1);
        Fx.sound(player, config().getString("sounds.disenchant", ""));
        return true;
    }
}
