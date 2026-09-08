package gg.drak.opendonut.cmi;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;
import gg.drak.opendonut.util.ChatText;
import skido.oOKoOoOK;

public final class CmiHomesGuiListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof CmiHomesGui gui)) {
         return;
      }

      event.setCancelled(true);
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      if (!player.hasPermission(CmiHomesCommand.PERMISSION)) {
         player.closeInventory();
         return;
      }

      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      CmiHome home = gui.getHomeAtSlot(rawSlot);
      if (home == null) {
         return;
      }

      var location = home.toLocation();
      if (location == null || location.getWorld() == null) {
         player.sendMessage(LegacyColors.color("#FF5555That home world is not loaded on this server."));
         return;
      }

      oOKoOoOK.getInstance().teleportAsync(player, location);
      player.sendMessage(LegacyColors.color(
         "#00FC88Teleported to #FFFFFF" + (home.isBedHome() ? "bed home" : home.name())
            + " #00FC88in #FFFFFF" + home.worldName()
            + " #00FC88(" + formatCoord(home.x()) + ", " + formatCoord(home.y()) + ", " + formatCoord(home.z()) + ")"
      ));
   }

   private static String formatCoord(double value) {
      if (Math.rint(value) == value) {
         return String.valueOf((long) value);
      }
      return String.format("%.2f", value);
   }
}
