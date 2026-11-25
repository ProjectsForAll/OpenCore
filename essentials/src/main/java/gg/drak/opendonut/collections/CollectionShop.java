package gg.drak.opendonut.collections;

import gg.drak.opendonut.OpenDonutEssentials;
import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.economy.EconomyModule;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.util.Numbers;
import gg.drak.opendonut.util.Text;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * The collection shop ({@code /collectionshop}, {@code collections.shop}): collection points
 * exchanged for money at {@code points-per-money}, and items for points.
 *
 * <p>Items are read by material name, so entries for materials this server version lacks
 * (newer armor trims on an older server) are left out rather than failing.
 */
public final class CollectionShop {
    private final OpenDonutEssentials plugin = OpenDonutEssentials.get();
    private final CollectionsModule module;

    CollectionShop(CollectionsModule module) {
        this.module = module;
    }

    /** A shop button: a money exchange of {@code points} (0 exchanges every whole multiple), or an item. */
    sealed interface Entry permits Exchange, Offer {
    }

    /** Spends {@code points} collection points on money; 0 spends as many as divide evenly. */
    record Exchange(long points) implements Entry {
    }

    /**
     * An item for sale: {@code amount} of {@code material} per purchase for {@code price}
     * points. A shift-click buys {@code bulk} purchases at once.
     */
    record Offer(String id, Material material, int amount, long price, int bulk) implements Entry {
    }

    public boolean enabled() {
        return plugin.getConf().feature("collections") && plugin.getConf().bool("collections.shop.enabled", true);
    }

    /** Points per 1 of money; at least 1. */
    long pointsPerMoney() {
        return Math.max(1L, plugin.getConf().number("collections.shop.points-per-money", 5L));
    }

    /** Whether money can be paid out: OpenDonut's economy or another Vault provider, switched on. */
    boolean moneyAvailable() {
        EconomyModule economy = plugin.getEconomy();
        return economy != null && economy.available() && plugin.getConf().feature("economy");
    }

