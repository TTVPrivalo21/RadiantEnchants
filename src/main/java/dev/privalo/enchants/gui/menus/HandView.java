package dev.privalo.enchants.gui.menus;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.gui.GuiItems;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** The "item in hand" preview shown at the top of the player GUIs. */
final class HandView {

    private HandView() {
        throw new AssertionError("Clase de utilidades: no se instancia");
    }

    static ItemStack icon(RadiantEnchants plugin, ItemStack hand) {
        GuiItems items = plugin.menus().items();
        if (hand == null || hand.getType().isAir()) {
            return items.button("hand-empty");
        }
        if (!plugin.items().enchantable(hand)) {
            return items.append(hand, lines(items, "hand-invalid", plugin, hand));
        }
        return items.append(hand, lines(items, "hand-item", plugin, hand));
    }

    private static List<Component> lines(GuiItems items, String key, RadiantEnchants plugin, ItemStack hand) {
        int limit = plugin.getConfig().getInt("limits.max-enchants-per-item", 5);
        String riId = plugin.radiantItems().id(hand);
        String[] kv = {
                "count", String.valueOf(plugin.items().active(hand).size()),
                "limit", limit <= 0 ? "∞" : String.valueOf(limit),
                "categories", plugin.items().categories(hand).isEmpty() ? "-" : plugin.items().categoriesText(plugin.items().categories(hand)),
                "radiantitems", riId == null ? items.status("vanilla-item") : items.status("radiantitems-item", "id", riId)
        };
        List<Component> out = new ArrayList<>();
        for (String line : items.lore(key)) {
            out.add(GuiItems.line(line, kv));
        }
        return out;
    }
}
