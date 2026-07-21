package gg.drak.opendonut.serversettings;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class ServerSettingsGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      if (holder instanceof ServerSettingsHubGui hub) {
         event.setCancelled(true);
         String key = hub.getKeyAtSlot(rawSlot);
         if (key == null) {
            return;
         }
         if ("back".equals(key)) {
            player.closeInventory();
            return;
         }
         ServerSetting.Category category = hub.getCategoryAtSlot(rawSlot);
         if (category != null) {
            new ServerSettingsCategoryGui(player, category, 0).open();
         }
         return;
      }

      if (holder instanceof ServerSettingsCategoryGui categoryGui) {
         event.setCancelled(true);
         String key = categoryGui.getKeyAtSlot(rawSlot);
         if (key == null) {
            return;
         }
         switch (key) {
            case ServerSettingsCategoryGui.KEY_BACK -> new ServerSettingsHubGui(player).open();
            case ServerSettingsCategoryGui.KEY_PREV -> categoryGui.openPage(categoryGui.getPage() - 1);
            case ServerSettingsCategoryGui.KEY_NEXT -> categoryGui.openPage(categoryGui.getPage() + 1);
            default -> {
               ServerSetting setting = categoryGui.getSettingAtSlot(rawSlot);
               if (setting == null) {
                  return;
               }
               ServerSettingsService service = ServerSettingsService.getInstance();
               if (service == null) {
                  return;
               }
               boolean next = service.toggle(setting);
               player.sendMessage(LegacyColors.color(
                  "#38C1FC" + setting.displayName() + " #AAAAAAis now "
                     + (next ? "#00FC88ON" : "#FF5555OFF")
                     + "#AAAAAA."
               ));
               categoryGui.refresh();
            }
         }
      }
   }
}
