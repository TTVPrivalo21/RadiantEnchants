package dev.privalo.enchants.command;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /enchantgive &lt;player&gt; &lt;enchantment&gt; [level] [success%] — also used by /enchants admin give. Works from console. */
public final class EnchantGiveCommand implements TabExecutor {

    private final RadiantEnchants plugin;

    public EnchantGiveCommand(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("radiantenchants.give")) {
            plugin.msg().send(sender, "no-permission");
            return true;
        }
        give(plugin, sender, args, "/" + label);
        return true;
    }

    /** Shared implementation; {@code args} starts at the player name. */
    static void give(RadiantEnchants plugin, CommandSender sender, String[] args, String usage) {
        if (args.length < 2) {
            plugin.msg().send(sender, "usage", "usage", usage + " <jugador> <encantamiento> [nivel] [éxito%]");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(sender, "player-not-found", "player", Text.escape(args[0]));
            return;
        }
        EnchantDefinition definition = plugin.registry().get(args[1]);
        if (definition == null) {
            plugin.msg().send(sender, "unknown-enchant", "id", Text.escape(args[1]));
            return;
        }
        int level = args.length > 2 ? EnchantsCommand.parse(args[2], -1) : 1;
        if (level < 1 || level > definition.maxLevel()) {
            plugin.msg().send(sender, "invalid-level", "max", String.valueOf(definition.maxLevel()));
            return;
        }
        int success = args.length > 3 ? EnchantsCommand.parse(args[3], -1) : 100;
        if (success < 0 || success > 100) {
            plugin.msg().send(sender, "invalid-success");
            return;
        }
        plugin.service().give(target, plugin.items().book(definition, level, success));
        String[] kv = plugin.items().placeholders(definition, level);
        String[] withPlayer = new String[kv.length + 4];
        System.arraycopy(kv, 0, withPlayer, 0, kv.length);
        withPlayer[kv.length] = "player";
        withPlayer[kv.length + 1] = target.getName();
        withPlayer[kv.length + 2] = "success";
        withPlayer[kv.length + 3] = String.valueOf(success);
        plugin.msg().send(sender, "give-done", withPlayer);
        if (!target.equals(sender)) {
            plugin.msg().send(target, "give-received", withPlayer);
        }
    }

    /** Completions for the arguments after the command/subcommand. */
    static List<String> complete(RadiantEnchants plugin, String[] args) {
        return switch (args.length) {
            case 1 -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
            case 2 -> new ArrayList<>(plugin.registry().ids());
            case 3 -> EnchantsCommand.levels(plugin.registry().get(args[1]));
            case 4 -> List.of("25", "50", "75", "100");
            default -> List.of();
        };
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("radiantenchants.give")) {
            return List.of();
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return complete(plugin, args).stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(last)).sorted().toList();
    }
}
