package gg.drak.opendonut.gui;

import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * A menu that lays a list of entries across pages. Subclasses supply the entries, how
 * each renders, and any fixed buttons; previous/next arrows appear only when there is a
 * page to move to.
 */
public abstract class PagedMenu<T> extends Menu {
    private int page;

    protected PagedMenu(Player player, String title, int rows) {
        super(player, title, rows);
    }

    /** The full list, fetched fresh on every draw. */
    protected abstract List<T> entries();

    /** The slots entries fill, in order. */
    protected abstract int[] contentSlots();

    protected abstract ItemStack render(T entry);

    protected abstract void onClick(T entry, org.bukkit.event.inventory.InventoryClickEvent event);

    /** Fixed buttons and filler, drawn before the entries. */
    protected void drawChrome() {
    }

    protected int previousSlot() {
        return size() - 9;
    }

    protected int nextSlot() {
        return size() - 1;
    }

    public int page() {
        return page;
    }

    @Override
    protected final void draw() {
        drawChrome();
        List<T> all = entries();
        int[] slots = contentSlots();
        int pages = Math.max(1, (all.size() + slots.length - 1) / slots.length);
        page = Math.max(0, Math.min(page, pages - 1));
        int start = page * slots.length;
        for (int i = 0; i < slots.length; i++) {
            int index = start + i;
            if (index >= all.size()) {
                break;
            }
            T entry = all.get(index);
            set(slots[i], render(entry), event -> onClick(entry, event));
        }
        if (page > 0) {
            set(previousSlot(), Items.previousPage(page), Click.of(() -> {
                page--;
                refresh();
            }));
        }
        if (page < pages - 1) {
            set(nextSlot(), Items.nextPage(page + 2), Click.of(() -> {
                page++;
                refresh();
            }));
        }
    }

    /** The inner 7-wide area of a bordered menu, excluding the top and bottom rows. */
    public static int[] innerSlots(int rows) {
        int[] slots = new int[(rows - 2) * 7];
        int i = 0;
        for (int row = 1; row < rows - 1; row++) {
            for (int col = 1; col <= 7; col++) {
                slots[i++] = row * 9 + col;
            }
        }
        return slots;
    }

    /** Every slot except the bottom row. */
    public static int[] allButBottom(int rows) {
        int[] slots = new int[(rows - 1) * 9];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = i;
        }
        return slots;
    }
}
