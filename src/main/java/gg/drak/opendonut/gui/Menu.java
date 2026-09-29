package gg.drak.opendonut.gui;

import gg.drak.opendonut.util.Text;
import host.plas.bou.gui.GuiType;
import host.plas.bou.gui.InventorySheet;
import host.plas.bou.gui.screens.ScreenInstance;
import host.plas.bou.scheduling.TaskManager;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import mc.obliviate.inventory.Icon;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * A chest menu for one player, built on BOU's {@link ScreenInstance}.
 *
 * <p>Subclasses place buttons in {@link #draw()}; it runs before every open and
 * {@link #refresh()}, so a menu always shows current data. The title is kept as an
 * Adventure component because BOU's own title path cuts legacy strings at 32 characters,
 * which would chop most hex-coloured titles.
 *
 * <p>BOU cancels clicks inside the menu and blocks placing items into it.
 */
public abstract class Menu extends ScreenInstance {
    private static final Logger LOG = Logger.getLogger("OpenDonut");

    private Component title;

    protected Menu(Player player, String title, int rows) {
        super(player, new Type(title), InventorySheet.empty(Math.max(1, Math.min(6, rows)) * 9));
        this.title = Text.component(title);
    }

    /** Places this menu's buttons. Runs on the main thread before each open and refresh. */
    protected abstract void draw();

    public int size() {
        return getInventorySheet().getSize();
    }

    public void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    public void set(int slot, ItemStack item, Click click) {
        if (slot < 0 || slot >= size() || item == null) {
            return;
        }
        Icon icon = new Icon(item);
        if (click != null) {
            icon.onClick(event -> {
                try {
                    click.accept(event);
                } catch (Throwable throwable) {
                    LOG.log(Level.SEVERE, "Menu click failed in " + getClass().getSimpleName(), throwable);
                }
            });
        }
        getInventorySheet().setIcon(slot, icon);
    }

    /** Fills every slot that has nothing in it. */
    public void fillEmpty(ItemStack filler) {
        for (int slot = 0; slot < size(); slot++) {
            ItemStack current = getInventorySheet().getSlot(slot) == null ? null
                    : getInventorySheet().getSlot(slot).getIcon() == null ? null
                    : getInventorySheet().getSlot(slot).getIcon().getItem();
            if (current == null || current.getType().isAir()) {
                set(slot, filler.clone());
            }
        }
    }

    /** Fills the outer ring of the menu. */
    public void border(ItemStack filler) {
        int rows = size() / 9;
        for (int slot = 0; slot < size(); slot++) {
            int row = slot / 9;
            int col = slot % 9;
            if (row == 0 || row == rows - 1 || col == 0 || col == 8) {
                set(slot, filler.clone());
            }
        }
    }

    @Override
    public void open() {
        if (!Bukkit.isPrimaryThread()) {
            TaskManager.runTask(getPlayer(), this::open);
            return;
        }
        getInventorySheet().setAllEmpty();
        draw();
        super.open();
    }

    /** Re-runs {@link #draw()} into the already-open inventory. */
    public void refresh() {
        if (!Bukkit.isPrimaryThread()) {
            TaskManager.runTask(getPlayer(), this::refresh);
            return;
        }
        getInventorySheet().setAllEmpty();
        draw();
        getItems().clear();
        build(getInventorySheet());
    }

    /** Changes the title; takes effect the next time the menu is opened. */
    public void title(String title) {
        this.title = Text.component(title);
    }

    @Override
    protected Inventory createInventory(InventoryHolder holder, int size, String ignored) {
        return Bukkit.createInventory(holder, size, title);
    }

    @FunctionalInterface
    public interface Click extends Consumer<InventoryClickEvent> {
        static Click of(Runnable runnable) {
            return event -> runnable.run();
        }

        /** Runs {@code left} for left clicks and {@code right} for right clicks. */
        static Click split(Runnable left, Runnable right) {
            return event -> {
                if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
                    right.run();
                } else {
                    left.run();
                }
            };
        }
    }

    /** BOU identifies screens by type; OpenDonut menus only need the title. */
    private record Type(String title) implements GuiType {
        @Override
        public String name() {
            return "OPENDONUT";
        }

        @Override
        public String getTitle() {
            return "";
        }
    }
}
