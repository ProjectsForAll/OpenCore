package gg.drak.opendonut.integration;

import gg.drak.opendonut.util.StatRollback;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Keeps OpenDuels matches out of the survival {@code kills} and {@code deaths} stats, which
 * read vanilla statistics. OpenDuels records duel kills and deaths in its own stats.
 */
public final class OpenDuelsListener implements Listener {
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        if (!Integrations.inDuelMatch(victim)) {
            return;
        }
        StatRollback.takeBack(victim, Statistic.DEATHS);
        StatRollback.takeBack(victim.getKiller(), Statistic.PLAYER_KILLS);
    }
}
