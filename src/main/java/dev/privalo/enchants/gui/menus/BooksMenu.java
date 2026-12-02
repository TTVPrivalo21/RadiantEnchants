package dev.privalo.enchants.gui.menus;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.enchant.EnchantService;
import dev.privalo.enchants.enchant.ItemEnchants;
import dev.privalo.enchants.gui.GuiItems;
import dev.privalo.enchants.gui.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Custom books in the player's inventory; clicking one applies it to the item in hand (rolling its success chance). */
public final class BooksMenu extends Menu {

    /** A book found in an inventory slot. */
    record BookSlot(int slot, ItemStack item, ItemEnchants.BookData data) {
    }

    public BooksMenu(RadiantEnchants plugin, Player viewer) {
        super(plugin, viewer);
    }

    static List<BookSlot> books(RadiantEnchants plugin, Player player) {
        List<BookSlot> out = new ArrayList<>();
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemEnchants.BookData data = plugin.items().bookData(contents[slot]);
            if (data != null) {
                out.add(new BookSlot(slot, contents[slot], data));
            }
        }
        return out;
    }

    @Override
    protected String title() {
        return items().title("books");
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void build() {
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        set(4, HandView.icon(plugin, hand), null);
        List<BookSlot> books = books(plugin, viewer);
        int[] slots = innerSlots(6);
        if (books.isEmpty()) {
            set(22, items().button("no-books"), null);
        }
        for (int i = 0; i < books.size() && i < slots.length; i++) {
            BookSlot book = books.get(i);
            set(slots[i], icon(book, hand), click -> apply(book));
        }
        set(48, items().button("back"), click -> new EnchantMenu(plugin, viewer, 0, null).open());
        set(50, items().button("close"), click -> close());
    }

    private ItemStack icon(BookSlot book, ItemStack hand) {
        ItemEnchants.Check check = plugin.items().check(hand, book.data().definition(), book.data().level(),
                plugin.getConfig().getBoolean("books.combine-equal-levels", true));
        String status = check.ok()
                ? items().status("book-apply", "success", String.valueOf(book.data().success()))
                : items().status("book-cannot");
        List<Component> extra = new ArrayList<>();
        extra.add(Component.empty());
        extra.add(GuiItems.line(status, plugin.items().placeholders(book.data().definition(), Math.max(1, check.newLevel()))));
        return items().append(book.item(), extra);
    }

    private void apply(BookSlot book) {
        ItemStack current = viewer.getInventory().getItem(book.slot());
        if (current == null || !current.isSimilar(book.item())) {
            new BooksMenu(plugin, viewer).open();
            return;
        }
        ItemStack hand = viewer.getInventory().getItemInMainHand();
        if (!plugin.items().enchantable(hand)) {
            plugin.msg().send(viewer, "hold-item");
        } else if (plugin.service().applyBook(viewer, hand, book.data()) != EnchantService.Outcome.REJECTED) {
            viewer.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);
            current.setAmount(current.getAmount() - 1);
            viewer.getInventory().setItem(book.slot(), current.getAmount() <= 0 ? null : current);
        }
        new BooksMenu(plugin, viewer).open();
    }
}
