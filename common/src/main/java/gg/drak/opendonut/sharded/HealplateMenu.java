package gg.drak.opendonut.sharded;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.Messages;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.util.Numbers;
import gg.drak.opendonut.util.Text;
import host.plas.bou.gui.CornerColor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /healplate}: the healplate pieces the player is wearing, each clickable to recharge
 * to full for {@link Healplates#rechargeCost()} shards, and a button that recharges every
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

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final YamlConfiguration layout;

    HealplateMenu(Player player) {
        super(player, OpenDonut.getInstance().getFiles().get(FILE).getString("title", "ʜᴇᴀʟᴘʟᴀᴛᴇ"), 3);
        this.layout = plugin.getFiles().get(FILE);
    }

    @Override
    protected void draw() {
        set(layout.getInt("info.slot", 4), iconItem("info", Material.BOOK, "credits", value("credits"),
                "play_credits", value("play_credits"), "shards", value("shards"), "money", value("money")));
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
        set(layout.getInt("recharge-all.slot", 16), iconItem("recharge-all", Material.NETHER_STAR,
                        "pieces", needing.size(), "cost", Numbers.compact(needing.size() * Healplates.rechargeCost())),
                event -> {
                    if (event.getClick() != ClickType.DOUBLE_CLICK) {
                        rechargeAll();
                    }
                });
        set(layout.getInt("close.slot", 22), Items.close(), Click.of(() -> getPlayer().closeInventory()));
    }

    @Override
    protected CornerColor cornerColor() {
        try {
            return CornerColor.valueOf(layout.getString("corner-color", "ORANGE").trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return CornerColor.ORANGE;
        }
    }

    private void recharge(EquipmentSlot slot) {
        Player player = getPlayer();
        ItemStack worn = player.getInventory().getItem(slot);
        if (!Healplates.isHealplate(worn)) {
            refresh();
            return;
        }
        if (Healplates.isFull(worn)) {
            plugin.getMessages().send(player, "healplate.already-full", "item", label(worn));
            return;
        }
        long cost = Healplates.rechargeCost();
        if (!pay(player, cost)) {
            return;
        }
        Healplates.setCharges(worn, Healplates.maxCharges());
        player.getInventory().setItem(slot, worn);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1F, 1.4F);
        plugin.getMessages().send(player, "healplate.recharged", "item", label(worn), "cost", Numbers.compact(cost));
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
        long cost = needing.size() * Healplates.rechargeCost();
        if (!pay(player, cost)) {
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

    private boolean pay(Player player, long cost) {
        BalanceStore shards = plugin.getShards().getStore();
        if (cost > 0 && !shards.withdraw(player.getUniqueId(), cost)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1F, 1F);
            plugin.getMessages().send(player, "healplate.not-enough-shards", "cost", Numbers.compact(cost),
                    "shards", Numbers.compact(shards.get(player.getUniqueId())));
            return false;
        }
        return true;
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
        String color = layout.getString("piece.color", "#FF7A59");
        String key = Healplates.isFull(worn) ? "piece.full-lore" : "piece.recharge-lore";
        List<String> extra = layout.getStringList(key).stream().map(line -> line.replace("<color>", color)).toList();
        return Items.of(worn)
                .addLore(Items.apply(extra, "cost", Numbers.compact(Healplates.rechargeCost()),
                        "charges", Healplates.charges(worn), "max", Healplates.maxCharges()))
                .build();
    }

    private ItemStack iconItem(String key, Material fallback, Object... placeholders) {
        ConfigurationSection section = layout.getConfigurationSection(key);
        if (section == null) {
            return Items.of(fallback).build();
        }
        String color = section.getString("color", "#FFFFFF");
        List<String> lore = section.getStringList("lore").stream().map(line -> line.replace("<color>", color)).toList();
        return Items.of(Items.material(section.getString("material"), fallback))
                .name(Messages.apply(section.getString("name", "").replace("<color>", color), placeholders))
                .lore(Items.apply(lore, placeholders))
                .hideAttributes()
                .build();
    }

    private static String label(ItemStack worn) {
        ShardedItem sharded = ShardedItem.of(worn);
        return sharded == null ? "" : Text.strip(sharded.getName());
    }

    private String value(String name) {
        String value = plugin.getValues().resolve(getPlayer(), name);
        return value == null ? "0" : value;
    }
}
