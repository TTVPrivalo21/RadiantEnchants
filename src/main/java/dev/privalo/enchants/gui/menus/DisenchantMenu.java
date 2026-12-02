package dev.privalo.enchants.gui.menus;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.gui.GuiItems;
import dev.privalo.enchants.gui.Menu;
import dev.privalo.enchants.util.Roman;
import dev.privalo.enchants.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Disenchanting GUI: lists the custom enchantments of the item in hand; clicking one extracts it into a book,
 * consuming a vanilla book or a scroll (disenchant.require) with the level loss, refund and break chance of config.yml.
 */
public final class DisenchantMenu extends Menu {

    public DisenchantMenu(RadiantEnchants plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected String title() {
        return items().title("disenchant");
    }

    @Override
    protected int rows() {
        return 5;
    }

    @Override
    protected void build() {
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        set(4, HandView.icon(plugin, hand), null);
        Map<EnchantDefinition, Integer> enchants = plugin.items().active(hand);
        int[] slots = innerSlots(5);
        if (enchants.isEmpty()) {
            set(22, items().button("no-enchants"), null);
        }
        int index = 0;
        for (Map.Entry<EnchantDefinition, Integer> entry : enchants.entrySet()) {
            if (index >= slots.length) {
                break;
            }
            EnchantDefinition definition = entry.getKey();
            set(slots[index++], icon(definition, entry.getValue()), click -> extract(definition));
        }
        set(38, requirementIcon(), null);
        set(40, items().button("close"), click -> close());
        if (viewer.hasPermission("radiantenchants.table")) {
            set(42, items().button("table-button"), click -> new EnchantMenu(plugin, viewer, 0, null).open());
        }
    }

    private ItemStack icon(EnchantDefinition definition, int level) {
        int out = Math.min(plugin.service().extractedLevel(level), definition.maxLevel());
        String[] base = plugin.items().placeholders(definition, level);
        List<String> kv = new ArrayList<>(List.of(base));
        kv.addAll(List.of(
                "result", out <= 0 ? items().status("result-lost") : definition.name() + " " + Roman.of(out),
                "refund", String.valueOf(plugin.service().refund(definition, level)),
                "break", Text.number(plugin.getConfig().getDouble("disenchant.item-break-chance", 0)),
                "cost", String.valueOf(plugin.getConfig().getInt("disenchant.xp-levels", 0))));
        String[] values = kv.toArray(String[]::new);
        String material = plugin.menusConfig().getString("items.disenchant-entry.material", "ENCHANTED_BOOK");
        ItemStack icon = items().decorate(new ItemStack(GuiItems.material(material, Material.ENCHANTED_BOOK)),
                plugin.menusConfig().getString("items.disenchant-entry.name", "%color%%name% %level%"), List.of(), values);
        List<Component> lore = new ArrayList<>(plugin.items().lore(items().lore("disenchant-entry"), definition, level, values));
        return items().append(icon, lore);
    }

    private ItemStack requirementIcon() {
        String requirement = plugin.service().requirement();
        int slot = plugin.service().requirementSlot(viewer);
        String what = switch (requirement) {
            case "scroll" -> items().status("requirement-scroll");
            case "none" -> items().status("requirement-none");
            default -> items().status("requirement-book");
        };
        String state = slot == -1 ? items().status("requirement-missing") : items().status("requirement-ok");
        return items().button("requirement", "requirement", what, "state", state,
                "cost", String.valueOf(plugin.getConfig().getInt("disenchant.xp-levels", 0)),
                "loss", String.valueOf(plugin.getConfig().getInt("disenchant.level-loss", 0)));
    }

    private void extract(EnchantDefinition definition) {
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        if (plugin.service().extract(viewer, hand, definition)) {
            viewer.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);
        }
        new DisenchantMenu(plugin, viewer).open();
    }
}
