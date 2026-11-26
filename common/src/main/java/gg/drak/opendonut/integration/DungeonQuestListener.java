package gg.drak.opendonut.integration;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerToggleFlightEvent;

/**
 * Runners never fly, whichever plugin granted it: a dungeon is played on foot. Spectators
 * (out of lives) and creative players fly by game mode and are left alone. Staff flight is
 * taken away on the way in and given back on the way out by {@code StaffModule}.
 */
public final class DungeonQuestListener implements Listener {
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFly(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (!event.isFlying() || player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE
                || !Integrations.inDungeon(player)) {
            return;
        }
        event.setCancelled(true);
        player.setAllowFlight(false);
    }
}
