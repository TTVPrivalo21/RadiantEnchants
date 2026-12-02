package dev.privalo.enchants.gui.menus;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.gui.Menu;
import dev.privalo.enchants.util.Roman;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Admin inspector of the item in hand: every enchantment stored in its PDC (unknown/disabled ids too).
 * Left +1 level, right -1 level, shift+left fires the effect, shift+right removes it.
 */
public final class InspectMenu extends Menu {

    public InspectMenu(RadiantEnchants plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected String title() {
        return items().title("inspect");
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void build() {
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        set(4, HandView.icon(plugin, hand), null);
        Map<String, Integer> raw = plugin.items().raw(hand);
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(raw.entrySet());
        int[] slots = innerSlots(6);
        if (entries.isEmpty()) {
            set(22, items().button("no-enchants"), null);
        }
        for (int i = 0; i < entries.size() && i < slots.length; i++) {
            String id = entries.get(i).getKey();
            int level = entries.get(i).getValue();
            EnchantDefinition definition = plugin.registry().get(id);
            if (definition == null) {
                set(slots[i], items().button("inspect-unknown", "id", id, "level", String.valueOf(level)),
                        click -> remove(id, click));
            } else {
                set(slots[i], icon(definition, level), click -> click(definition, level, click));
            }
        }
        set(48, items().button("back"), click -> new AdminMenu(plugin, viewer).open());
        set(50, items().button("close"), click -> close());
    }

    private ItemStack icon(EnchantDefinition definition, int level) {
        String[] kv = AdminEnchantsMenu.concat(plugin.items().placeholders(definition, Math.max(1, Math.min(level, definition.maxLevel()))),
                "stored", Roman.of(level),
                "cooldown_left", plugin.engine().cooldownText(viewer, definition.id()));
        return items().button("inspect-entry", kv);
    }

    private void click(EnchantDefinition definition, int level, ClickType click) {
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        switch (click) {
            case LEFT -> plugin.items().set(hand, definition.id(), Math.min(definition.maxLevel(), level + 1));
            case RIGHT -> plugin.items().set(hand, definition.id(), level - 1);
            case SHIFT_LEFT -> {
                boolean done = plugin.engine().simulate(viewer, definition, Math.max(1, Math.min(level, definition.maxLevel())));
                plugin.msg().send(viewer, done ? "test-fired" : "test-nothing", plugin.items().placeholders(definition, Math.max(1, level)));
            }
            case SHIFT_RIGHT -> {
                plugin.items().set(hand, definition.id(), 0);
                plugin.msg().send(viewer, "admin-removed", plugin.items().placeholders(definition, Math.max(1, level)));
            }
            default -> {
                return;
            }
        }
        new InspectMenu(plugin, viewer).open();
    }

    /** Unknown ids (removed from enchants.yml) can only be deleted. */
    private void remove(String id, ClickType click) {
        if (click == ClickType.SHIFT_RIGHT) {
            plugin.items().set(viewer.getInventory().getItemInMainHand(), id, 0);
            plugin.msg().send(viewer, "admin-removed", "name", id, "color", "", "level", "");
        }
        new InspectMenu(plugin, viewer).open();
    }
}
