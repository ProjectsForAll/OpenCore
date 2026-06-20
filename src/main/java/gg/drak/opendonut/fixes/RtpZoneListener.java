package gg.drak.opendonut.fixes;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import skido.o0o0KKoOoOK;
import skido.oOo0Ko0oOK;

/**
 * Replaces the bundled RTP zone move listener to avoid NPEs when zone corners
 * have no world (e.g. during cross-world teleports on region-threaded servers).
 */
public final class RtpZoneListener implements Listener {
   private final oOo0Ko0oOK wandDelegate = new oOo0Ko0oOK();

   @EventHandler
   public void onWandUse(PlayerInteractEvent event) {
      wandDelegate.onWandUse(event);
   }

   @EventHandler
   public void onMove(PlayerMoveEvent event) {
      Location to = event.getTo();
      if (to == null) {
         return;
      }

      o0o0KKoOoOK manager = o0o0KKoOoOK.getInstance();
      boolean nowInside = isInsideZoneSafely(manager, to);
      Location from = event.getFrom();
      boolean wasInside = from != null && isInsideZoneSafely(manager, from);

      Player player = event.getPlayer();
      if (!wasInside && nowInside) {
         manager.playerEnteredZone(player);
      } else if (wasInside && !nowInside) {
         manager.playerLeftZone(player);
      }
   }

   static boolean isInsideZoneSafely(o0o0KKoOoOK manager, Location location) {
      if (!manager.isEnabled() || !manager.hasZone() || location == null || location.getWorld() == null) {
         return false;
      }

      Location pos1 = manager.getPos1();
      Location pos2 = manager.getPos2();
      if (pos1 == null || pos2 == null || pos1.getWorld() == null || pos2.getWorld() == null) {
         return false;
      }
      if (!pos1.getWorld().equals(location.getWorld())) {
         return false;
      }

      double minX = Math.min(pos1.getX(), pos2.getX());
      double maxX = Math.max(pos1.getX(), pos2.getX());
      double minY = Math.min(pos1.getY(), pos2.getY());
      double maxY = Math.max(pos1.getY(), pos2.getY());
      double minZ = Math.min(pos1.getZ(), pos2.getZ());
      double maxZ = Math.max(pos1.getZ(), pos2.getZ());

      double x = location.getX();
      double y = location.getY();
      double z = location.getZ();
      return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
   }
}
