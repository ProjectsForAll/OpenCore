package gg.drak.opendonut.progression;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.OpenDonutEssentials;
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
    private static final int SKILLS_SLOT = 48;
    private static final int LEADERBOARDS_SLOT = 50;
    private static final int HUB_STARS_SLOT = 3;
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
        return "#38C1FC" + "█".repeat(filled) + "#555555" + "█".repeat(10 - filled);
    }

    private static final class Progress extends Menu {
        private final Profile profile;

        Progress(Player viewer, Profile profile) {
            super(viewer, "#FFD700ᴘʀᴏɢʀᴇѕѕɪᴏɴ", 6);
            this.profile = profile;
        }

        @Override
        protected void draw() {
            ProgressionModule module = module();
            double total = module.totalXp(profile);
            long stars = StarsFormula.starsFromTotalXp(total);
            double progress = StarsFormula.progressToNextStar(total);
            set(STARS_SLOT, Items.of(Material.NETHER_STAR).name("#FFD700" + profile.name() + "'s Stars")
                    .lore("#AAAAAACurrent stars: #00FC88" + stars,
                            "#AAAAAATotal weighted XP: #FFFFFF" + ProgressionModule.format(total),
                            "",
                            "#AAAAAAProgress to next star",
                            bar(progress),
                            "#AAAAAA" + ProgressionModule.format(StarsFormula.xpIntoCurrentStar(total)) + " / "
                                    + ProgressionModule.format(StarsFormula.costForNextStar(stars))
                                    + " XP (#FFFFFF" + Math.round(progress * 100) + "%#AAAAAA)",
                            "",
                            "#38C1FCCosmetic progression only",
                            "#AAAAAANo combat or loot bonuses")
                    .build());
            int[] slots = PagedMenu.innerSlots(6);
            int index = 0;
            for (ProgressionStat stat : ProgressionStat.values()) {
                double amount = profile.amount(stat);
                double weight = module.weight(stat);
                set(slots[index++], Items.of(stat.getIcon()).name("#00FC88" + stat.getDisplayName())
                        .lore("#AAAAAAAmount: #FFFFFF" + ProgressionModule.format(amount),
                                "#AAAAAAWeight: #FFFFFF" + ProgressionModule.format(weight) + "x",
                                "#AAAAAAWeighted XP: #38C1FC" + ProgressionModule.format(amount * weight))
                        .hideAttributes().build());
            }
            set(SKILLS_SLOT, Items.of(Material.IRON_SWORD).name("#38C1FCѕᴋɪʟʟѕ")
                    .lore("#AAAAAACosmetic skill levels.", "", "#FFFFFFClick to view").hideAttributes().build(),
                    Click.of(() -> new Skills(getPlayer(), profile).open()));
            set(LEADERBOARDS_SLOT, Items.of(Material.GOLD_INGOT).name("#FFD700ʟᴇᴀᴅᴇʀʙᴏᴀʀᴅѕ").lore("#FFFFFFClick to view").build(),
                    Click.of(() -> openHub(getPlayer())));
            fillEmpty(Items.blackPane());
        }
    }

    /** A player's skills, kept apart from the categories since skills do not feed stars. */
    private static final class Skills extends Menu {
        private final Profile profile;

        Skills(Player viewer, Profile profile) {
            super(viewer, "#38C1FCѕᴋɪʟʟѕ", 4);
            this.profile = profile;
        }

        @Override
        protected void draw() {
            ProgressionModule module = module();
            double perLevel = module.skillXpPerLevel();
            int[] slots = PagedMenu.innerSlots(4);
            int index = 0;
            for (Skill skill : Skill.values()) {
                double xp = profile.skillXp(skill);
                double into = perLevel <= 0 ? 0 : (xp % perLevel) / perLevel;
                set(slots[index++], Items.of(skill.getIcon()).name("#38C1FC" + skill.getDisplayName())
                        .lore("#AAAAAASkill level: #00FC88" + module.skillLevel(profile, skill),
                                "#AAAAAAXP: #FFFFFF" + ProgressionModule.format(xp),
                                bar(into))
                        .hideAttributes().build());
            }
            set(31, Items.back(), Click.of(() -> openProgress(getPlayer(), profile)));
            fillEmpty(Items.blackPane());
        }
    }

    private static final class Hub extends Menu {
        Hub(Player viewer) {
            super(viewer, "#FFD700ᴘʀᴏɢʀᴇѕѕɪᴏɴ ʟᴇᴀᴅᴇʀʙᴏᴀʀᴅѕ", 6);
        }

        @Override
        protected void draw() {
            set(HUB_STARS_SLOT, Items.of(Material.NETHER_STAR).name("#FFD700ѕᴛᴀʀѕ")
                    .lore("#AAAAAAOverall star ranks.", "", "#FFFFFFClick to view").build(),
                    Click.of(() -> openBoard(getPlayer(), null, true)));
            set(HUB_TOTAL_SLOT, Items.of(Material.EXPERIENCE_BOTTLE).name("#38C1FCᴛᴏᴛᴀʟ ᴇxᴘᴇʀɪᴇɴᴄᴇ")
                    .lore("#AAAAAAWeighted total of every category.", "", "#FFFFFFClick to view").build(),
                    Click.of(() -> openBoard(getPlayer(), null, false)));
            int[] slots = PagedMenu.innerSlots(6);
            int index = 0;
            for (ProgressionStat stat : ProgressionStat.values()) {
                set(slots[index++], Items.of(stat.getIcon()).name("#00FC88" + stat.getDisplayName())
                        .lore("#AAAAAATop players by " + stat.getDisplayName().toLowerCase(java.util.Locale.ROOT) + ".",
                                "#AAAAAAWeight: #FFFFFF" + ProgressionModule.format(module().weight(stat)) + "x",
                                "", "#FFFFFFClick to view")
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
                return "#00FC88" + stat.getDisplayName();
            }
            return stars ? "#FFD700ѕᴛᴀʀѕ" : "#38C1FCᴛᴏᴛᴀʟ ᴇxᴘᴇʀɪᴇɴᴄᴇ";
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
                    .lore("#FFFFFF" + (rank > 0 ? "#" + rank : "Not in the top " + BOARD_SIZE)).build());
            set(49, Items.back(), Click.of(() -> openHub(getPlayer())));
        }

        @Override
        protected ItemStack render(StatsModule.Ranked entry) {
            int position = rows.indexOf(entry) + 1;
            String name = entry.name() == null ? "?" : entry.name();
            String value = stars
                    ? "#FFD700★ " + StarsFormula.starsFromTotalXp(entry.value())
                    : ProgressionModule.format(entry.value()) + (stat == null ? " XP" : "");
            return Items.head(entry.uuid(), name)
                    .name("#FFD700#" + position + " #FFFFFF" + name)
                    .lore("#AAAAAA" + gg.drak.opendonut.util.Text.strip(title(stat, stars)) + ": #00FC88" + value)
                    .build();
        }

        @Override
        protected void onClick(StatsModule.Ranked entry, InventoryClickEvent event) {
        }
    }
}
