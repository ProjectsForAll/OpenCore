package gg.drak.opendonut.collections;

import gg.drak.opendonut.OpenDonut;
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
 * {@code /collectionsleaderboard}: a hub with the overall board and one entry per
 * category, each category listing its total board and a board per collection.
 */
@UtilityClass
public class CollectionLeaderboardMenus {
    public static void openHub(Player player) {
        new Hub(player).open();
    }

    public static void openCategory(Player player, CollectionCategory category) {
        new CategoryBoards(player, category).open();
    }

    public static void openOverall(Player player) {
        show(player, "#FFED6A&lOverall Collections", OpenDonutEssentials.get().getCollections().topOverall(),
                () -> new Hub(player).open());
    }

    public static void openCategoryTotal(Player player, CollectionCategory category) {
        show(player, category.getAccent() + "&l" + category.getDisplayName() + " Total",
                OpenDonutEssentials.get().getCollections().top(category), () -> new CategoryBoards(player, category).open());
    }

    public static void openCollection(Player player, CollectionDefinition definition) {
        show(player, definition.category().getAccent() + "&l" + definition.displayName() + " LB",
                OpenDonutEssentials.get().getCollections().top(definition),
                () -> new CategoryBoards(player, definition.category()).open());
    }

    private static void show(Player player, String title, CompletableFuture<List<CollectionsModule.Ranked>> rows, Runnable back) {
        rows.thenAccept(list -> new Ranking(player, title, list, back).open());
    }

    private static final class Hub extends Menu {
        Hub(Player player) {
            super(player, "#FFED6A&lCollections Leaderboards", 6);
        }

        @Override
        protected void draw() {
            set(13, Items.of(Material.NETHER_STAR).name("#FFED6A&lOverall")
                    .lore("#AAAAAATotal items collected across every collection.", "", "#bdc8c9Click: #bbff6aView leaderboard").build(),
                    Click.of(() -> openOverall(getPlayer())));
            CollectionCategory[] categories = CollectionCategory.values();
            for (int i = 0; i < categories.length && i < CollectionMenus.CATEGORY_SLOTS.length; i++) {
                CollectionCategory category = categories[i];
                set(CollectionMenus.CATEGORY_SLOTS[i], Items.of(category.getIcon())
                        .name(category.getAccent() + "&l" + category.getDisplayName())
                        .lore("#AAAAAABrowse this category's leaderboards.", "", "#bdc8c9Click: #bbff6aOpen")
                        .hideAttributes().build(), Click.of(() -> new CategoryBoards(getPlayer(), category).open()));
            }
            set(49, Items.close(), Click.of(() -> getPlayer().closeInventory()));
        }
    }

    private static final class CategoryBoards extends PagedMenu<CollectionDefinition> {
        private final CollectionCategory category;

        CategoryBoards(Player player, CollectionCategory category) {
            super(player, category.getAccent() + "&l" + category.getDisplayName() + " Leaderboards", 6);
            this.category = category;
        }

        @Override
        protected List<CollectionDefinition> entries() {
            return CollectionCatalog.in(category);
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            if (category.summable()) {
                set(4, Items.of(Material.GOLD_INGOT).name(category.getAccent() + "&lAll " + category.getDisplayName())
                        .lore("#AAAAAACombined totals for this category.", "", "#bdc8c9Click: #bbff6aView leaderboard").build(),
                        Click.of(() -> openCategoryTotal(getPlayer(), category)));
            }
            set(49, Items.back(), Click.of(() -> new Hub(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(CollectionDefinition definition) {
            return Items.of(definition.icon()).name(category.getAccent() + "&l" + definition.displayName())
                    .lore("#AAAAAASpecific collection leaderboard.", "", "#bdc8c9Click: #bbff6aView").hideAttributes().build();
        }

        @Override
        protected void onClick(CollectionDefinition definition, InventoryClickEvent event) {
            openCollection(getPlayer(), definition);
        }
    }

    private static final class Ranking extends PagedMenu<CollectionsModule.Ranked> {
        private final List<CollectionsModule.Ranked> rows;
        private final Runnable back;

        Ranking(Player player, String title, List<CollectionsModule.Ranked> rows, Runnable back) {
            super(player, title, 6);
            this.rows = rows;
            this.back = back;
        }

        @Override
        protected List<CollectionsModule.Ranked> entries() {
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
                    .lore("#FFFFFF" + (rank > 0 ? "#" + rank : "Not in the top " + CollectionsModule.BOARD_SIZE)).build());
            set(49, Items.back(), Click.of(back));
        }

        @Override
        protected ItemStack render(CollectionsModule.Ranked entry) {
            int position = rows.indexOf(entry) + 1;
            String name = entry.name() == null ? "?" : entry.name();
            return Items.head(entry.uuid(), name).name("#FFD700#" + position + " #FFFFFF" + name)
                    .lore("#AAAAAACollected: #00FC88" + Numbers.grouped(entry.amount())).build();
        }

        @Override
        protected void onClick(CollectionsModule.Ranked entry, InventoryClickEvent event) {
        }
    }
}
