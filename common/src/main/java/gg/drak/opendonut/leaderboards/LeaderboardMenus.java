package gg.drak.opendonut.leaderboards;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.stats.StatsModule;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** The leaderboard menus: a hub of boards, and one board's ranking as player heads. */
@UtilityClass
public class LeaderboardMenus {

    public static void openHub(Player player) {
        new Hub(player).open();
    }

    public static void openBoard(Player player, Board board) {
        new Ranking(player, board).open();
    }

    /**
     * Slots for {@code count} boards in the four-row hub: the first seven across the second
     * row, the rest centred on the third, spaced a slot apart when there are few enough.
     */
    private static int[] hubSlots(int count) {
        int[] slots = new int[Math.min(count, 14)];
        for (int i = 0; i < slots.length && i < 7; i++) {
            slots[i] = 10 + i;
        }
        int rest = slots.length - 7;
        if (rest > 0) {
            int step = rest <= 4 ? 2 : 1;
            int first = 22 - (rest - 1) * step / 2;
            for (int i = 0; i < rest; i++) {
                slots[7 + i] = first + i * step;
            }
        }
        return slots;
    }

    private static final class Hub extends Menu {
        private final OpenDonut plugin = OpenDonut.getInstance();
        private final LeaderboardsModule module = OpenDonut.getInstance().getLeaderboards();

        Hub(Player player) {
            super(player, Lang.text("menus.leaderboards.title"), 4);
        }

        @Override
        protected void draw() {
            List<Board> boards = module.boards();
            int[] slots = hubSlots(boards.size());
            for (int i = 0; i < boards.size() && i < slots.length; i++) {
                Board board = boards.get(i);
                List<StatsModule.Ranked> top = module.top(board);
                String leader = top.isEmpty() ? Lang.text("menus.leaderboards.nobody-yet")
                        : Lang.text("menus.leaderboards.leader", "player", top.get(0).name(), "value", board.format(top.get(0).value()));
                int rank = module.rank(board, getPlayer().getUniqueId());
                set(slots[i], Items.of(board.getIcon()).name(board.getTitle())
                        .lore(Lang.lines("menus.leaderboards.board-lore", "leader", leader,
                                "rank", rank > 0 ? Lang.text("menus.leaderboards.rank", "rank", rank) : Lang.text("menus.leaderboards.unranked")))
                        .hideAttributes().build(),
                        Click.of(() -> new Ranking(getPlayer(), board).open()));
            }
            fillEmpty(Items.blackPane());
        }
    }

    private static final class Ranking extends PagedMenu<StatsModule.Ranked> {
        private final OpenDonut plugin = OpenDonut.getInstance();
        private final LeaderboardsModule module = OpenDonut.getInstance().getLeaderboards();
        private final Board board;

        Ranking(Player player, Board board) {
            super(player, board.getTitle(), 6);
            this.board = board;
        }

        @Override
        protected List<StatsModule.Ranked> entries() {
            return module.top(board);
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            if (entries().isEmpty()) {
                set(22, Items.of(Material.BARRIER).name(Lang.text("menus.common.nobody-yet")).build());
            }
            int rank = module.rank(board, getPlayer().getUniqueId());
            set(4, Items.head(getPlayer()).name(Lang.text("menus.leaderboards.your-rank.name"))
                    .lore(Lang.lines("menus.leaderboards.your-rank.lore", "rank", rank > 0 ? Lang.text("menus.leaderboards.rank", "rank", rank)
                            : Lang.text("menus.leaderboards.not-top", "size", LeaderboardsModule.SIZE))).build());
            set(49, Items.back(), Click.of(() -> new Hub(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(StatsModule.Ranked entry) {
            int position = entries().indexOf(entry) + 1;
            String name = entry.name() == null ? "?" : entry.name();
            return Items.head(entry.uuid(), name)
                    .name(Lang.text("menus.leaderboards.entry.name", "position", position, "player", name))
                    .lore(Lang.lines("menus.leaderboards.entry.lore", "board", gg.drak.opendonut.util.Text.strip(board.getTitle()),
                            "value", board.format(entry.value())))
                    .build();
        }

        @Override
        protected void onClick(StatsModule.Ranked entry, InventoryClickEvent event) {
        }
    }
}
