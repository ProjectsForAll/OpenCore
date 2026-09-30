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
    @Getter(AccessLevel.PACKAGE)
    private Holograms holograms;
    private RankRewards ranks;
    private MyScheduledTask task;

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
            if (plugin.getProgression() != null) {
                plugin.getProgression().snapshot(player);
            }
        }
        return plugin.getDatabase().supply(() -> {
            Map<Board, List<StatsModule.Ranked>> fresh = new EnumMap<>(Board.class);
            for (Board board : Board.values()) {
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
        if (board == Board.MONEY && plugin.getEconomy().rankable()) {
            List<StatsModule.Ranked> out = new ArrayList<>();
            for (BalanceStore.Entry entry : plugin.getEconomy().top(SIZE, 0)) {
                out.add(new StatsModule.Ranked(entry.uuid(), entry.name(), entry.balance()));
            }
            return out;
        }
        if (board == Board.SHARDS) {
            List<StatsModule.Ranked> out = new ArrayList<>();
            for (BalanceStore.Entry entry : plugin.getShards().getStore().top(SIZE, 0)) {
                out.add(new StatsModule.Ranked(entry.uuid(), entry.name(), entry.balance()));
            }
            return out;
        }
        if (board == Board.STARS) {
            return plugin.getProgression() == null ? List.of() : plugin.getProgression().top(null, SIZE);
        }
        return stats.top(board.getColumn(), SIZE);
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
