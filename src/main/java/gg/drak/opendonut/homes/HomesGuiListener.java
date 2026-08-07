package gg.drak.opendonut.homes;

import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;
import skido.KKo0KKoOK;

public final class HomesGuiListener implements Listener {

   @EventHandler(ignoreCancelled = true)
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      if (holder instanceof HomesMainGui mainGui) {
         event.setCancelled(true);
         if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
         }
         handleMain(player, mainGui, event.getSlot(), event.getClick());
         return;
      }

      if (holder instanceof HomesAllGui allGui) {
         event.setCancelled(true);
         if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
         }
         handleAll(player, allGui, event.getSlot(), event.getClick());
         return;
      }

      if (holder instanceof HomesDeleteConfirmGui confirmGui) {
         event.setCancelled(true);
         if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
         }
         handleConfirm(player, confirmGui, confirmGui.getKeyAtSlot(event.getSlot()));
      }
   }

   private static void handleMain(Player player, HomesMainGui gui, int slot, ClickType click) {
      String key = gui.getKeyAtSlot(slot);
      if (key == null) {
         return;
      }

      if (HomesMainGui.KEY_ALL.equals(key)) {
         HomesAllGui.open(player, gui.homes(), 0);
         return;
      }

      if (key.startsWith(HomesMainGui.KEY_TELEPORT)) {
         int number = parseNumber(key, HomesMainGui.KEY_TELEPORT);
         teleport(player, gui.homes(), number);
         return;
      }

      if (key.startsWith(HomesMainGui.KEY_DELETE)) {
         int number = parseNumber(key, HomesMainGui.KEY_DELETE);
         KKo0KKoOK home = find(gui.homes(), number);
         if (home != null) {
            new HomesDeleteConfirmGui(player, home, false, 0).open();
         }
         return;
      }

      if (key.startsWith(HomesMainGui.KEY_SET)) {
         int number = parseNumber(key, HomesMainGui.KEY_SET);
         setHomeSlot(player, number);
      }
   }

   private static void handleAll(Player player, HomesAllGui gui, int slot, ClickType click) {
      String key = gui.getKeyAtSlot(slot);
      if (key == null) {
         return;
      }

      switch (key) {
         case HomesAllGui.KEY_BACK -> HomesMainGui.open(player);
         case HomesAllGui.KEY_PREV -> HomesAllGui.open(player, gui.homes(), gui.page() - 1);
         case HomesAllGui.KEY_NEXT -> HomesAllGui.open(player, gui.homes(), gui.page() + 1);
         default -> {
            if (!key.startsWith(HomesAllGui.KEY_TELEPORT)) {
               return;
            }
            int number = parseNumber(key, HomesAllGui.KEY_TELEPORT);
            if (click.isShiftClick()) {
               KKo0KKoOK home = find(gui.homes(), number);
               if (home != null) {
                  new HomesDeleteConfirmGui(player, home, true, gui.page()).open();
               }
            } else {
               teleport(player, gui.homes(), number);
            }
         }
      }
   }

   private static void handleConfirm(Player player, HomesDeleteConfirmGui gui, String key) {
      if (key == null) {
         return;
      }
      if (HomesDeleteConfirmGui.KEY_CANCEL.equals(key)) {
         if (gui.returnToAllGui()) {
            HomesSupport.getHomes(player.getUniqueId()).whenComplete((homes, error) ->
               HomesSupport.runOnPlayer(player, () ->
                  HomesAllGui.open(player, homes == null ? List.of() : homes, gui.allGuiPage())
               )
            );
         } else {
            HomesMainGui.open(player);
         }
         return;
      }
      if (!HomesDeleteConfirmGui.KEY_CONFIRM.equals(key)) {
         return;
      }

      int number = gui.homeNumber();
      HomesSupport.manager().deleteHome(player.getUniqueId(), number).whenComplete((deleted, error) ->
         HomesSupport.runOnPlayer(player, () -> {
            if (error != null || deleted == null || !deleted) {
               HomesSupport.send(player, "homes.delete-failed", "&cFailed to delete home!");
               HomesMainGui.open(player);
               return;
            }
            HomesSupport.send(
               player,
               "homes.deleted",
               "&7Home #37A2FF%number% &7deleted.",
               "%number%",
               Integer.toString(number)
            );
            if (gui.returnToAllGui()) {
               HomesSupport.getHomes(player.getUniqueId()).whenComplete((homes, loadError) ->
                  HomesSupport.runOnPlayer(player, () -> {
                     List<KKo0KKoOK> list = homes == null ? List.of() : homes;
                     if (list.size() > HomesSupport.MAIN_GUI_HOME_COUNT) {
                        HomesAllGui.open(player, list, gui.allGuiPage());
                     } else {
                        HomesMainGui.open(player);
                     }
                  })
               );
            } else {
               HomesMainGui.open(player);
            }
         })
      );
   }

   private static void teleport(Player player, List<KKo0KKoOK> homes, int number) {
      KKo0KKoOK home = find(homes, number);
      if (home == null) {
         HomesSupport.send(player, "homes.not-exist-name", "&cHome &f%name%&c does not exist!", "%name%", Integer.toString(number));
         return;
      }
      player.closeInventory();
      HomesSupport.manager().teleportToHome(player, home);
   }

   private static void setHomeSlot(Player player, int slot) {
      if (!HomesSupport.canSetMoreHomes(player, HomesSupport.manager().getHomesSync(player.getUniqueId()))) {
         HomesSupport.send(player, "homes.limit-reached", "&cYou reached home limits.");
         return;
      }
      player.closeInventory();
      HomesSupport.manager().setHome(player, slot).whenComplete((saved, error) -> HomesSupport.runOnPlayer(player, () -> {
         if (error != null || saved == null || !saved) {
            HomesSupport.send(player, "homes.set-failed", "&cFailed to save home!");
            return;
         }
         HomesSupport.send(
            player,
            "homes.set",
            "&7Home #37A2FF%number% &7set!",
            "%number%",
            Integer.toString(slot)
         );
         HomesMainGui.open(player);
      }));
   }

   private static KKo0KKoOK find(List<KKo0KKoOK> homes, int number) {
      if (homes == null) {
         return null;
      }
      for (KKo0KKoOK home : homes) {
         if (home.getNumber() == number) {
            return home;
         }
      }
      return null;
   }

   private static int parseNumber(String key, String prefix) {
      try {
         return Integer.parseInt(key.substring(prefix.length()));
      } catch (Exception ignored) {
         return -1;
      }
   }
}
