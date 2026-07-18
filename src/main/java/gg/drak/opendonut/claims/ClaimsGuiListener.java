package gg.drak.opendonut.claims;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class ClaimsGuiListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof ClaimsGui gui)) {
         return;
      }

      event.setCancelled(true);
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      if (rawSlot == gui.getCloseSlot()) {
         player.closeInventory();
         return;
      }

      String key = gui.getKeyAtSlot(rawSlot);
      if (key == null) {
         return;
      }

      switch (key) {
         case ClaimsGui.KEY_CLAIMS -> player.sendMessage(
            LegacyColors.color("#38C1FCUse #FFFFFF/claim#38C1FC and #FFFFFF/unclaim#38C1FC to manage chunks.")
         );
         case ClaimsGui.KEY_LEVEL -> player.sendMessage(
            LegacyColors.color("#38C1FCLand level increases with member progression and collections.")
         );
         case ClaimsGui.KEY_MEMBERS -> player.sendMessage(
            LegacyColors.color("#38C1FCManage team members with #FFFFFF/team#38C1FC commands.")
         );
         case ClaimsGui.KEY_ROLES -> player.sendMessage(
            LegacyColors.color("#38C1FCUse #FFFFFF/lands role list#38C1FC to view roles.")
         );
         case ClaimsGui.KEY_BANK -> player.sendMessage(
            LegacyColors.color("#38C1FCBank features coming soon.")
         );
         default -> {
         }
      }
   }
}
