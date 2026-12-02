package dev.privalo.enchants.gui.menus;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.gui.GuiItems;
import dev.privalo.enchants.gui.Menu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Admin catalog of every loaded enchantment (obtainable or not). Left: max-level book, right: level I book
 * (both 100% success), shift+left: force max level on the item in hand, shift+right: fire the effect now.
 */
public final class AdminEnchantsMenu extends Menu {

    private final int page;

    public AdminEnchantsMenu(RadiantEnchants plugin, Player viewer, int page) {
        super(plugin, viewer);
        this.page = page;
    }

    @Override
    protected String title() {
        int pages = pages(plugin.registry().size());
        return items().title("admin-catalog", "page", String.valueOf(Math.min(page, pages - 1) + 1), "pages", String.valueOf(pages));
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void build() {
        paged(plugin.registry().all(), page, this::icon, definition -> click -> click(definition, click),
                newPage -> new AdminEnchantsMenu(plugin, viewer, newPage).open());
        set(48, items().button("back"), click -> new AdminMenu(plugin, viewer).open());
        set(50, items().button("close"), click -> close());
    }

    private ItemStack icon(EnchantDefinition definition) {
        String material = plugin.menusConfig().getString("items.admin-entry.material", "ENCHANTED_BOOK");
        String[] kv = plugin.items().placeholders(definition, definition.maxLevel());
        ItemStack icon = items().decorate(new ItemStack(GuiItems.material(material, Material.ENCHANTED_BOOK)),
                plugin.menusConfig().getString("items.admin-entry.name", "%color%%name%"), List.of(), kv);
        List<String> triggers = definition.triggers().stream().map(Enum::name).toList();
        return items().append(icon, plugin.items().lore(items().lore("admin-entry"), definition, definition.maxLevel(),
                "triggers", String.join(", ", triggers),
                "effect", definition.effectType().name(),
                "obtainable", items().state(definition.obtainable())));
    }

    private void click(EnchantDefinition definition, ClickType click) {
        switch (click) {
            case LEFT -> give(definition, definition.maxLevel());
            case RIGHT -> give(definition, 1);
            case SHIFT_LEFT -> force(definition);
            case SHIFT_RIGHT -> {
                boolean done = plugin.engine().simulate(viewer, definition, definition.maxLevel());
                plugin.msg().send(viewer, done ? "test-fired" : "test-nothing", plugin.items().placeholders(definition, definition.maxLevel()));
            }
            default -> {
                return;
            }
        }
        new AdminEnchantsMenu(plugin, viewer, page).open();
    }

    private void give(EnchantDefinition definition, int level) {
        plugin.service().give(viewer, plugin.items().book(definition, level, 100));
        plugin.msg().send(viewer, "give-done", concat(plugin.items().placeholders(definition, level), "player", viewer.getName()));
    }

    /** Admin override: ignores conflicts and the per-item limit, but still requires a compatible item. */
    private void force(EnchantDefinition definition) {
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        if (!plugin.items().enchantable(hand) || !plugin.items().accepts(definition, hand)) {
            plugin.msg().send(viewer, "check-incompatible", plugin.items().placeholders(definition, definition.maxLevel()));
            return;
        }
        plugin.items().set(hand, definition.id(), definition.maxLevel());
        plugin.msg().send(viewer, "admin-forced", plugin.items().placeholders(definition, definition.maxLevel()));
    }

    static String[] concat(String[] base, String... extra) {
        String[] out = new String[base.length + extra.length];
        System.arraycopy(base, 0, out, 0, base.length);
        System.arraycopy(extra, 0, out, base.length, extra.length);
        return out;
    }
}
