package gg.drak.opendonut.integration;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerStatisticIncrementEvent;

/**
 * Keeps OpenDuels out of the vanilla statistics that survival features read: the
 * {@code kills} and {@code deaths} stats, and the mined, used, crafted and picked-up counts
 * collections and progression sync from. Arenas restore their blocks after every match, so
 * nothing gained while fighting, spectating or editing a kit counts. OpenDuels records duel
 * kills and deaths in its own stats.
 */
public final class OpenDuelsListener implements Listener {
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onStatistic(PlayerStatisticIncrementEvent event) {
        if (Integrations.inDuels(event.getPlayer())) {
            event.setCancelled(true);
        }
    }
}
