package dev.privalo.enchants.gui.menus;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.enchant.ItemEnchants;
import dev.privalo.enchants.enchant.Tier;
import dev.privalo.enchants.gui.GuiItems;
import dev.privalo.enchants.gui.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Enchanting table GUI. Shows every obtainable enchantment (compatible ones first) with its level, chance,
 * requirements and status for the item in hand. Left click applies the next level, right click buys a book.
 */
public final class EnchantMenu extends Menu {

    private final int page;
    private final Tier filter;

    public EnchantMenu(RadiantEnchants plugin, Player viewer, int page, Tier filter) {
        super(plugin, viewer);
        this.page = page;
        this.filter = filter;
    }

    private List<EnchantDefinition> entries(ItemStack hand) {
        List<EnchantDefinition> list = new ArrayList<>();
        for (EnchantDefinition definition : plugin.registry().all()) {
            if (definition.obtainable() && (filter == null || definition.tier() == filter)) {
                list.add(definition);
            }
        }
        boolean enchantable = plugin.items().enchantable(hand);
        list.sort(Comparator.comparing((EnchantDefinition d) -> enchantable && plugin.items().accepts(d, hand) ? 0 : 1));
        return list;
    }

    @Override
    protected String title() {
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        int pages = pages(entries(hand).size());
        return items().title("enchant", "page", String.valueOf(Math.min(page, pages - 1) + 1), "pages", String.valueOf(pages));
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void build() {
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        set(4, HandView.icon(plugin, hand), null);
        paged(entries(hand), page, definition -> icon(definition, hand),
                definition -> click -> click(definition, click),
                newPage -> new EnchantMenu(plugin, viewer, newPage, filter).open());
        String filterName = filter == null ? items().status("filter-all")
                : plugin.items().tierColor(filter) + plugin.items().tierName(filter);
        set(47, items().button("filter", "filter", filterName), click -> new EnchantMenu(plugin, viewer, 0, Tier.cycle(filter)).open());
        set(48, items().button("player-info", "levels", String.valueOf(viewer.getLevel()),
                "money", plugin.service().economy() ? plugin.service().money(plugin.vault().balance(viewer)) : items().status("economy-off")), null);
        set(49, items().button("books-button", "books", String.valueOf(BooksMenu.books(plugin, viewer).size())),
                click -> new BooksMenu(plugin, viewer).open());
        set(50, items().button("close"), click -> close());
        if (viewer.hasPermission("radiantenchants.disenchant")) {
            set(51, items().button("disenchant-button"), click -> new DisenchantMenu(plugin, viewer).open());
        }
    }

    private ItemStack icon(EnchantDefinition definition, ItemStack hand) {
        int current = plugin.items().level(hand, definition.id());
        int next = current >= definition.maxLevel() ? definition.maxLevel() : current + 1;
        boolean enchantable = plugin.items().enchantable(hand);
        boolean compatible = enchantable && plugin.items().accepts(definition, hand);
        GuiItems gui = items();
        String materialName = plugin.menusConfig().getString(compatible ? "items.enchant-entry.material" : "items.enchant-entry.locked-material",
                compatible ? "ENCHANTED_BOOK" : "BOOK");
        String[] base = plugin.items().placeholders(definition, next);
        List<String> kv = new ArrayList<>(List.of(base));
        kv.addAll(List.of("current", current == 0 ? "-" : dev.privalo.enchants.util.Roman.of(current)));
        String[] values = kv.toArray(String[]::new);
        ItemStack icon = new ItemStack(GuiItems.material(materialName, Material.ENCHANTED_BOOK));
        icon = gui.decorate(icon, plugin.menusConfig().getString("items.enchant-entry.name", "%color%%name%"), List.of(), values);
        List<Component> lore = new ArrayList<>(plugin.items().lore(gui.lore("enchant-entry"), definition, next, "current", values[values.length - 1]));
        lore.add(GuiItems.line(costLine(definition, next)));
        for (String status : statusLines(definition, hand, current, enchantable, compatible)) {
            lore.add(GuiItems.line(status, values));
        }
        return gui.append(icon, lore);
    }

    private String costLine(EnchantDefinition definition, int level) {
        double money = definition.moneyCost(level);
        String moneyText = money > 0 && plugin.service().economy()
                ? items().status("cost-money", "money", plugin.service().money(money)) : "";
        return items().status("cost", "levels", String.valueOf(definition.levelCost(level)), "money", moneyText);
    }

    private List<String> statusLines(EnchantDefinition definition, ItemStack hand, int current, boolean enchantable, boolean compatible) {
        List<String> lines = new ArrayList<>();
        lines.add("");
        if (!plugin.service().allowed(viewer, definition)) {
            lines.add(items().status("locked"));
            return lines;
        }
        if (!enchantable) {
            lines.add(items().status("no-item"));
        } else if (!compatible) {
            lines.add(items().status("incompatible"));
        } else {
            ItemEnchants.Check check = plugin.items().check(hand, definition, current + 1, false);
            switch (check.result()) {
                case OK -> lines.add(items().status("apply"));
                case MAX_LEVEL -> lines.add(items().status("maxed"));
                case CONFLICT -> lines.add(items().status("conflict", "conflict", check.conflict().name()));
                case LIMIT -> lines.add(items().status("limit"));
                default -> lines.add(items().status("incompatible"));
            }
        }
        lines.add(items().status("buy-book"));
        return lines;
    }

    private void click(EnchantDefinition definition, ClickType click) {
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        if (click.isRightClick()) {
            int current = plugin.items().level(hand, definition.id());
            int level = current >= definition.maxLevel() ? definition.maxLevel() : Math.max(1, current + 1);
            plugin.service().buyBook(viewer, definition, level);
        } else if (click.isLeftClick()) {
            if (!plugin.items().enchantable(hand)) {
                plugin.msg().send(viewer, "hold-item");
            } else if (plugin.service().purchase(viewer, hand, definition)) {
                viewer.getInventory().setItemInMainHand(hand);
            }
        }
        new EnchantMenu(plugin, viewer, page, filter).open();
    }
}
