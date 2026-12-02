package dev.privalo.enchants.hook;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.data.PlayerData;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.util.Roman;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * PlaceholderAPI expansion (only loaded when PlaceholderAPI is installed):
 * %radiantenchants_applied|extracted|procs|books_success|books_failed%,
 * %radiantenchants_total%, %radiantenchants_test_mode%,
 * %radiantenchants_hand_count%, %radiantenchants_hand_list%,
 * %radiantenchants_level_&lt;id&gt;%, %radiantenchants_level_roman_&lt;id&gt;%, %radiantenchants_has_&lt;id&gt;%,
 * %radiantenchants_cooldown_&lt;id&gt;%.
 */
public final class EnchantsExpansion extends PlaceholderExpansion {

    private final RadiantEnchants plugin;

    public EnchantsExpansion(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "radiantenchants";
    }

    @Override
    public String getAuthor() {
        return "Privalo21";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offline, String params) {
        String key = params.toLowerCase(Locale.ROOT);
        if (key.equals("total")) {
            return String.valueOf(plugin.registry().size());
        }
        if (offline == null) {
            return "";
        }
        for (PlayerData.Stat stat : PlayerData.Stat.values()) {
            if (key.equals(stat.key())) {
                return String.valueOf(plugin.data().get(offline.getUniqueId()).get(stat));
            }
        }
        Player player = offline.getPlayer();
        if (player == null) {
            return "";
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (key.equals("test_mode")) {
            return String.valueOf(plugin.engine().testing(player));
        }
        if (key.equals("hand_count")) {
            return String.valueOf(plugin.items().active(hand).size());
        }
        if (key.equals("hand_list")) {
            List<String> names = new ArrayList<>();
            for (Map.Entry<EnchantDefinition, Integer> entry : plugin.items().active(hand).entrySet()) {
                names.add(PlainTextComponentSerializer.plainText().serialize(
                        dev.privalo.enchants.util.Text.parse(entry.getKey().name())) + " " + Roman.of(entry.getValue()));
            }
            return String.join(", ", names);
        }
        if (key.startsWith("level_roman_")) {
            int level = plugin.items().level(hand, key.substring("level_roman_".length()));
            return level == 0 ? "" : Roman.of(level);
        }
        if (key.startsWith("level_")) {
            return String.valueOf(plugin.items().level(hand, key.substring("level_".length())));
        }
        if (key.startsWith("has_")) {
            return String.valueOf(plugin.items().level(hand, key.substring("has_".length())) > 0);
        }
        if (key.startsWith("cooldown_")) {
            return String.valueOf((plugin.engine().cooldownLeft(player, key.substring("cooldown_".length())) + 999) / 1000);
        }
        return null;
    }
}
