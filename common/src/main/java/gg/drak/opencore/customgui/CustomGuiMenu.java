package gg.drak.opencore.customgui;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Players;
import gg.drak.opencore.util.Text;
import host.plas.bou.gui.CornerColor;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/** A {@link CustomGui} open for one player. */
final class CustomGuiMenu extends Menu {
    private final OpenCore plugin = OpenCore.getInstance();
    private final CustomGui gui;

    CustomGuiMenu(Player player, CustomGui gui) {
        super(player, fill(player, gui.title()), gui.rows());
        this.gui = gui;
    }

    @Override
    protected boolean shell() {
        return Layouts.flag(gui.layout(), "border", true);
    }

    @Override
    protected CornerColor cornerColor() {
        return cornerColor(gui.layout(), super.cornerColor());
    }

    @Override
    protected void draw() {
        for (CustomGui.Button button : gui.buttons()) {
            if (!visible(button.item())) {
                continue;
            }
            ItemStack item = item(button.item());
            for (int slot : button.slots()) {
                set(slot, item.clone(), event -> click(button, event.getClick()));
            }
        }
    }

    private boolean visible(ConfigurationSection item) {
        String permission = item.getString("permission", "");
        if (!permission.isBlank() && !PermissionHelper.has(getPlayer(), permission)) {
            return false;
        }
        String condition = item.getString("condition", "");
        return condition.isBlank() || plugin.getAliases().meets(getPlayer(), condition);
    }

    private ItemStack item(ConfigurationSection item) {
        Player player = getPlayer();
        Items items = Items.from(item);
        String head = fill(player, item.getString("head", "")).trim();
        if (!head.isEmpty()) {
            OfflinePlayer owner = head.equalsIgnoreCase(player.getName()) ? player : Players.known(head).orElse(null);
            items = owner == null ? Items.of(Material.PLAYER_HEAD) : Items.head(owner);
            items.amount(Layouts.number(item, "amount", 1));
            if (Layouts.flag(item, "glow", false)) {
                items.glow();
            }
        }
        List<String> lore = new ArrayList<>();
        for (String line : CustomGui.strings(item, "lore")) {
            lore.add(fill(player, line));
        }
        ItemStack built = items.name(fill(player, item.getString("name", " "))).lore(lore).build();
        if (item.isInt("custom-model-data")) {
            Compat.editMeta(built, meta -> meta.setCustomModelData(item.getInt("custom-model-data")));
        }
        return built;
    }

    /**
     * Runs a button. Only plain and shift clicks count: the client sends a double click on top
     * of the two single clicks it is made of, which would run a purchase three times.
     */
    private void click(CustomGui.Button button, ClickType click) {
        if (click == ClickType.DOUBLE_CLICK || !(click.isLeftClick() || click.isRightClick())) {
            return;
        }
        ConfigurationSection item = button.item();
        // What the button requires may have changed since it was drawn.
        if (!visible(item)) {
            refresh();
            return;
        }
        Player player = getPlayer();
        String url = fill(player, item.getString("open-url", ""));
        if (Layouts.flag(item, "close", false) || !url.isBlank()) {
            player.closeInventory();
        }
        List<String> lines = new ArrayList<>(CustomGui.strings(item, "commands"));
        lines.addAll(CustomGui.strings(item, click.isRightClick() ? "right-commands" : "left-commands"));
        if (!lines.isEmpty()) {
            plugin.getAliases().run(player, lines, "gui:" + gui.id() + ":" + button.key());
        }
        if (!url.isBlank()) {
            Text.send(player, Text.component(Lang.text("custom-guis.open-url", "url", url)).clickEvent(ClickEvent.openUrl(url)));
        }
        String next = item.getString("open-gui", "");
        if (!next.isBlank()) {
            plugin.getCustomGuis().open(player, next, false);
        } else if (getInventory() != null && Objects.equals(Compat.topInventory(player), getInventory())) {
            // The commands may have changed a balance or condition the menu shows.
            refresh();
        }
    }

    private static String fill(Player player, String text) {
        return Messages.fill(player, text, "player", player.getName());
    }
}