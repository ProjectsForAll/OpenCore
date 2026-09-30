package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.Messages;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.util.Numbers;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /crates}: the player's balances and the buttons that buy playtime and sharded crate
 * tokens, laid out by {@code guis/cratesgui.yml}. {@code <color>} in an icon's text is that
 * icon's {@code color}.
 */
final class TokenShopMenu extends Menu {
    private static final String FILE = "guis/cratesgui.yml";

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final CratesModule crates = plugin.getCrates();
    private final YamlConfiguration layout;

    TokenShopMenu(Player player) {
        super(player, OpenDonut.getInstance().getFiles().get(FILE).getString("title", "ᴄʀᴀᴛᴇѕ"), 3);
        this.layout = plugin.getFiles().get(FILE);
    }

    @Override
    protected void draw() {
        ItemStack corner = Items.filler(Items.material(layout.getString("corner-pane"), Material.LIME_STAINED_GLASS_PANE));
        ItemStack border = Items.filler(Items.material(layout.getString("border-pane"), Material.BLACK_STAINED_GLASS_PANE));
        for (int slot = 0; slot < 27; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            if ((row == 0 || row == 2) && (col == 0 || col == 8)) {
                set(slot, corner);
            } else if (row != 1 || col == 0 || col == 8) {
                set(slot, border);
            }
        }
        Player player = getPlayer();
        icon("info", 4, Material.BOOK, "credits", value("credits"), "play_credits", value("play_credits"),
                "shards", value("shards"), "money", value("money"));
        buyButton(CrateType.PLAY, "play", 11, Material.CLOCK, player);
        buyButton(CrateType.SHARD, "shard", 15, Material.AMETHYST_SHARD, player);
        ConfigurationSection close = layout.getConfigurationSection("close");
        set(close == null ? 22 : close.getInt("slot", 22),
                Items.of(Items.material(close == null ? null : close.getString("material"), Material.BARRIER))
                        .name(close == null ? "&cClose" : close.getString("name", "&cClose")).build(),
                Click.of(() -> getPlayer().closeInventory()));
    }

    private void buyButton(CrateType type, String key, int defaultSlot, Material fallback, Player player) {
        set(layout.getInt(key + ".slot", defaultSlot), iconItem(key, fallback, placeholders(type, player)), event -> {
            // A double-click arrives after its own single clicks; buying on it would charge again.
            if (event.getClick() != ClickType.DOUBLE_CLICK && crates.buyToken(player, type)) {
                refresh();
            }
        });
    }

    private Object[] placeholders(CrateType type, Player player) {
        return new Object[]{
                "price", Numbers.compact(crates.tokenPrice(type)),
                "amount", Numbers.compact(crates.tokenCurrency(type).get(player.getUniqueId())),
                "tokens", Numbers.compact(type.store().get(player.getUniqueId()))};
    }

    private void icon(String key, int defaultSlot, Material fallback, Object... placeholders) {
        set(layout.getInt(key + ".slot", defaultSlot), iconItem(key, fallback, placeholders));
    }

    private ItemStack iconItem(String key, Material fallback, Object[] placeholders) {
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

    private String value(String name) {
        String value = plugin.getValues().resolve(getPlayer(), name);
        return value == null ? "0" : value;
    }
}
