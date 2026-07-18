package gg.drak.opendonut.karma;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class KarmaToggleGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof KarmaToggleGui gui)) {
         return;
      }
      event.setCancelled(true);
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (event.getRawSlot() != KarmaToggleGui.TOGGLE_SLOT) {
         return;
      }

      KarmaService service = KarmaService.getInstance();
      if (service == null) {
         return;
      }

      boolean currentlyEnabled = gui.getMode() == KarmaToggleGui.Mode.WELCOME_BACK
         ? service.isAutoWb(gui.getTargetId())
         : service.isAutoGg(gui.getTargetId());
      boolean next = !currentlyEnabled;

      boolean ok = gui.getMode() == KarmaToggleGui.Mode.WELCOME_BACK
         ? service.setAutoWb(gui.getTargetId(), gui.getTargetName(), next)
         : service.setAutoGg(gui.getTargetId(), gui.getTargetName(), next);

      if (!ok) {
         player.sendMessage(LegacyColors.color("#FF5555Failed to update toggle."));
         return;
      }

      String label = gui.getMode() == KarmaToggleGui.Mode.WELCOME_BACK ? "Auto welcome back" : "Auto GG";
      player.sendMessage(LegacyColors.color(
         "#00FC88" + label + " is now " + (next ? "#00FC88ON" : "#FF5555OFF")
            + (player.getUniqueId().equals(gui.getTargetId()) ? "" : " #AAAAAAfor &f" + gui.getTargetName())
      ));
      gui.refresh();
   }
}
