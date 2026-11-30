package gg.drak.opencore.slayer;

import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.Numbers;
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
        show(player, Lang.text("menus.slayer-leaderboards.overall-title"), OpenCoreEssentials.get().getSlayer().topOverall(),
                () -> new Hub(player).open());
    }

    public static void openCategoryTotal(Player player, SlayerCategory category) {
        show(player, Lang.text("menus.slayer-leaderboards.category-total-title", "accent", category.getAccent(), "category", category.getDisplayName()),
                OpenCoreEssentials.get().getSlayer().top(category), () -> new CategoryBoards(player, category).open());
    }

    public static void openMob(Player player, SlayerDefinition definition) {
        show(player, Lang.text("menus.slayer-leaderboards.entry-title", "accent", definition.category().getAccent(), "name", definition.displayName()),
                OpenCoreEssentials.get().getSlayer().top(definition),
                () -> new CategoryBoards(player, definition.category()).open());
    }

    private static void show(Player player, String title, CompletableFuture<List<SlayerModule.Ranked>> rows, Runnable back) {
        rows.thenAccept(list -> new Ranking(player, title, list, back).open());
    }

    private static final class Hub extends Menu {
        Hub(Player player) {
            super(player, Lang.text("menus.slayer-leaderboards.title"), 6);
        }

        @Override
        protected void draw() {
            set(13, Items.of(Material.NETHERITE_SWORD).name(Lang.text("menus.slayer-leaderboards.overall.name"))
                    .lore(Lang.lines("menus.slayer-leaderboards.overall.lore"))
                    .hideAttributes().build(), Click.of(() -> openOverall(getPlayer())));
            List<SlayerCategory> categories = SlayerCatalog.categories();
            int[] slots = SlayerMenus.categorySlots(categories.size());
            for (int i = 0; i < categories.size() && i < slots.length; i++) {
                SlayerCategory category = categories.get(i);
                set(slots[i],Items.of(category.getIcon())
                        .name(Lang.text("menus.slayer-leaderboards.category.name", "accent", category.getAccent(), "category", category.getDisplayName()))
                        .lore(Lang.lines("menus.slayer-leaderboards.category.lore"))
                        .hideAttributes().build(), Click.of(() -> new CategoryBoards(getPlayer(), category).open()));
            }
            set(49, Items.close(), Click.of(() -> getPlayer().closeInventory()));
        }
    }

    private static final class CategoryBoards extends PagedMenu<SlayerDefinition> {
        private final SlayerCategory category;

        CategoryBoards(Player player, SlayerCategory category) {
            super(player, Lang.text("menus.slayer-leaderboards.category-title", "accent", category.getAccent(), "category", category.getDisplayName()), 6);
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
            set(4, Items.of(Material.GOLD_INGOT).name(Lang.text("menus.slayer-leaderboards.category-total.name", "accent", category.getAccent(), "category", category.getDisplayName()))
                    .lore(Lang.lines("menus.slayer-leaderboards.category-total.lore")).build(),
                    Click.of(() -> openCategoryTotal(getPlayer(), category)));
            set(49, Items.back(), Click.of(() -> new Hub(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(SlayerDefinition definition) {
            return Items.of(definition.icon()).name(Lang.text("menus.slayer-leaderboards.entry.name", "accent", category.getAccent(), "name", definition.displayName()))
                    .lore(Lang.lines("menus.slayer-leaderboards.entry.lore")).hideAttributes().build();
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
                            : Lang.text("menus.leaderboards.not-top", "size", SlayerModule.BOARD_SIZE))).build());
            set(49, Items.back(), Click.of(back));
        }

        @Override
        protected ItemStack render(SlayerModule.Ranked entry) {
            int position = rows.indexOf(entry) + 1;
            String name = entry.name() == null ? "?" : entry.name();
            return Items.head(entry.uuid(), name).name(Lang.text("menus.leaderboards.entry.name", "position", position, "player", name))
                    .lore(Lang.lines("menus.slayer-leaderboards.ranked-lore", "kills", Numbers.grouped(entry.kills()))).build();
        }

        @Override
        protected void onClick(SlayerModule.Ranked entry, InventoryClickEvent event) {
        }
    }
}
