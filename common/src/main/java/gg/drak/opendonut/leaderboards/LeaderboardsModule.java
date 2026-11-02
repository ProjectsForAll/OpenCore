package gg.drak.opendonut.leaderboards;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.stats.StatsModule;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import lombok.AccessLevel;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Leaderboards: a cache of the top players for each {@link Board}, refreshed every
 * three minutes (and on demand) from the stats snapshots, with menus, holograms and
 * LuckPerms rank rewards built on it.
 */
public final class LeaderboardsModule implements Module {
    public static final int SIZE = 100;
    private static final long REFRESH_TICKS = 20L * 180;

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final StatsModule stats = OpenDonut.getInstance().getStats();
    private final Map<Board, List<StatsModule.Ranked>> cache = new EnumMap<>(Board.class);
    private final Map<Board, Source> sources = new ConcurrentHashMap<>();
    @Getter(AccessLevel.PACKAGE)
    private Holograms holograms;
    private RankRewards ranks;
    private MyScheduledTask task;

    /** Ranks an external {@link Board} for the feature that owns its data. */
    public interface Source {
        /** Writes the online player's current figure, before a refresh reads the board. */
        default void snapshot(Player player) {
        }

        /** The top {@code size} players. Runs on the database thread. */
        List<StatsModule.Ranked> top(int size);

        /** How one of the board's values reads. */
        String format(double value);
    }

    /** Makes the external {@code board} available, ranked by {@code source}, and refreshes the boards. */
    public void addSource(Board board, Source source) {
        sources.put(board, source);
        refresh();
    }

    Source source(Board board) {
        return sources.get(board);
    }

    /**
     * The boards players can see: every built-in board whose currency module runs, plus each
     * external one that has a source.
     */
    public List<Board> boards() {
        List<Board> out = new ArrayList<>();
        for (Board board : Board.values()) {
            if (visible(board)) {
                out.add(board);
            }
        }
        return out;
    }

    /** The visible board called {@code id}, or null. */
    public Board board(String id) {
        Board board = Board.byId(id);
        return board != null && visible(board) ? board : null;
    }

    private boolean visible(Board board) {
        if (board.isExternal()) {
            return sources.containsKey(board);
        }
        return switch (board) {
            case GEMS -> plugin.getGems() != null;
            case CREDITS -> plugin.getCredits() != null;
            default -> true;
        };
    }

    @Override
    public void enable() {
        refresh();
        task = TaskManager.runTaskTimer(this::refresh, REFRESH_TICKS, REFRESH_TICKS);
        holograms = new Holograms();
        holograms.enable();
        ranks = new RankRewards();
        ranks.enable();
        new LeaderboardsCommand();
        new LeaderboardCommand();
    }

    @Override
    public void disable() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (holograms != null) {
            holograms.disable();
        }
    }

    @Override
    public void reload() {
        holograms.reload();
        ranks.reload();
    }

    /** Re-reads every board, after writing online players' current figures. */
    public CompletableFuture<Void> refresh() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            stats.snapshot(player);
            for (Source source : sources.values()) {
                source.snapshot(player);
            }
        }
        List<Board> boards = boards();
        return plugin.getDatabase().supply(() -> {
            Map<Board, List<StatsModule.Ranked>> fresh = new EnumMap<>(Board.class);
            for (Board board : boards) {
                fresh.put(board, load(board));
            }
            return fresh;
        }).thenAccept(fresh -> {
            synchronized (cache) {
                fresh.forEach((board, rows) -> {
                    // An empty result is more likely a hiccup than an empty server; keep the last good board.
                    if (!rows.isEmpty() || !cache.containsKey(board)) {
                        cache.put(board, rows);
                    }
                });
            }
        });
    }

    private List<StatsModule.Ranked> load(Board board) {
        if (board == Board.MONEY && plugin.getEconomy() != null && plugin.getEconomy().rankable()) {
            List<StatsModule.Ranked> out = new ArrayList<>();
            for (BalanceStore.Entry entry : plugin.getEconomy().top(SIZE, 0)) {
                out.add(new StatsModule.Ranked(entry.uuid(), entry.name(), entry.balance()));
            }
            return out;
        }
        if (board == Board.SHARDS && plugin.getShards() != null) {
            return ranked(plugin.getShards().getStore());
        }
        if (board == Board.GEMS || board == Board.CREDITS) {
            // These balances live only in their own stores; the stats table has no column for them.
            BalanceStore store = board == Board.GEMS
                    ? (plugin.getGems() == null ? null : plugin.getGems().getStore())
                    : (plugin.getCredits() == null ? null : plugin.getCredits().getStore());
            return store == null ? List.of() : ranked(store);
        }
        Source source = sources.get(board);
        if (source != null) {
            return source.top(SIZE);
        }
        return stats.top(board.getColumn(), SIZE);
    }

    private static List<StatsModule.Ranked> ranked(BalanceStore store) {
        List<StatsModule.Ranked> out = new ArrayList<>();
        for (BalanceStore.Entry entry : store.top(SIZE, 0)) {
            out.add(new StatsModule.Ranked(entry.uuid(), entry.name(), entry.balance()));
        }
        return out;
    }

    public List<StatsModule.Ranked> top(Board board) {
        synchronized (cache) {
            return cache.getOrDefault(board, List.of());
        }
    }

    /** 1-based position of the player on the board, or -1 when they are not in the top {@link #SIZE}. */
    public int rank(Board board, UUID uuid) {
        List<StatsModule.Ranked> rows = top(board);
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).uuid().equals(uuid)) {
                return i + 1;
            }
        }
        return -1;
    }
}
