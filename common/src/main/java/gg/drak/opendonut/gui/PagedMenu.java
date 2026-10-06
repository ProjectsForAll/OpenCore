package gg.drak.opendonut.gui;

import host.plas.bou.gui.GuiLayout;
import java.util.List;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * A menu that lays a list of entries across pages. Subclasses supply the entries, how
 * each renders, and any fixed buttons; previous/next arrows appear only when there is a
 * page to move to.
 */
public abstract class PagedMenu<T> extends Menu {
    @Getter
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

    /** Left of the bottom row's centre, so the arrows never sit on the shell's corners. */
    protected int previousSlot() {
        return GuiLayout.pagePrevSlot(GuiLayout.defaultBackSlot(size()));
    }

    protected int nextSlot() {
        return GuiLayout.pageNextSlot(GuiLayout.defaultBackSlot(size()));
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

}
