package gg.drak.opendonut.util;

import host.plas.bou.scheduling.TaskManager;
import lombok.experimental.UtilityClass;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

/**
 * Takes back a vanilla statistic the server is about to award, for deaths that should not
 * count toward the survival {@code kills} and {@code deaths} stats (FFA arenas, OpenDuels
 * matches). Vanilla awards {@link Statistic#DEATHS} and {@link Statistic#PLAYER_KILLS} after
 * the death event, so the gain is measured from now and removed a tick later.
 */
@UtilityClass
public class StatRollback {
    public static void takeBack(Player player, Statistic statistic) {
        if (player == null) {
            return;
        }
        int before = player.getStatistic(statistic);
        TaskManager.runTaskLater(player, () -> {
            if (!player.isOnline()) {
                return;
            }
            int gained = player.getStatistic(statistic) - before;
            if (gained > 0) {
                player.decrementStatistic(statistic, gained);
            }
        }, 1L);
    }
}
