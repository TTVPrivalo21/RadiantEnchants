package dev.privalo.enchants.command;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.gui.menus.DisenchantMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/** /disenchant — opens the disenchanting GUI for the item in hand. */
public final class DisenchantCommand implements TabExecutor {

    private final RadiantEnchants plugin;

    public DisenchantCommand(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "players-only");
            return true;
        }
        if (!player.hasPermission("radiantenchants.disenchant")) {
            plugin.msg().send(player, "no-permission");
            return true;
        }
        if (plugin.disabledWorld(player.getWorld())) {
            plugin.msg().send(player, "disabled-world");
            return true;
        }
        new DisenchantMenu(plugin, player).open();
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
