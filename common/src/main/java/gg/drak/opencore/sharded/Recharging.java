package gg.drak.opencore.sharded;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.economy.BalanceStore;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.util.Numbers;
import gg.drak.opencore.util.Text;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** What the {@code /healplate} and {@code /charges} menus share: pricing, payment and icons. */
@UtilityClass
class Recharging {
    /**
     * Shards for {@code missing} charges when one shard buys {@code perShard} of them. A
     * started batch costs a whole shard, so 91 to 100 missing charges at 10 per shard cost 10.
     */
    static long cost(int missing, int perShard) {
        long batch = Math.max(1, perShard);
        return (Math.max(0, missing) + batch - 1) / batch;
    }

    /** Takes {@code cost} shards, or tells the player they have too few and returns false. */
    static boolean pay(Player player, long cost) {
        OpenCore plugin = OpenCore.getInstance();
        BalanceStore shards = plugin.getShards().getStore();
        if (cost > 0 && !shards.withdraw(player.getUniqueId(), cost)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1F, 1F);
            plugin.getMessages().send(player, "healplate.not-enough-shards", "cost", Numbers.compact(cost),
                    "shards", Numbers.compact(shards.get(player.getUniqueId())));
            return false;
        }
        return true;
    }

    /** The icon at {@code key} in a menu layout, with {@code <color>} replaced by that icon's color. */
    static ItemStack icon(ConfigurationSection layout, String key, Material fallback, Object... placeholders) {
        ConfigurationSection section = layout.getConfigurationSection(key);
        if (section == null) {
            return Items.of(fallback).build();
        }
        String color = Layouts.text(section, "color", "&#FFFFFF");
        List<String> lore = section.getStringList("lore").stream().map(line -> line.replace("<color>", color)).toList();
        return Items.of(Items.material(section.getString("material"), fallback))
                .name(Messages.apply(Layouts.text(section, "name", "").replace("<color>", color), placeholders))
                .lore(Items.apply(lore, placeholders))
                .hideAttributes()
                .build();
    }

    /** The info icon, with the player's balances. */
    static ItemStack infoIcon(ConfigurationSection layout, Player player) {
        return icon(layout, "info", Material.BOOK, "credits", value(player, "credits"), "gems", value(player, "gems"),
                "shards", value(player, "shards"), "money", value(player, "money"));
    }

    /** {@code item} with the layout's {@code <section>.recharge-lore} or {@code full-lore} below its own lore. */
    static ItemStack chargeIcon(ConfigurationSection layout, String section, ItemStack item, int charges, int max, long cost) {
        String color = Layouts.text(layout, section + ".color", "&#FFFFFF");
        List<String> extra = layout.getStringList(section + (charges >= max ? ".full-lore" : ".recharge-lore")).stream()
                .map(line -> line.replace("<color>", color)).toList();
        return Items.of(item)
                .addLore(Items.apply(extra, "cost", Numbers.compact(cost), "charges", charges, "max", max))
                .build();
    }

    /** The sharded item's name without colors. */
    static String label(ItemStack item) {
        ShardedItem sharded = ShardedItem.of(item);
        return sharded == null ? "" : Text.strip(sharded.getName());
    }

    private static String value(Player player, String name) {
        String value = OpenCore.getInstance().getValues().resolve(player, name);
        return value == null ? "0" : value;
    }
}