    /** Every button, money exchanges first, then items in config order. */
    List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        if (moneyAvailable()) {
            for (Long points : plugin.getConf().yaml().getLongList("collections.shop.money-exchanges")) {
                if (points != null && points >= pointsPerMoney()) {
                    entries.add(new Exchange(points));
                }
            }
            entries.add(new Exchange(0L));
        }
        ConfigurationSection items = plugin.getConf().yaml().getConfigurationSection("collections.shop.items");
        if (items != null) {
            for (String id : items.getKeys(false)) {
                ConfigurationSection item = items.getConfigurationSection(id);
                Material material = item == null ? null : Material.matchMaterial(item.getString("material", ""));
                long price = item == null ? 0L : item.getLong("price", 0L);
                if (material == null || !material.isItem() || material.isAir() || price < 1) {
                    continue;
                }
                int amount = Math.max(1, Math.min(material.getMaxStackSize(), item.getInt("amount", 1)));
                entries.add(new Offer(id, material, amount, price, Math.max(1, item.getInt("bulk", 1))));
            }
        }
        return entries;
    }

    public enum Result { BOUGHT, INSUFFICIENT, NO_SPACE, UNAVAILABLE }

    /** Buys {@code times} purchases of {@code offer}. Main thread. */
    Result buy(Player player, Offer offer, int times) {
        long price = offer.price() * times;
        int total = offer.amount() * times;
        if (!enabled()) {
            return Result.UNAVAILABLE;
        }
        if (!module.getPoints().has(player.getUniqueId(), price)) {
            return Result.INSUFFICIENT;
        }
        if (!fits(player, new ItemStack(offer.material()), total)) {
            return Result.NO_SPACE;
        }
        if (!module.getPoints().withdraw(player.getUniqueId(), price)) {
            return Result.INSUFFICIENT;
        }
        int left = total;
        while (left > 0) {
            ItemStack stack = new ItemStack(offer.material(), Math.min(left, offer.material().getMaxStackSize()));
            left -= stack.getAmount();
            for (ItemStack overflow : player.getInventory().addItem(stack).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), overflow);
            }
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1F, 1F);
        plugin.getMessages().send(player, "collections.shop.bought", "amount", total,
                "item", Text.strip(Compat.displayName(new ItemStack(offer.material()))),
                "price", Numbers.grouped(price), "points", Numbers.grouped((long) module.getPoints().get(player.getUniqueId())));
        return Result.BOUGHT;
    }

    /** Exchanges {@code exchange}'s points for money at {@link #pointsPerMoney()}. Main thread. */
    Result exchange(Player player, Exchange exchange) {
        if (!enabled() || !moneyAvailable()) {
            return Result.UNAVAILABLE;
        }
        long rate = pointsPerMoney();
        long have = (long) module.getPoints().get(player.getUniqueId());
        long spend = exchange.points() > 0 ? exchange.points() - exchange.points() % rate : have - have % rate;
        if (spend < rate || have < spend) {
            return Result.INSUFFICIENT;
        }
        if (!module.getPoints().withdraw(player.getUniqueId(), spend)) {
            return Result.INSUFFICIENT;
        }
        double money = (double) spend / rate;
        if (!plugin.getEconomy().deposit(player, money)) {
            module.getPoints().deposit(player.getUniqueId(), spend);
            return Result.UNAVAILABLE;
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1F, 1F);
        plugin.getMessages().send(player, "collections.shop.exchanged", "price", Numbers.grouped(spend),
                "money", plugin.getEconomy().format(money),
                "points", Numbers.grouped((long) module.getPoints().get(player.getUniqueId())));
        return Result.BOUGHT;
    }

    /** Whether {@code amount} of {@code item} fits in the player's storage slots. */
    private static boolean fits(Player player, ItemStack item, int amount) {
        int max = item.getMaxStackSize();
        int room = 0;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (Compat.isEmpty(slot)) {
                room += max;
            } else if (slot.isSimilar(item)) {
                room += Math.max(0, max - slot.getAmount());
            }
            if (room >= amount) {
                return true;
            }
        }
        return false;
    }

    public void open(Player player) {
        if (!enabled()) {
            plugin.getMessages().send(player, "collections.shop.disabled");
            return;
        }
        new Menu(player).open();
    }

    private void report(Player player, Result result) {
        switch (result) {
            case INSUFFICIENT -> plugin.getMessages().send(player, "collections.shop.insufficient",
                    "points", Numbers.grouped((long) module.getPoints().get(player.getUniqueId())));
            case NO_SPACE -> plugin.getMessages().send(player, "collections.shop.no-space");
            case UNAVAILABLE -> plugin.getMessages().send(player, "collections.shop.unavailable");
            case BOUGHT -> {
            }
        }
    }

    private final class Menu extends PagedMenu<Entry> {
        Menu(Player player) {
            super(player, Lang.text("menus.collections.shop.title"), 6);
        }

        @Override
        protected List<Entry> entries() {
            return CollectionShop.this.entries();
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        private long balance() {
            return (long) module.getPoints().get(getPlayer().getUniqueId());
        }

        @Override
        protected void drawChrome() {
            set(4, Items.of(Material.EMERALD).name(Lang.text("menus.collections.shop.balance.name"))
                    .lore(Lang.lines("menus.collections.shop.balance.lore", "points", Numbers.grouped(balance()),
                            "rate", pointsPerMoney()))
                    .build());
            set(49, Items.back(), Click.of(() -> CollectionMenus.openOwn(getPlayer())));
        }

        @Override
        protected ItemStack render(Entry entry) {
            long balance = balance();
            if (entry instanceof Exchange exchange) {
                long rate = pointsPerMoney();
                long spend = exchange.points() > 0 ? exchange.points() - exchange.points() % rate : balance - balance % rate;
                double money = (double) spend / rate;
                String path = exchange.points() > 0 ? "menus.collections.shop.exchange" : "menus.collections.shop.exchange-all";
                Items item = Items.of(exchange.points() > 0 ? Material.GOLD_NUGGET : Material.GOLD_INGOT)
                        .name(Lang.text(path + ".name", "price", Numbers.grouped(spend), "money", plugin.getEconomy().format(money)))
                        .lore(Lang.lines(path + ".lore", "price", Numbers.grouped(spend), "money", plugin.getEconomy().format(money),
                                "rate", rate));
                if (exchange.points() > 0) {
                    item.amount((int) Math.max(1, Math.min(64, exchange.points() / Math.max(1, rate * 10))));
                }
                return item.build();
            }
            Offer offer = (Offer) entry;
            List<String> lore = new ArrayList<>(Lang.lines("menus.collections.shop.item.lore",
                    "price", Numbers.grouped(offer.price()), "amount", offer.amount()));
            lore.add(balance >= offer.price() ? Lang.text("menus.collections.shop.item.affordable")
                    : Lang.text("menus.collections.shop.item.unaffordable", "points", Numbers.grouped(balance)));
            if (offer.bulk() > 1) {
                lore.addAll(Lang.lines("menus.collections.shop.item.bulk-lore", "bulk", offer.bulk(),
                        "total", offer.amount() * offer.bulk(), "price", Numbers.grouped(offer.price() * offer.bulk())));
            }
            return Items.of(offer.material()).amount(offer.amount()).lore(lore).build();
        }

        @Override
        protected void onClick(Entry entry, InventoryClickEvent event) {
            Result result = entry instanceof Exchange exchange ? exchange(getPlayer(), exchange)
                    : buy(getPlayer(), (Offer) entry, event.isShiftClick() ? ((Offer) entry).bulk() : 1);
            report(getPlayer(), result);
            refresh();
        }
    }
}
