package gg.drak.opencore.crates;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.util.Numbers;
import host.plas.bou.gui.GuiLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/**
 * A crate's shop: each reward at the player's rolled amount and its own price inside the
 * shell, and the info book in the middle of the top row. Clicking a reward buys it.
 */
final class CrateMenu extends Menu {
    private static final int MAX_REWARDS = 28;

    private final CratesModule crates = OpenCore.getInstance().getCrates();
    private final Crate crate;

    CrateMenu(Player player, Crate crate) {
        super(player, crate.colored(crate.displayName()), rows(crate));
        this.crate = crate;
    }

    /** Enough 7-wide inner rows for the rewards, plus the shell's top and bottom rows. */
    private static int rows(Crate crate) {
        int rewards = Math.min(MAX_REWARDS, crate.items().size());
        return Math.max(3, Math.min(6, (rewards + 6) / 7 + 2));
    }

    @Override
    protected void draw() {
        Player player = getPlayer();
        Map<String, Integer> amounts = crates.rolls(player, crate);
        List<String> purchaseLore = crates.config().getStringList("purchase-lore");
        List<CrateItem> items = crate.items();
        int[] slots = GuiLayout.listContentSlots(size());
        for (int i = 0; i < items.size() && i < slots.length; i++) {
            CrateItem item = items.get(i);
            int slot = slots[i];
            ItemStack display = item.create(crate);
            int amount = amounts.getOrDefault(item.key(), item.min());
            display.setAmount(Math.max(1, Math.min(amount, display.getMaxStackSize())));
            List<String> extra = new ArrayList<>();
            // A stack cannot show more than its maximum, so larger amounts are spelled out.
            if (amount > display.getMaxStackSize()) {
                extra.add(Lang.text("menus.crates.amount", "color", crate.color(), "amount", amount));
            }
            for (String line : purchaseLore) {
                extra.add(crate.colored(line));
            }
            ItemStack shown = Items.of(display).addLore(Items.apply(extra, placeholders(player, item.price()))).build();
            set(slot, shown, event -> {
                // A double-click arrives after its own single clicks; buying on it would charge again.
                if (event.getClick() == ClickType.DOUBLE_CLICK) {
                    return;
                }
                if (crates.buy(player, crate, item)) {
                    refresh();
                }
            });
        }
        set(4, book(placeholders(player, crates.price(crate.type()),
                crate.type().store().get(player.getUniqueId()))));
    }

    private Object[] placeholders(Player player, long price) {
        return placeholders(player, price, price);
    }

    /** {@code %currency%} is named for {@code currencyAmount}: a reward's price, or the book's balance. */
    private Object[] placeholders(Player player, long price, double currencyAmount) {
        return new Object[]{
                "price", Numbers.compact(price),
                "currency", crates.currency(crate.type(), currencyAmount),
                "balance", crates.balance(player, crate.type())};
    }

    private ItemStack book(Object[] placeholders) {
        ConfigurationSection section = crates.config().getConfigurationSection("info-book");
        if (section == null) {
            return Items.of(Material.BOOK).name(Lang.text("menus.crates.info-book")).build();
        }
        List<String> lore = section.getStringList("lore").stream().map(crate::colored).toList();
        return Items.of(Items.material(section.getString("material"), Material.BOOK))
                .name(crate.colored(Layouts.text(section, "name", Lang.text("menus.crates.info-book"))))
                .lore(Items.apply(lore, placeholders))
                .build();
    }
}
