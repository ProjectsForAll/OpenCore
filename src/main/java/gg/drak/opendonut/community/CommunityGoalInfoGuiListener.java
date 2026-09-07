package gg.drak.opendonut.community;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class CommunityGoalInfoGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof CommunityGoalInfoGui gui) || !(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      event.setCancelled(true);
      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      String key = gui.getKeyAtSlot(rawSlot);
      if (key == null) {
         return;
      }
      switch (key) {
         case CommunityGoalInfoGui.KEY_PREV -> gui.openPage(gui.getPage() - 1);
         case CommunityGoalInfoGui.KEY_NEXT -> gui.openPage(gui.getPage() + 1);
         case CommunityGoalInfoGui.KEY_BACK -> player.closeInventory();
         default -> {
         }
      }
   }
}
