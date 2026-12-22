package gg.drak.opencore.sharded;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.util.Numbers;
import host.plas.bou.gui.CornerColor;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /healplate}: the healplate pieces the player is wearing, each clickable to recharge
 * to full for {@link Healplates#rechargeCost} shards, and a button that recharges every
 * worn piece that is not full at once. Laid out by {@code guis/healplategui.yml}.
 *
 * <p>Clicks act on the armor the player is wearing at that moment, not on the drawn copies,
 * so swapping armor while the menu is open cannot recharge the wrong piece.
 */
final class HealplateMenu extends Menu {
    private static final String FILE = "guis/healplategui.yml";
    private static final List<EquipmentSlot> PIECES =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final int FIRST_PIECE_SLOT = 10;

    private final OpenCore plugin = OpenCore.getInstance();
    private final YamlConfiguration layout;

    HealplateMenu(Player player) {
        super(player, Layouts.text(OpenCore.getInstance().getFiles().get(FILE), "title", "ʜᴇᴀʟᴘʟᴀᴛᴇ"), 3);
        this.layout = plugin.getFiles().get(FILE);
    }

    @Override
    protected void draw() {
        set(Layouts.number(layout, "info.slot", 4), Recharging.infoIcon(layout, getPlayer()));
        for (int index = 0; index < PIECES.size(); index++) {
            EquipmentSlot slot = PIECES.get(index);
            ItemStack worn = getPlayer().getInventory().getItem(slot);
            if (Healplates.isHealplate(worn)) {
                set(FIRST_PIECE_SLOT + index, pieceIcon(worn), event -> {
                    if (event.getClick() != ClickType.DOUBLE_CLICK) {
                        recharge(slot);
                    }
                });
            }
        }
        List<EquipmentSlot> needing = needingCharge();
        set(Layouts.number(layout, "recharge-all.slot", 16), Recharging.icon(layout, "recharge-all", Material.NETHER_STAR,
                        "pieces", needing.size(), "cost", Numbers.compact(totalCost(needing))),
                event -> {
                    if (event.getClick() != ClickType.DOUBLE_CLICK) {
                        rechargeAll();
                    }
                });
        set(Layouts.number(layout, "close.slot", 22), Items.close(), Click.of(() -> getPlayer().closeInventory()));
    }

    @Override
    protected CornerColor cornerColor() {
        return cornerColor(layout, CornerColor.ORANGE);
    }

    private void recharge(EquipmentSlot slot) {
        Player player = getPlayer();
        ItemStack worn = player.getInventory().getItem(slot);
        if (!Healplates.isHealplate(worn)) {
            refresh();
            return;
        }
        if (Healplates.isFull(worn)) {
            plugin.getMessages().send(player, "healplate.already-full", "item", Recharging.label(worn));
            return;
        }
        long cost = Healplates.rechargeCost(worn);
        if (!Recharging.pay(player, cost)) {
            return;
        }
        Healplates.setCharges(worn, Healplates.maxCharges());
        player.getInventory().setItem(slot, worn);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1F, 1.4F);
        plugin.getMessages().send(player, "healplate.recharged", "item", Recharging.label(worn), "cost", Numbers.compact(cost));
        refresh();
    }

    /** Recharges every worn piece that is not full, only if the player can pay for all of them. */
    private void rechargeAll() {
        Player player = getPlayer();
        List<EquipmentSlot> needing = needingCharge();
        if (needing.isEmpty()) {
            plugin.getMessages().send(player, "healplate.nothing-to-charge");
            return;
        }
        long cost = totalCost(needing);
        if (!Recharging.pay(player, cost)) {
            return;
        }
        for (EquipmentSlot slot : needing) {
            ItemStack worn = player.getInventory().getItem(slot);
            Healplates.setCharges(worn, Healplates.maxCharges());
            player.getInventory().setItem(slot, worn);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1F, 1.4F);
        plugin.getMessages().send(player, "healplate.recharged-all", "pieces", needing.size(), "cost", Numbers.compact(cost));
        refresh();
    }

    private long totalCost(List<EquipmentSlot> slots) {
        return slots.stream().mapToLong(slot -> Healplates.rechargeCost(getPlayer().getInventory().getItem(slot))).sum();
    }

    /** Worn healplate pieces below full charge. */
    private List<EquipmentSlot> needingCharge() {
        List<EquipmentSlot> needing = new ArrayList<>();
        for (EquipmentSlot slot : PIECES) {
            ItemStack worn = getPlayer().getInventory().getItem(slot);
            if (Healplates.isHealplate(worn) && !Healplates.isFull(worn)) {
                needing.add(slot);
            }
        }
        return needing;
    }

    private ItemStack pieceIcon(ItemStack worn) {
        return Recharging.chargeIcon(layout, "piece", worn, Healplates.charges(worn), Healplates.maxCharges(),
                Healplates.rechargeCost(worn));
    }
}
