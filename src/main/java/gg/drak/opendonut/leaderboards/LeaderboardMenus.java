package gg.drak.opendonut.leaderboards;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.stats.StatsModule;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** The leaderboard menus: a hub of boards, and one board's ranking as player heads. */
public final class LeaderboardMenus {
    private static final int[] HUB_SLOTS = {10, 11, 12, 13, 14, 15, 16, 22};

    private LeaderboardMenus() {
    }

    public static void openHub(DonutSMPCore plugin, LeaderboardsModule module, Player player) {
        new Hub(plugin, module, player).open();
    }

    public static void openBoard(DonutSMPCore plugin, LeaderboardsModule module, Player player, Board board) {
        new Ranking(plugin, module, player, board).open();
    }

    private static final class Hub extends Menu {
        private final DonutSMPCore plugin;
        private final LeaderboardsModule module;

        Hub(DonutSMPCore plugin, LeaderboardsModule module, Player player) {
            super(player, "#FFD700ʟᴇᴀᴅᴇʀʙᴏᴀʀᴅѕ", 4);
            this.plugin = plugin;
            this.module = module;
        }

        @Override
        protected void draw() {
            Board[] boards = Board.values();
            for (int i = 0; i < boards.length && i < HUB_SLOTS.length; i++) {
                Board board = boards[i];
                List<StatsModule.Ranked> top = module.top(board);
                String leader = top.isEmpty() ? "&7Nobody yet" : "&f" + top.get(0).name() + " &7(" + board.format(top.get(0).value()) + ")";
                int rank = module.rank(board, getPlayer().getUniqueId());
                set(HUB_SLOTS[i], Items.of(board.icon()).name(board.title())
                        .lore("#AAAAAA#1: " + leader,
                                "#AAAAAAYour rank: &f" + (rank > 0 ? "#" + rank : "unranked"),
                                "", "#FFFFFFClick to view")
                        .hideAttributes().build(),
                        Click.of(() -> new Ranking(plugin, module, getPlayer(), board).open()));
            }
            fillEmpty(Items.blackPane());
        }
    }

    private static final class Ranking extends PagedMenu<StatsModule.Ranked> {
        private final DonutSMPCore plugin;
        private final LeaderboardsModule module;
        private final Board board;

        Ranking(DonutSMPCore plugin, LeaderboardsModule module, Player player, Board board) {
            super(player, board.title(), 6);
            this.plugin = plugin;
            this.module = module;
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
            border(Items.blackPane());
            if (entries().isEmpty()) {
                set(22, Items.of(Material.BARRIER).name("#FF5555Nobody here yet").build());
            }
            int rank = module.rank(board, getPlayer().getUniqueId());
            set(4, Items.head(getPlayer()).name("#00FC88ʏᴏᴜʀ ʀᴀɴᴋ")
                    .lore("#FFFFFF" + (rank > 0 ? "#" + rank : "Not in the top " + LeaderboardsModule.SIZE)).build());
            set(49, Items.back(), Click.of(() -> new Hub(plugin, module, getPlayer()).open()));
        }

        @Override
        protected ItemStack render(StatsModule.Ranked entry) {
            int position = entries().indexOf(entry) + 1;
            String name = entry.name() == null ? "?" : entry.name();
            return Items.head(entry.uuid(), name)
                    .name("#FFD700#" + position + " #FFFFFF" + name)
                    .lore("#AAAAAA" + gg.drak.opendonut.util.Text.strip(board.title()) + ": #00FC88" + board.format(entry.value()))
                    .build();
        }

        @Override
        protected void onClick(StatsModule.Ranked entry, InventoryClickEvent event) {
        }
    }
}
