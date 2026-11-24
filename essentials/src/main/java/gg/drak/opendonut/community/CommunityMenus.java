package gg.drak.opendonut.community;

import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.util.Numbers;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** The community goal menus: a goal's point rules, and its leaderboard as player heads. */
@UtilityClass
class CommunityMenus {
    private static final int LEADERBOARD_SIZE = 100;

    /** A goal's summary and every configured target with its points, highest first. */
    static final class Info extends PagedMenu<Map.Entry<String, Long>> {
        private final CommunityGoal goal;

        Info(Player player, CommunityGoal goal) {
            super(player, Lang.text("menus.community-goals.info-title", "goal", goal.getId()), 6);
            this.goal = goal;
        }

        @Override
        protected List<Map.Entry<String, Long>> entries() {
            List<Map.Entry<String, Long>> rules = new ArrayList<>(goal.rules().entrySet());
            rules.sort(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder()).thenComparing(Map.Entry.comparingByKey()));
            return rules;
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            List<String> lore = new ArrayList<>(Lang.lines("menus.community-goals.goal.lore", "type", goal.getType().name(),
                    "status", goal.getStatus().name(),
                    "started", goal.getStartedAt() <= 0L ? Lang.text("menus.community-goals.goal.not-started") : CommunityGoalsModule.formatDate(goal.getStartedAt()),
                    "ends", goal.getTimedEndAt() > 0L ? CommunityGoalsModule.formatDate(goal.getTimedEndAt()) : Lang.text("menus.community-goals.goal.no-time-limit")));
            if (goal.getEndedAt() > 0L) {
                lore.add(Lang.text("menus.community-goals.goal.ended", "ended", CommunityGoalsModule.formatDate(goal.getEndedAt())));
            }
            lore.addAll(Lang.lines("menus.community-goals.goal.footer-lore", "points", Numbers.grouped(goal.score(getPlayer().getUniqueId()))));
            set(4, Items.of(Material.NETHER_STAR).name(Lang.text("menus.community-goals.goal.name", "goal", goal.getId())).lore(lore).build(),
                    Click.of(() -> new Ranking(getPlayer(), goal).open()));
            if (goal.rules().isEmpty()) {
                set(22, Items.of(Material.BARRIER).name(Lang.text("menus.community-goals.no-targets.name")).lore(Lang.lines("menus.community-goals.no-targets.lore")).build());
            }
        }

        @Override
        protected ItemStack render(Map.Entry<String, Long> entry) {
            CommunityGoal.Rule rule = goal.decode(entry.getKey());
            String target = CommunityGoalsModule.describe(rule.activity(), rule.target());
            boolean mining = rule.activity() == CommunityGoalType.MINING;
            return Items.of(icon(rule))
                    .name(Lang.text("menus.community-goals.target.name", "target", target))
                    .lore(Lang.lines(mining ? "menus.community-goals.target.block-lore" : "menus.community-goals.target.entity-lore",
                            "target", target, "points", Numbers.grouped(entry.getValue())))
                    .hideAttributes().build();
        }

        @Override
        protected void onClick(Map.Entry<String, Long> entry, InventoryClickEvent event) {
        }

        private static Material icon(CommunityGoal.Rule rule) {
            if (rule.activity() == CommunityGoalType.MINING) {
                return Items.material(rule.target(), Material.STONE);
            }
            if (rule.target().equals(CommunityGoalType.KILLING.getTargetKey())) {
                return Material.ZOMBIE_SPAWN_EGG;
            }
            if (rule.target().equals("player")) {
                return Material.PLAYER_HEAD;
            }
            return Items.material(rule.target() + "_spawn_egg", Material.NAME_TAG);
        }
    }

    /** The goal's top players. */
    static final class Ranking extends PagedMenu<CommunityGoal.Score> {
        private final CommunityGoal goal;
        private List<CommunityGoal.Score> rows = List.of();

        Ranking(Player player, CommunityGoal goal) {
            super(player, Lang.text("menus.community-goals.ranking-title", "goal", goal.getId()), 6);
            this.goal = goal;
        }

        @Override
        protected List<CommunityGoal.Score> entries() {
            rows = goal.leaderboard(LEADERBOARD_SIZE);
            return rows;
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            if (goal.leaderboard(1).isEmpty()) {
                set(22, Items.of(Material.BARRIER).name(Lang.text("menus.community-goals.no-points")).build());
            }
            set(4, Items.head(getPlayer()).name(Lang.text("menus.community-goals.your-points.name"))
                    .lore(Lang.lines("menus.community-goals.your-points.lore", "points", Numbers.grouped(goal.score(getPlayer().getUniqueId())))).build());
            set(49, Items.back(), Click.of(() -> new Info(getPlayer(), goal).open()));
        }

        @Override
        protected ItemStack render(CommunityGoal.Score entry) {
            int position = rows.indexOf(entry) + 1;
            return Items.head(entry.uuid(), entry.name())
                    .name(Lang.text("menus.leaderboards.entry.name", "position", position, "player", entry.name()))
                    .lore(Lang.lines("menus.community-goals.ranked-lore", "points", Numbers.grouped(entry.points())))
                    .build();
        }

        @Override
        protected void onClick(CommunityGoal.Score entry, InventoryClickEvent event) {
        }
    }
}
