package gg.drak.opendonut.progression;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.OpenDonutEssentials;
import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.stats.StatsModule;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** The {@code /progression} menu and the {@code /progressionleaderboard} menus. */
@UtilityClass
public class ProgressionMenus {
    public static final int BOARD_SIZE = 100;
    private static final int STARS_SLOT = 4;
    private static final int LEADERBOARDS_SLOT = 49;
    private static final int HUB_STARS_SLOT = 3;
    private static final int HUB_OWN_SLOT = 4;
    private static final int HUB_TOTAL_SLOT = 5;

    public static void openProgress(Player viewer, Profile profile) {
        new Progress(viewer, profile).open();
    }

    public static void openHub(Player viewer) {
        new Hub(viewer).open();
    }

    /**
     * Opens one board: a category, or total XP when {@code stat} is null, shown as stars
     * when {@code stars} is set.
     */
    public static void openBoard(Player viewer, ProgressionStat stat, boolean stars) {
        OpenDonutEssentials.get().getProgression().board(stat, BOARD_SIZE)
                .thenAccept(rows -> new Ranking(viewer, stat, stars, rows).open());
    }

    private static ProgressionModule module() {
        return OpenDonutEssentials.get().getProgression();
    }

    static String bar(double progress) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, progress)) * 10);
        return Lang.text("menus.progression.bar-filled") + Lang.text("menus.progression.bar-character").repeat(filled)
                + Lang.text("menus.progression.bar-empty") + Lang.text("menus.progression.bar-character").repeat(10 - filled);
    }

    private static final class Progress extends Menu {
        private final Profile profile;

        Progress(Player viewer, Profile profile) {
            super(viewer, Lang.text("menus.progression.title"), 6);
            this.profile = profile;
        }

        @Override
        protected void draw() {
            ProgressionModule module = module();
            double total = module.totalXp(profile);
            long stars = StarsFormula.starsFromTotalXp(total);
            double progress = StarsFormula.progressToNextStar(total);
            set(STARS_SLOT, Items.of(Material.NETHER_STAR).name(Lang.text("menus.progression.stars.name", "player", profile.name()))
                    .lore(Lang.lines("menus.progression.stars.lore", "stars", stars, "total", ProgressionModule.format(total),
                            "bar", bar(progress), "into", ProgressionModule.format(StarsFormula.xpIntoCurrentStar(total)),
                            "cost", ProgressionModule.format(StarsFormula.costForNextStar(stars)),
                            "percent", Math.round(progress * 100)))
                    .build());
            int[] slots = PagedMenu.innerSlots(6);
            int index = 0;
            for (ProgressionStat stat : ProgressionStat.values()) {
                double amount = profile.amount(stat);
                double weight = module.weight(stat);
                set(slots[index++], Items.of(stat.getIcon()).name(Lang.text("menus.progression.category.name", "category", stat.getDisplayName()))
                        .lore(Lang.lines("menus.progression.category.lore", "amount", ProgressionModule.format(amount),
                                "weight", ProgressionModule.format(weight), "xp", ProgressionModule.format(amount * weight)))
                        .hideAttributes().build());
            }
            set(LEADERBOARDS_SLOT, Items.of(Material.GOLD_INGOT).name(Lang.text("menus.progression.leaderboards.name"))
                    .lore(Lang.lines("menus.progression.leaderboards.lore")).build(),
                    Click.of(() -> openHub(getPlayer())));
            fillEmpty(Items.blackPane());
        }
    }

    private static final class Hub extends Menu {
        Hub(Player viewer) {
            super(viewer, Lang.text("menus.progression.hub-title"), 6);
        }

        @Override
        protected void draw() {
            set(HUB_STARS_SLOT, Items.of(Material.NETHER_STAR).name(Lang.text("menus.progression.hub-stars.name"))
                    .lore(Lang.lines("menus.progression.hub-stars.lore")).build(),
                    Click.of(() -> openBoard(getPlayer(), null, true)));
            set(HUB_OWN_SLOT, Items.head(getPlayer()).name(Lang.text("menus.progression.hub-own.name"))
                    .lore(Lang.lines("menus.progression.hub-own.lore")).build(),
                    Click.of(() -> openProgress(getPlayer(), module().profile(getPlayer()))));
            set(HUB_TOTAL_SLOT, Items.of(Material.EXPERIENCE_BOTTLE).name(Lang.text("menus.progression.hub-total.name"))
                    .lore(Lang.lines("menus.progression.hub-total.lore")).build(),
                    Click.of(() -> openBoard(getPlayer(), null, false)));
            int[] slots = PagedMenu.innerSlots(6);
            int index = 0;
            for (ProgressionStat stat : ProgressionStat.values()) {
                set(slots[index++], Items.of(stat.getIcon()).name(Lang.text("menus.progression.category.name", "category", stat.getDisplayName()))
                        .lore(Lang.lines("menus.progression.hub-category.lore",
                                "category", stat.getDisplayName().toLowerCase(java.util.Locale.ROOT),
                                "weight", ProgressionModule.format(module().weight(stat))))
                        .hideAttributes().build(),
                        Click.of(() -> openBoard(getPlayer(), stat, false)));
            }
            fillEmpty(Items.blackPane());
        }
    }

    private static final class Ranking extends PagedMenu<StatsModule.Ranked> {
        private final ProgressionStat stat;
        private final boolean stars;
        private final List<StatsModule.Ranked> rows;

        Ranking(Player viewer, ProgressionStat stat, boolean stars, List<StatsModule.Ranked> rows) {
            super(viewer, title(stat, stars), 6);
            this.stat = stat;
            this.stars = stars;
            this.rows = new ArrayList<>(rows);
        }

        private static String title(ProgressionStat stat, boolean stars) {
            if (stat != null) {
                return Lang.text("menus.progression.category.name", "category", stat.getDisplayName());
            }
            return Lang.text(stars ? "menus.progression.hub-stars.name" : "menus.progression.hub-total.name");
        }

        @Override
        protected List<StatsModule.Ranked> entries() {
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
                    .lore(Lang.lines("menus.progression.your-rank-lore", "rank", rank > 0 ? Lang.text("menus.leaderboards.rank", "rank", rank)
                            : Lang.text("menus.leaderboards.not-top", "size", BOARD_SIZE))).build(),
                    Click.of(() -> openProgress(getPlayer(), module().profile(getPlayer()))));
            set(49, Items.back(), Click.of(() -> openHub(getPlayer())));
        }

        @Override
        protected ItemStack render(StatsModule.Ranked entry) {
            int position = rows.indexOf(entry) + 1;
            String name = entry.name() == null ? "?" : entry.name();
            String value = stars
                    ? Lang.text("menus.progression.ranked-stars", "stars", StarsFormula.starsFromTotalXp(entry.value()))
                    : stat == null ? Lang.text("menus.progression.ranked-xp", "xp", ProgressionModule.format(entry.value()))
                    : ProgressionModule.format(entry.value());
            return Items.head(entry.uuid(), name)
                    .name(Lang.text("menus.leaderboards.entry.name", "position", position, "player", name))
                    .lore(Lang.lines("menus.leaderboards.entry.lore", "board", gg.drak.opendonut.util.Text.strip(title(stat, stars)), "value", value))
                    .build();
        }

        @Override
        protected void onClick(StatsModule.Ranked entry, InventoryClickEvent event) {
        }
    }
}
