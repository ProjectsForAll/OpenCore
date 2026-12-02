package gg.drak.opencore.integration;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;

/**
 * Runners never fly, whichever plugin granted it: a dungeon is played on foot. Spectators
 * (out of lives, or watching a run) and creative players fly by game mode and are left alone.
 * Staff flight is taken away on the way in and given back on the way out by {@code StaffModule}.
 */
public final class OpenDungeonsListener implements Listener {
    /**
     * A cross-world teleport keeps the flight flags, so a player who was flying when their run
     * let them in is grounded on arrival rather than at their next attempt to fly.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (walks(player) && Integrations.inDungeon(player)) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFly(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (!event.isFlying() || !walks(player) || !Integrations.inDungeon(player)) {
            return;
        }
        event.setCancelled(true);
        player.setAllowFlight(false);
    }

    private static boolean walks(Player player) {
        return player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
    }
}
