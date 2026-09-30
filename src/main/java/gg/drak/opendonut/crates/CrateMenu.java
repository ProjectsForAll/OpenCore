package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.util.Numbers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/**
 * A crate's shop: each reward at the player's rolled amount, a black bottom row, and the
 * info book in the bottom-left corner. Clicking a reward buys it.
 */
final class CrateMenu extends Menu {
    private static final int MAX_REWARDS = 45;

    private final CratesModule crates = OpenDonut.getInstance().getCrates();
    private final Crate crate;

    CrateMenu(Player player, Crate crate) {
        super(player, crate.colored(crate.displayName()), rows(crate));
        this.crate = crate;
    }

    private static int rows(Crate crate) {
        int rewards = Math.min(MAX_REWARDS, crate.items().size());
        return Math.max(2, Math.min(6, (rewards + 8) / 9 + 1));
    }

    @Override
    protected void draw() {
        Player player = getPlayer();
        Map<String, Integer> amounts = crates.rolls(player, crate);
        Object[] placeholders = placeholders(player);
        List<String> purchaseLore = crates.config().getStringList("purchase-lore");
        List<CrateItem> items = crate.items();
        for (int slot = 0; slot < items.size() && slot < MAX_REWARDS; slot++) {
            CrateItem item = items.get(slot);
            ItemStack display = item.create(crate);
            int amount = amounts.getOrDefault(item.key(), item.min());
            display.setAmount(Math.max(1, Math.min(amount, display.getMaxStackSize())));
            List<String> extra = new ArrayList<>();
            // A stack cannot show more than its maximum, so larger amounts are spelled out.
            if (amount > display.getMaxStackSize()) {
                extra.add("#AAAAAAAmount: " + crate.color() + amount);
            }
            for (String line : purchaseLore) {
                extra.add(crate.colored(line));
            }
            ItemStack shown = Items.of(display).addLore(Items.apply(extra, placeholders)).build();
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
        int bottom = size() - 9;
        for (int slot = bottom; slot < size(); slot++) {
            set(slot, Items.blackPane());
        }
        set(bottom, book(placeholders));
    }

    private Object[] placeholders(Player player) {
        return new Object[]{
                "price", Numbers.compact(crates.price(crate.type())),
                "currency", crates.currency(crate.type()),
                "balance", crates.balance(player, crate.type())};
    }

    private ItemStack book(Object[] placeholders) {
        ConfigurationSection section = crates.config().getConfigurationSection("info-book");
        if (section == null) {
            return Items.of(Material.BOOK).name("#38C1FCHow Crates Work").build();
        }
        List<String> lore = section.getStringList("lore").stream().map(crate::colored).toList();
        return Items.of(Items.material(section.getString("material"), Material.BOOK))
                .name(crate.colored(section.getString("name", "#38C1FCHow Crates Work")))
                .lore(Items.apply(lore, placeholders))
                .build();
    }
}
