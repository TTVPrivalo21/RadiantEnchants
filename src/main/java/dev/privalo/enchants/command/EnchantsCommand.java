package dev.privalo.enchants.command;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.enchant.Tier;
import dev.privalo.enchants.gui.menus.AdminMenu;
import dev.privalo.enchants.gui.menus.EnchantMenu;
import dev.privalo.enchants.gui.menus.InspectMenu;
import dev.privalo.enchants.gui.menus.OptionsMenu;
import dev.privalo.enchants.util.Roman;
import dev.privalo.enchants.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * /enchants [list|info|help|admin]. Without arguments opens the enchanting GUI;
 * /enchants admin opens the admin panel and its subcommands mirror the panel's buttons.
 */
public final class EnchantsCommand implements TabExecutor {

    private static final List<String> PLAYER_SUBS = List.of("list", "info", "help");
    private static final List<String> ADMIN_SUBS = List.of("give", "apply", "remove", "inspect", "test", "fire", "reload", "scroll", "options");

    private final RadiantEnchants plugin;

    public EnchantsCommand(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("radiantenchants.use")) {
            plugin.msg().send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            if (sender instanceof Player player) {
                openTable(player);
            } else {
                help(sender);
            }
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> list(sender, args.length > 1 ? Tier.parse(args[1]) : null);
            case "info" -> info(sender, args);
            case "admin" -> admin(sender, label, args);
            default -> help(sender);
        }
        return true;
    }

    private void openTable(Player player) {
        if (!player.hasPermission("radiantenchants.table")) {
            plugin.msg().send(player, "no-permission");
            return;
        }
        if (plugin.disabledWorld(player.getWorld())) {
            plugin.msg().send(player, "disabled-world");
            return;
        }
        new EnchantMenu(plugin, player, 0, null).open();
    }

    private void help(CommandSender sender) {
        plugin.msg().sendPlain(sender, "help");
        if (sender.hasPermission("radiantenchants.admin")) {
            plugin.msg().sendPlain(sender, "help-admin");
        }
    }

    private void list(CommandSender sender, Tier tier) {
        plugin.msg().sendPlain(sender, "list-header", "count", String.valueOf(plugin.registry().size()));
        for (EnchantDefinition definition : plugin.registry().all()) {
            if (tier == null || definition.tier() == tier) {
                plugin.msg().sendPlain(sender, "list-entry", plugin.items().placeholders(definition, definition.maxLevel()));
            }
        }
    }

    private void info(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.msg().send(sender, "usage", "usage", "/enchants info <encantamiento>");
            return;
        }
        EnchantDefinition definition = plugin.registry().get(args[1]);
        if (definition == null) {
            plugin.msg().send(sender, "unknown-enchant", "id", Text.escape(args[1]));
            return;
        }
        String[] kv = plugin.items().placeholders(definition, definition.maxLevel());
        List<String> extra = new ArrayList<>(List.of(kv));
        extra.addAll(List.of(
                "triggers", String.join(", ", definition.triggers().stream().map(Enum::name).toList()),
                "conflicts", definition.conflicts().isEmpty() ? "-" : String.join(", ", definition.conflicts()),
                "cost_levels", String.valueOf(definition.levelCost(1)),
                "chance_min", Text.number(definition.chance(1)),
                "chance_max", Text.number(definition.chance(definition.maxLevel()))));
        plugin.msg().sendPlain(sender, "info", extra.toArray(String[]::new));
        for (String line : plugin.items().description(definition, definition.maxLevel())) {
            plugin.msg().sendTemplatePlain(sender, "  " + line);
        }
    }

    // ── admin ──

    private void admin(CommandSender sender, String label, String[] args) {
        if (!sender.hasPermission("radiantenchants.admin")) {
            plugin.msg().send(sender, "no-permission");
            return;
        }
        if (args.length == 1) {
            if (sender instanceof Player player) {
                new AdminMenu(plugin, player).open();
            } else {
                plugin.msg().sendPlain(sender, "help-admin");
            }
            return;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "give" -> {
                String[] rest = new String[args.length - 2];
                System.arraycopy(args, 2, rest, 0, rest.length);
                EnchantGiveCommand.give(plugin, sender, rest, "/" + label + " admin give");
            }
            case "reload" -> {
                long ms = plugin.reloadAll();
                plugin.msg().send(sender, "reload-done", "ms", String.valueOf(ms), "count", String.valueOf(plugin.registry().size()));
            }
            case "scroll" -> scroll(sender, args);
            default -> {
                if (!(sender instanceof Player player)) {
                    plugin.msg().send(sender, "players-only");
                    return;
                }
                adminPlayer(player, sub, args);
            }
        }
    }

    private void scroll(CommandSender sender, String[] args) {
        Player target = args.length > 2 ? Bukkit.getPlayerExact(args[2]) : (sender instanceof Player player ? player : null);
        if (target == null) {
            plugin.msg().send(sender, "player-not-found", "player", args.length > 2 ? Text.escape(args[2]) : "-");
            return;
        }
        int amount = args.length > 3 ? parse(args[3], 1) : 1;
        plugin.service().give(target, plugin.items().scroll(amount));
        plugin.msg().send(sender, "scroll-given", "player", target.getName(), "amount", String.valueOf(Math.max(1, Math.min(64, amount))));
    }

    private void adminPlayer(Player player, String sub, String[] args) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        switch (sub) {
            case "inspect" -> inspect(player, hand);
            case "options" -> new OptionsMenu(plugin, player).open();
            case "test" -> plugin.msg().send(player, plugin.engine().toggleTest(player) ? "test-mode-on" : "test-mode-off");
            case "apply", "remove", "fire" -> {
                if (args.length < 3) {
                    plugin.msg().send(player, "usage", "usage", "/enchants admin " + sub + " <encantamiento>" + (sub.equals("remove") ? "" : " [nivel]"));
                    return;
                }
                EnchantDefinition definition = plugin.registry().get(args[2]);
                if (definition == null) {
                    if (sub.equals("remove") && plugin.items().raw(hand).containsKey(args[2].toLowerCase(Locale.ROOT))) {
                        plugin.items().set(hand, args[2].toLowerCase(Locale.ROOT), 0);
                        plugin.msg().send(player, "admin-removed", "name", Text.escape(args[2]), "color", "", "level", "");
                        return;
                    }
                    plugin.msg().send(player, "unknown-enchant", "id", Text.escape(args[2]));
                    return;
                }
                int level = Math.max(1, Math.min(definition.maxLevel(), args.length > 3 ? parse(args[3], definition.maxLevel()) : definition.maxLevel()));
                if (sub.equals("fire")) {
                    boolean done = plugin.engine().simulate(player, definition, level);
                    plugin.msg().send(player, done ? "test-fired" : "test-nothing", plugin.items().placeholders(definition, level));
                } else if (sub.equals("remove")) {
                    plugin.items().set(hand, definition.id(), 0);
                    plugin.msg().send(player, "admin-removed", plugin.items().placeholders(definition, level));
                } else if (!plugin.items().enchantable(hand) || !plugin.items().accepts(definition, hand)) {
                    plugin.msg().send(player, "check-incompatible", plugin.items().placeholders(definition, level));
                } else {
                    plugin.items().set(hand, definition.id(), level);
                    plugin.msg().send(player, "admin-forced", plugin.items().placeholders(definition, level));
                }
            }
            default -> plugin.msg().sendPlain(player, "help-admin");
        }
    }

    private void inspect(Player player, ItemStack hand) {
        if (hand.getType().isAir()) {
            plugin.msg().send(player, "hold-item");
            return;
        }
        String riId = plugin.radiantItems().id(hand);
        plugin.msg().sendPlain(player, "inspect-header",
                "item", hand.getType().name(),
                "categories", plugin.items().categories(hand).isEmpty() ? "-" : plugin.items().categoriesText(plugin.items().categories(hand)),
                "radiantitems", riId == null ? "-" : Text.escape(riId));
        Map<String, Integer> raw = plugin.items().raw(hand);
        if (raw.isEmpty()) {
            plugin.msg().sendPlain(player, "inspect-empty");
        }
        for (Map.Entry<String, Integer> entry : raw.entrySet()) {
            EnchantDefinition definition = plugin.registry().get(entry.getKey());
            if (definition == null) {
                plugin.msg().sendPlain(player, "inspect-unknown", "id", entry.getKey(), "level", Roman.of(entry.getValue()));
            } else {
                String[] kv = plugin.items().placeholders(definition, Math.min(entry.getValue(), definition.maxLevel()));
                List<String> all = new ArrayList<>(List.of(kv));
                all.addAll(List.of("cooldown_left", plugin.engine().cooldownText(player, definition.id())));
                plugin.msg().sendPlain(player, "inspect-entry", all.toArray(String[]::new));
            }
        }
        new InspectMenu(plugin, player).open();
    }

    static int parse(String text, int fallback) {
        if (text == null || !text.matches("\\d{1,4}")) {
            return fallback;
        }
        return Integer.parseInt(text);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        boolean admin = sender.hasPermission("radiantenchants.admin");
        if (args.length == 1) {
            options.addAll(PLAYER_SUBS);
            if (admin) {
                options.add("admin");
            }
        } else if (args[0].equalsIgnoreCase("list") && args.length == 2) {
            for (Tier tier : Tier.values()) {
                options.add(tier.name().toLowerCase(Locale.ROOT));
            }
        } else if (args[0].equalsIgnoreCase("info") && args.length == 2) {
            options.addAll(plugin.registry().ids());
        } else if (args[0].equalsIgnoreCase("admin") && admin) {
            options.addAll(adminTab(sender, args));
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(last)).sorted().toList();
    }

    private List<String> adminTab(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return ADMIN_SUBS;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        if (sub.equals("give")) {
            String[] rest = new String[args.length - 2];
            System.arraycopy(args, 2, rest, 0, rest.length);
            return EnchantGiveCommand.complete(plugin, rest);
        }
        if (sub.equals("scroll")) {
            if (args.length == 3) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
            }
            return args.length == 4 ? List.of("1", "8", "16", "64") : List.of();
        }
        if (sub.equals("apply") || sub.equals("fire") || sub.equals("remove")) {
            if (args.length == 3) {
                if (sub.equals("remove") && sender instanceof Player player) {
                    return new ArrayList<>(plugin.items().raw(player.getInventory().getItemInMainHand()).keySet());
                }
                return new ArrayList<>(plugin.registry().ids());
            }
            if (args.length == 4 && !sub.equals("remove")) {
                return levels(plugin.registry().get(args[2]));
            }
        }
        return List.of();
    }

    static List<String> levels(EnchantDefinition definition) {
        List<String> out = new ArrayList<>();
        int max = definition == null ? 5 : definition.maxLevel();
        for (int level = 1; level <= max; level++) {
            out.add(String.valueOf(level));
        }
        return out;
    }
}
