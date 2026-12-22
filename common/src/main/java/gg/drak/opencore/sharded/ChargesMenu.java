package gg.drak.opencore.sharded;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.Numbers;
import host.plas.bou.gui.CornerColor;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /charges}: every bore and woodchopper tool in the player's inventory, each clickable
 * to recharge to full for {@link LimitedTools#rechargeCost} shards, and a button that
 * recharges all of them at once. Laid out by {@code guis/chargesgui.yml}.
 */
final class ChargesMenu extends PagedMenu<ChargesMenu.Entry> {
    private static final String FILE = "guis/chargesgui.yml";
    private static final int ROWS = 5;

    /** A tool as drawn, and the inventory slot it was in. */
    record Entry(int slot, ItemStack tool) {
    }

    private final OpenCore plugin = OpenCore.getInstance();
    private final YamlConfiguration layout;

    ChargesMenu(Player player) {
        super(player, Layouts.text(OpenCore.getInstance().getFiles().get(FILE), "title", "ᴄʜᴀʀɢᴇѕ"), ROWS);
        this.layout = plugin.getFiles().get(FILE);
    }

    @Override
    protected CornerColor cornerColor() {
        return cornerColor(layout, CornerColor.CYAN);
    }

    @Override
    protected List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        ItemStack[] contents = getPlayer().getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (LimitedTools.isLimited(contents[slot])) {
                entries.add(new Entry(slot, contents[slot].clone()));
            }
        }
        return entries;
    }

    @Override
    protected int[] contentSlots() {
        return innerSlots(ROWS);
    }

    @Override
    protected void drawChrome() {
        set(Layouts.number(layout, "info.slot", 4), Recharging.infoIcon(layout, getPlayer()));
        List<Entry> all = entries();
        if (all.isEmpty()) {
            set(Layouts.number(layout, "empty.slot", 22), Recharging.icon(layout, "empty", Material.GRAY_DYE));
        }
        List<Entry> needing = needingCharge(all);
        set(Layouts.number(layout, "recharge-all.slot", 42), Recharging.icon(layout, "recharge-all", Material.NETHER_STAR,
                        "tools", needing.size(), "cost", Numbers.compact(totalCost(needing))),
                event -> {
                    if (event.getClick() != ClickType.DOUBLE_CLICK) {
                        rechargeAll();
                    }
                });
        set(Layouts.number(layout, "close.slot", 40), Items.close(), Click.of(() -> getPlayer().closeInventory()));
    }

    @Override
    protected ItemStack render(Entry entry) {
        ItemStack tool = entry.tool();
        return Recharging.chargeIcon(layout, "tool", tool, LimitedTools.uses(tool),
                LimitedTools.maxUses(ShardedItem.of(tool)), LimitedTools.rechargeCost(tool));
    }

    @Override
    protected void onClick(Entry entry, InventoryClickEvent event) {
        if (event.getClick() == ClickType.DOUBLE_CLICK) {
            return;
        }
        Player player = getPlayer();
        ItemStack tool = player.getInventory().getItem(entry.slot());
        // The player can rearrange their inventory while the menu is open; only the tool that
        // was drawn may be charged for.
        if (!entry.tool().equals(tool)) {
            refresh();
            return;
        }
        if (LimitedTools.isFull(tool)) {
            plugin.getMessages().send(player, "charges.already-full", "item", Recharging.label(tool));
            return;
        }
        long cost = LimitedTools.rechargeCost(tool);
        if (!Recharging.pay(player, cost)) {
            return;
        }
        recharge(player, entry.slot(), tool);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1F, 1.4F);
        plugin.getMessages().send(player, "charges.recharged", "item", Recharging.label(tool), "cost", Numbers.compact(cost));
        refresh();
    }

    /** Recharges every tool that is not full, only if the player can pay for all of them. */
    private void rechargeAll() {
        Player player = getPlayer();
        List<Entry> needing = needingCharge(entries());
        if (needing.isEmpty()) {
            plugin.getMessages().send(player, "charges.nothing-to-charge");
            return;
        }
        long cost = totalCost(needing);
        if (!Recharging.pay(player, cost)) {
            return;
        }
        for (Entry entry : needing) {
            recharge(player, entry.slot(), entry.tool());
        }
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1F, 1.4F);
        plugin.getMessages().send(player, "charges.recharged-all", "tools", needing.size(), "cost", Numbers.compact(cost));
        refresh();
    }

    private static void recharge(Player player, int slot, ItemStack tool) {
        LimitedTools.setUses(tool, LimitedTools.maxUses(ShardedItem.of(tool)));
        player.getInventory().setItem(slot, tool);
    }

    private static List<Entry> needingCharge(List<Entry> entries) {
        return entries.stream().filter(entry -> !LimitedTools.isFull(entry.tool())).toList();
    }

    private static long totalCost(List<Entry> entries) {
        return entries.stream().mapToLong(entry -> LimitedTools.rechargeCost(entry.tool())).sum();
    }
}
