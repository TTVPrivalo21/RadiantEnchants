package dev.privalo.enchants.gui.menus;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.gui.Menu;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Admin panel (radiantenchants.admin): catalog, inspector, test mode, reload, global options and scrolls. */
public final class AdminMenu extends Menu {

    public AdminMenu(RadiantEnchants plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected String title() {
        return items().title("admin");
    }

    @Override
    protected int rows() {
        return 5;
    }

    @Override
    protected void build() {
        set(11, items().button("admin-catalog", "count", String.valueOf(plugin.registry().size())),
                click -> new AdminEnchantsMenu(plugin, viewer, 0).open());
        set(13, items().button("admin-inspect"), click -> new InspectMenu(plugin, viewer).open());
        boolean testing = plugin.engine().testing(viewer);
        set(15, items().button(testing ? "admin-test-on" : "admin-test-off", "state", items().state(testing)), click -> {
            boolean now = plugin.engine().toggleTest(viewer);
            plugin.msg().send(viewer, now ? "test-mode-on" : "test-mode-off");
            new AdminMenu(plugin, viewer).open();
        });
        set(22, items().button("admin-info",
                "version", plugin.getPluginMeta().getVersion(),
                "enchants", String.valueOf(plugin.registry().size()),
                "radiantitems", items().state(plugin.radiantItems().present()),
                "vault", items().state(plugin.vault().available()),
                "papi", items().state(Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null)), null);
        set(29, items().button("admin-reload"), click -> {
            long ms = plugin.reloadAll();
            plugin.msg().send(viewer, "reload-done", "ms", String.valueOf(ms), "count", String.valueOf(plugin.registry().size()));
            new AdminMenu(plugin, viewer).open();
        });
        set(31, items().button("admin-options"), click -> new OptionsMenu(plugin, viewer).open());
        set(33, items().button("admin-scrolls"), click -> {
            plugin.service().give(viewer, plugin.items().scroll(16));
            plugin.msg().send(viewer, "scroll-given", "player", viewer.getName(), "amount", "16");
        });
        set(40, items().button("close"), click -> close());
    }
}
