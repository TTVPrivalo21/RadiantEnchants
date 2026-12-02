package dev.privalo.enchants.gui.menus;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.gui.Menu;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Global options editable in-game. Every change is written to config.yml (comments kept) and applied with a
 * reload. Toggles switch on any click; numbers go up with left click and down with right click.
 */
public final class OptionsMenu extends Menu {

    private enum Kind { TOGGLE, NUMBER, CYCLE }

    /** One editable option: the menus.yml item key, its config.yml path and its limits. */
    private record Option(String key, String path, Kind kind, int min, int max, int step, List<String> values) {
        static Option toggle(String key, String path) {
            return new Option(key, path, Kind.TOGGLE, 0, 0, 0, List.of());
        }

        static Option number(String key, String path, int min, int max, int step) {
            return new Option(key, path, Kind.NUMBER, min, max, step, List.of());
        }

        static Option cycle(String key, String path, String... values) {
            return new Option(key, path, Kind.CYCLE, 0, 0, 0, List.of(values));
        }
    }

    private static final List<Option> OPTIONS = List.of(
            Option.toggle("opt-effects", "effects.enabled"),
            Option.toggle("opt-actionbar", "effects.proc-actionbar"),
            Option.toggle("opt-particles", "effects.particles"),
            Option.toggle("opt-economy", "economy.enabled"),
            Option.toggle("opt-drag-drop", "books.drag-and-drop"),
            Option.toggle("opt-combine", "books.combine-equal-levels"),
            Option.toggle("opt-permission", "limits.require-enchant-permission"),
            Option.toggle("opt-radiantitems", "radiantitems.enabled"),
            Option.toggle("opt-glint", "lore.glint"),
            Option.toggle("opt-table-sneak", "table.require-sneak"),
            Option.cycle("opt-require", "disenchant.require", "book", "scroll", "none"),
            Option.number("opt-max-enchants", "limits.max-enchants-per-item", 0, 30, 1),
            Option.number("opt-level-loss", "disenchant.level-loss", 0, 10, 1),
            Option.number("opt-refund", "disenchant.refund-percent", 0, 100, 10),
            Option.number("opt-break", "disenchant.item-break-chance", 0, 100, 5),
            Option.number("opt-book-break", "books.fail-destroy-item-chance", 0, 100, 5));

    public OptionsMenu(RadiantEnchants plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected String title() {
        return items().title("options");
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void build() {
        int[] slots = innerSlots(6);
        for (int i = 0; i < OPTIONS.size() && i < slots.length; i++) {
            Option option = OPTIONS.get(i);
            set(slots[i], icon(option), click -> change(option, click));
        }
        set(48, items().button("back"), click -> new AdminMenu(plugin, viewer).open());
        set(50, items().button("close"), click -> close());
    }

    private ItemStack icon(Option option) {
        FileConfiguration config = plugin.getConfig();
        String value = switch (option.kind()) {
            case TOGGLE -> items().state(config.getBoolean(option.path()));
            case NUMBER -> String.valueOf(config.getInt(option.path()));
            case CYCLE -> config.getString(option.path(), option.values().get(0));
        };
        return items().button(option.key(), "value", value, "path", option.path());
    }

    private void change(Option option, ClickType click) {
        FileConfiguration config = plugin.getConfig();
        switch (option.kind()) {
            case TOGGLE -> config.set(option.path(), !config.getBoolean(option.path()));
            case NUMBER -> {
                int delta = click.isRightClick() ? -option.step() : option.step();
                config.set(option.path(), Math.max(option.min(), Math.min(option.max(), config.getInt(option.path()) + delta)));
            }
            case CYCLE -> {
                List<String> values = option.values();
                int index = values.indexOf(config.getString(option.path(), values.get(0)).toLowerCase(java.util.Locale.ROOT));
                int next = Math.floorMod(index + (click.isRightClick() ? -1 : 1), values.size());
                config.set(option.path(), values.get(next));
            }
        }
        String value = String.valueOf(config.get(option.path()));
        plugin.saveConfig();
        plugin.reloadAll();
        plugin.msg().send(viewer, "option-changed", "path", option.path(), "value", value);
        new OptionsMenu(plugin, viewer).open();
    }
}
