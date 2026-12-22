package gg.drak.opencore.gui;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.util.Skins;
import gg.drak.opencore.util.Text;
import host.plas.bou.gui.CornerColor;
import host.plas.bou.gui.GuiLayout;
import host.plas.bou.gui.GuiType;
import host.plas.bou.gui.InventorySheet;
import host.plas.bou.gui.screens.ScreenInstance;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import mc.obliviate.inventory.Icon;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;

/**
 * A chest menu for one player, built on BOU's {@link ScreenInstance}.
 *
 * <p>Subclasses place buttons in {@link #draw()}; it runs before every open and
 * {@link #refresh()}, so a menu always shows current data. Before each draw the menu gets
 * BOU's shell ({@link GuiLayout#createShell}): a black border with {@link #cornerColor()}
 * corners and an empty interior, which {@code draw()} then fills in. The inventory is created
 * here rather than through BOU's title path, which cuts titles at 32 characters and would
 * chop most hex-coloured ones.
 *
 * <p>BOU cancels clicks inside the menu and blocks placing items into it.
 */
public abstract class Menu extends ScreenInstance {
    private String title;
    private String rawTitle;
    /** Skin lookups started by heads placed in the current draw. */
    private final List<CompletableFuture<?>> skinLookups = new ArrayList<>();

    protected Menu(Player player, String title, int rows) {
        super(player, new Type(title), InventorySheet.empty(Math.max(1, Math.min(6, rows)) * 9));
        this.title = Text.legacy(title);
        this.rawTitle = title;
    }

    /** The shell's corner colour: by default the closest pane colour to the title's first colour. */
    protected CornerColor cornerColor() {
        return CornerColor.fromDisplayText(rawTitle);
    }

    /** The {@code corner-color} set in a menu layout, or {@code fallback} when it is not a pane colour. */
    protected static CornerColor cornerColor(ConfigurationSection layout, CornerColor fallback) {
        try {
            return CornerColor.valueOf(Layouts.text(layout, "corner-color", fallback.name()).trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return fallback;
        }
    }

    /**
     * Whether the menu gets the BOU shell. Views whose slots stand for real inventory
     * positions turn it off, since a border would hide items.
     */
    protected boolean shell() {
        return true;
    }

    private void drawShell() {
        if (!shell()) {
            return;
        }
        ItemStack[] shell = GuiLayout.createShell(size(), cornerColor());
        for (int slot = 0; slot < shell.length; slot++) {
            if (shell[slot] != null) {
                ItemStack pane = shell[slot];
                Compat.editMeta(pane, Compat::hideTooltip);
                set(slot, pane);
            }
        }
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
        trackSkin(item);
        Icon icon = new Icon(item);
        if (click != null) {
            icon.onClick(event -> {
                try {
                    click.accept(event);
                } catch (Throwable throwable) {
                    OpenCore.getInstance().logSevere("Menu click failed in " + getClass().getSimpleName(), throwable);
                }
            });
        }
        getInventorySheet().setIcon(slot, icon);
    }

    /** Whether {@code slot} is on the outer ring (top or bottom row, first or last column) of a {@code size}-slot chest. */
    public static boolean isOuter(int slot, int size) {
        int rows = size / 9;
        int row = slot / 9;
        int column = slot % 9;
        return row == 0 || row == rows - 1 || column == 0 || column == 8;
    }

    /** Fills every empty slot on the outer ring; filler never goes inside a menu, where empty slots stay air. */
    public void fillEmpty(ItemStack filler) {
        for (int slot = 0; slot < size(); slot++) {
            if (!isOuter(slot, size())) {
                continue;
            }
            ItemStack current = getInventorySheet().getSlot(slot) == null ? null
                    : getInventorySheet().getSlot(slot).getIcon() == null ? null
                    : getInventorySheet().getSlot(slot).getIcon().getItem();
            if (current == null || current.getType().isAir()) {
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
        drawShell();
        draw();
        super.open();
        redrawWhenSkinsArrive();
    }

    /** Re-runs {@link #draw()} into the already-open inventory. */
    public void refresh() {
        if (!Bukkit.isPrimaryThread()) {
            TaskManager.runTask(getPlayer(), this::refresh);
            return;
        }
        getInventorySheet().setAllEmpty();
        drawShell();
        draw();
        getItems().clear();
        build(getInventorySheet());
        redrawWhenSkinsArrive();
    }

    /** Starts a skin lookup for a head drawn without textures. */
    private void trackSkin(ItemStack item) {
        if (item.getType() != Material.PLAYER_HEAD || !(item.getItemMeta() instanceof SkullMeta meta)) {
            return;
        }
        PlayerProfile profile = meta.getOwnerProfile();
        if (profile == null || profile.getUniqueId() == null
                || (Skins.skin(profile) != null && !Skins.placeholder(profile))
                || !Skins.wouldLookUp(profile.getUniqueId(), profile.getName())) {
            return;
        }
        skinLookups.add(Skins.lookup(profile.getUniqueId(), profile.getName()));
    }

    /**
     * Redraws once this draw's skin lookups finish, if any found textures and the viewer
     * still has this menu open. The redraw finds them cached, so it starts no new lookups.
     */
    private void redrawWhenSkinsArrive() {
        if (skinLookups.isEmpty()) {
            return;
        }
        CompletableFuture<?>[] lookups = skinLookups.toArray(CompletableFuture[]::new);
        skinLookups.clear();
        CompletableFuture.allOf(lookups).thenRun(() -> {
            boolean found = false;
            for (CompletableFuture<?> lookup : lookups) {
                found |= lookup.getNow(null) != null;
            }
            if (found) {
                TaskManager.runTask(getPlayer(), () -> {
                    if (getPlayer().isOnline() && getInventory() != null
                            && Objects.equals(Compat.topInventory(getPlayer()), getInventory())) {
                        refresh();
                    }
                });
            }
        });
    }

    /** Changes the title; takes effect the next time the menu is opened. */
    public void title(String title) {
        this.title = Text.legacy(title);
        this.rawTitle = title;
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

    /** BOU identifies screens by type; OpenCore menus only need the title. */
    private record Type(String title) implements GuiType {
        @Override
        public String name() {
            return "OPENCORE";
        }

        @Override
        public String getTitle() {
            return "";
        }
    }
}
