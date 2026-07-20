package gg.drak.opendonut.recipes;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class RecipesGuiListener implements Listener {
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

      if (holder instanceof RecipesHubGui hub) {
         event.setCancelled(true);
         String key = hub.getKeyAtSlot(rawSlot);
         if (key == null) {
            return;
         }
         if ("back".equals(key)) {
            player.closeInventory();
            return;
         }
         if (RecipesHubGui.KEY_REFRESH.equals(key)) {
            player.sendMessage(LegacyColors.color("#AAAAAARefreshing recipes..."));
            Bukkit.getScheduler().runTaskAsynchronously(DonutSMPCore.getInstance(), () -> {
               RecipesService.getInstance().reload();
               Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () -> {
                  if (player.isOnline()) {
                     new RecipesHubGui(player).open();
                     player.sendMessage(LegacyColors.color(
                        "#00FC88Loaded #FFFFFF" + RecipesService.getInstance().totalRecipes()
                           + " #00FC88recipes."
                     ));
                  }
               });
            });
            return;
         }
         RecipeWorkstation workstation = hub.getWorkstationAtSlot(rawSlot);
         if (workstation != null && RecipesService.getInstance().count(workstation) > 0) {
            new RecipesListGui(player, workstation, 0).open();
         }
         return;
      }

      if (holder instanceof RecipesListGui listGui) {
         event.setCancelled(true);
         String key = listGui.getKeyAtSlot(rawSlot);
         if (key == null) {
            return;
         }
         switch (key) {
            case RecipesListGui.KEY_BACK -> new RecipesHubGui(player).open();
            case RecipesListGui.KEY_PREV -> listGui.openPage(listGui.getPage() - 1);
            case RecipesListGui.KEY_NEXT -> listGui.openPage(listGui.getPage() + 1);
            default -> {
               String recipeId = listGui.getRecipeIdAtSlot(rawSlot);
               if (recipeId == null) {
                  return;
               }
               RecipeEntry entry = RecipesService.getInstance().getById(recipeId);
               if (entry != null) {
                  new RecipeDetailGui(player, entry, listGui.getPage()).open();
               }
            }
         }
         return;
      }

      if (holder instanceof RecipeDetailGui detailGui) {
         event.setCancelled(true);
         if (RecipeDetailGui.KEY_BACK.equals(detailGui.getKeyAtSlot(rawSlot))) {
            new RecipesListGui(player, detailGui.getEntry().workstation(), detailGui.getListPage()).open();
         }
      }
   }
}
