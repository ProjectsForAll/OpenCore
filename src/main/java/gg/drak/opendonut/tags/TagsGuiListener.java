package gg.drak.opendonut.tags;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;
import gg.drak.opendonut.util.ChatText;

public final class TagsGuiListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof TagsGui gui)) {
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

      TagManager manager = TagManager.getInstance();
      if (rawSlot == gui.getClearSlot()) {
         manager.clearActiveTag(player);
         player.sendMessage(LegacyColors.color("#00FC88Your chat tag has been cleared."));
         new TagsGui(player).open();
         return;
      }

      String tagId = gui.getTagAtSlot(rawSlot);
      if (tagId == null) {
         return;
      }

      if (manager.setActiveTag(player, tagId)) {
         String display = manager.getDisplay(tagId);
         player.sendMessage(LegacyColors.color("#00FC88Active tag set to " + LegacyColors.color(display == null ? tagId : display)));
         new TagsGui(player).open();
      } else {
         player.sendMessage(LegacyColors.color("#FF5555You no longer have access to that tag."));
      }
   }
}
