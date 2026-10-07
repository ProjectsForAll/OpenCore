package gg.drak.opendonut.slayer;

import gg.drak.opendonut.OpenDonutEssentials;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.util.Numbers;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /slayerlb}: a hub with the overall board and one entry per category, each category
 * listing its total board and a board per mob.
 */
@UtilityClass
public class SlayerLeaderboardMenus {
    public static void openHub(Player player) {
        new Hub(player).open();
    }

    public static void openCategory(Player player, SlayerCategory category) {
        new CategoryBoards(player, category).open();
    }

    public static void openOverall(Player player) {
        show(player, "#FF5555&lOverall Slayer", OpenDonutEssentials.get().getSlayer().topOverall(),
                () -> new Hub(player).open());
    }

    public static void openCategoryTotal(Player player, SlayerCategory category) {
        show(player, category.getAccent() + "&l" + category.getDisplayName() + " Total",
                OpenDonutEssentials.get().getSlayer().top(category), () -> new CategoryBoards(player, category).open());
    }

    public static void openMob(Player player, SlayerDefinition definition) {
        show(player, definition.category().getAccent() + "&l" + definition.displayName() + " LB",
                OpenDonutEssentials.get().getSlayer().top(definition),
                () -> new CategoryBoards(player, definition.category()).open());
    }

    private static void show(Player player, String title, CompletableFuture<List<SlayerModule.Ranked>> rows, Runnable back) {
        rows.thenAccept(list -> new Ranking(player, title, list, back).open());
    }

    private static final class Hub extends Menu {
        Hub(Player player) {
            super(player, "#FF5555&lSlayer Leaderboards", 6);
        }

        @Override
        protected void draw() {
            set(13, Items.of(Material.NETHERITE_SWORD).name("#FF5555&lOverall")
                    .lore("#AAAAAATotal mobs slain across every category.", "", "#bdc8c9Click: #bbff6aView leaderboard")
                    .hideAttributes().build(), Click.of(() -> openOverall(getPlayer())));
            SlayerCategory[] categories = SlayerCategory.values();
            for (int i = 0; i < categories.length && i < SlayerMenus.CATEGORY_SLOTS.length; i++) {
                SlayerCategory category = categories[i];
                set(SlayerMenus.CATEGORY_SLOTS[i], Items.of(category.getIcon())
                        .name(category.getAccent() + "&l" + category.getDisplayName())
                        .lore("#AAAAAABrowse this category's leaderboards.", "", "#bdc8c9Click: #bbff6aOpen")
                        .hideAttributes().build(), Click.of(() -> new CategoryBoards(getPlayer(), category).open()));
            }
            set(49, Items.close(), Click.of(() -> getPlayer().closeInventory()));
        }
    }

    private static final class CategoryBoards extends PagedMenu<SlayerDefinition> {
        private final SlayerCategory category;

        CategoryBoards(Player player, SlayerCategory category) {
            super(player, category.getAccent() + "&l" + category.getDisplayName() + " Leaderboards", 6);
            this.category = category;
        }

        @Override
        protected List<SlayerDefinition> entries() {
            return SlayerCatalog.in(category);
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(4, Items.of(Material.GOLD_INGOT).name(category.getAccent() + "&lAll " + category.getDisplayName())
                    .lore("#AAAAAACombined kills for this category.", "", "#bdc8c9Click: #bbff6aView leaderboard").build(),
                    Click.of(() -> openCategoryTotal(getPlayer(), category)));
            set(49, Items.back(), Click.of(() -> new Hub(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(SlayerDefinition definition) {
            return Items.of(definition.icon()).name(category.getAccent() + "&l" + definition.displayName())
                    .lore("#AAAAAAKills of this mob.", "", "#bdc8c9Click: #bbff6aView").hideAttributes().build();
        }

        @Override
        protected void onClick(SlayerDefinition definition, InventoryClickEvent event) {
            openMob(getPlayer(), definition);
        }
    }

    private static final class Ranking extends PagedMenu<SlayerModule.Ranked> {
        private final List<SlayerModule.Ranked> rows;
        private final Runnable back;

        Ranking(Player player, String title, List<SlayerModule.Ranked> rows, Runnable back) {
            super(player, title, 6);
            this.rows = rows;
            this.back = back;
        }

        @Override
        protected List<SlayerModule.Ranked> entries() {
            return rows;
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            if (rows.isEmpty()) {
                set(22, Items.of(Material.BARRIER).name("#FF5555Nobody here yet").build());
            }
            int rank = -1;
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).uuid().equals(getPlayer().getUniqueId())) {
                    rank = i + 1;
                    break;
                }
            }
            set(4, Items.head(getPlayer()).name("#00FC88ʏᴏᴜʀ ʀᴀɴᴋ")
                    .lore("#FFFFFF" + (rank > 0 ? "#" + rank : "Not in the top " + SlayerModule.BOARD_SIZE)).build());
            set(49, Items.back(), Click.of(back));
        }

        @Override
        protected ItemStack render(SlayerModule.Ranked entry) {
            int position = rows.indexOf(entry) + 1;
            String name = entry.name() == null ? "?" : entry.name();
            return Items.head(entry.uuid(), name).name("#FFD700#" + position + " #FFFFFF" + name)
                    .lore("#AAAAAAKills: #00FC88" + Numbers.grouped(entry.kills())).build();
        }

        @Override
        protected void onClick(SlayerModule.Ranked entry, InventoryClickEvent event) {
        }
    }
}
