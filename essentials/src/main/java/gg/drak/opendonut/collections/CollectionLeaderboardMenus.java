package gg.drak.opendonut.collections;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.OpenDonutEssentials;
import gg.drak.opendonut.config.Lang;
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
        show(player, Lang.text("menus.collection-leaderboards.overall-title"), OpenDonutEssentials.get().getCollections().topOverall(),
                () -> new Hub(player).open());
    }

    public static void openCategoryTotal(Player player, CollectionCategory category) {
        show(player, Lang.text("menus.collection-leaderboards.category-total-title", "accent", category.getAccent(), "category", category.getDisplayName()),
                OpenDonutEssentials.get().getCollections().top(category), () -> new CategoryBoards(player, category).open());
    }

    public static void openCollection(Player player, CollectionDefinition definition) {
        show(player, Lang.text("menus.collection-leaderboards.entry-title", "accent", definition.category().getAccent(), "name", definition.displayName()),
                OpenDonutEssentials.get().getCollections().top(definition),
                () -> new CategoryBoards(player, definition.category()).open());
    }

    private static void show(Player player, String title, CompletableFuture<List<CollectionsModule.Ranked>> rows, Runnable back) {
        rows.thenAccept(list -> new Ranking(player, title, list, back).open());
    }

    private static final class Hub extends Menu {
        Hub(Player player) {
            super(player, Lang.text("menus.collection-leaderboards.title"), 6);
        }

        @Override
        protected void draw() {
            set(13, Items.of(Material.NETHER_STAR).name(Lang.text("menus.collection-leaderboards.overall.name"))
                    .lore(Lang.lines("menus.collection-leaderboards.overall.lore")).build(),
                    Click.of(() -> openOverall(getPlayer())));
            CollectionCategory[] categories = CollectionCategory.values();
            for (int i = 0; i < categories.length && i < CollectionMenus.CATEGORY_SLOTS.length; i++) {
                CollectionCategory category = categories[i];
                set(CollectionMenus.CATEGORY_SLOTS[i], Items.of(category.getIcon())
                        .name(Lang.text("menus.collection-leaderboards.category.name", "accent", category.getAccent(), "category", category.getDisplayName()))
                        .lore(Lang.lines("menus.collection-leaderboards.category.lore"))
                        .hideAttributes().build(), Click.of(() -> new CategoryBoards(getPlayer(), category).open()));
            }
            set(49, Items.close(), Click.of(() -> getPlayer().closeInventory()));
        }
    }

    private static final class CategoryBoards extends PagedMenu<CollectionDefinition> {
        private final CollectionCategory category;

        CategoryBoards(Player player, CollectionCategory category) {
            super(player, Lang.text("menus.collection-leaderboards.category-title", "accent", category.getAccent(), "category", category.getDisplayName()), 6);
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
                set(4, Items.of(Material.GOLD_INGOT).name(Lang.text("menus.collection-leaderboards.category-total.name", "accent", category.getAccent(), "category", category.getDisplayName()))
                        .lore(Lang.lines("menus.collection-leaderboards.category-total.lore")).build(),
                        Click.of(() -> openCategoryTotal(getPlayer(), category)));
            }
            set(49, Items.back(), Click.of(() -> new Hub(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(CollectionDefinition definition) {
            return Items.of(definition.icon()).name(Lang.text("menus.collection-leaderboards.entry.name", "accent", category.getAccent(), "name", definition.displayName()))
                    .lore(Lang.lines("menus.collection-leaderboards.entry.lore")).hideAttributes().build();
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
                set(22, Items.of(Material.BARRIER).name(Lang.text("menus.common.nobody-yet")).build());
            }
            int rank = -1;
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).uuid().equals(getPlayer().getUniqueId())) {
                    rank = i + 1;
                    break;
                }
            }
            set(4, Items.head(getPlayer()).name(Lang.text("menus.leaderboards.your-rank.name"))
                    .lore(Lang.lines("menus.leaderboards.your-rank.lore", "rank", rank > 0 ? Lang.text("menus.leaderboards.rank", "rank", rank)
                            : Lang.text("menus.leaderboards.not-top", "size", CollectionsModule.BOARD_SIZE))).build());
            set(49, Items.back(), Click.of(back));
        }

        @Override
        protected ItemStack render(CollectionsModule.Ranked entry) {
            int position = rows.indexOf(entry) + 1;
            String name = entry.name() == null ? "?" : entry.name();
            return Items.head(entry.uuid(), name).name(Lang.text("menus.leaderboards.entry.name", "position", position, "player", name))
                    .lore(Lang.lines("menus.collection-leaderboards.ranked-lore", "amount", Numbers.grouped(entry.amount()))).build();
        }

        @Override
        protected void onClick(CollectionsModule.Ranked entry, InventoryClickEvent event) {
        }
    }
}
