package gg.drak.opendonut.alias;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class AliasEditorGuiListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof AliasEditorGui gui)) {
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

      if (gui.isListMode()) {
         if (rawSlot == 49) {
            return;
         }
         String aliasName = gui.getAliasNameAtSlot(rawSlot);
         if (aliasName == null) {
            return;
         }
         AliasManager manager = AliasManager.getInstance();
         if (manager == null) {
            return;
         }
         CustomAlias alias = manager.getAlias(aliasName);
         if (alias != null) {
            new AliasEditorGui(player, alias).openCommands();
         }
         return;
      }

      if (rawSlot == 49) {
         new AliasEditorGui(player).openList();
      }
   }
}
