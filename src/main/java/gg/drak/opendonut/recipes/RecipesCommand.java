package gg.drak.opendonut.recipes;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class RecipesCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.recipes";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can open the recipes menu."));
         return true;
      }

      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to view recipes."));
         return true;
      }

      if (RecipesService.getInstance() == null) {
         player.sendMessage(LegacyColors.color("#FF5555Recipes are currently disabled."));
         return true;
      }

      if (args.length >= 1 && args[0].equalsIgnoreCase("refresh")) {
         if (!player.hasPermission("donutsmpcore.recipes.refresh")) {
            player.sendMessage(LegacyColors.color("#FF5555You don't have permission to refresh recipes."));
            return true;
         }
         player.sendMessage(LegacyColors.color("#AAAAAARefreshing recipes..."));
         org.bukkit.Bukkit.getScheduler().runTaskAsynchronously(
            gg.drak.opendonut.DonutSMPCore.getInstance(),
            () -> {
               RecipesService.getInstance().reload();
               org.bukkit.Bukkit.getScheduler().runTask(
                  gg.drak.opendonut.DonutSMPCore.getInstance(),
                  () -> {
                     if (player.isOnline()) {
                        player.sendMessage(LegacyColors.color(
                           "#00FC88Loaded #FFFFFF" + RecipesService.getInstance().totalRecipes()
                              + " #00FC88recipes."
                        ));
                        new RecipesHubGui(player).open();
                     }
                  }
               );
            }
         );
         return true;
      }

      if (args.length >= 1) {
         RecipeWorkstation workstation = parseWorkstation(args[0]);
         if (workstation != null) {
            if (RecipesService.getInstance().count(workstation) <= 0) {
               player.sendMessage(LegacyColors.color(
                  "#FF5555No recipes loaded for #FFFFFF" + workstation.displayName() + "#FF5555."
               ));
               return true;
            }
            new RecipesListGui(player, workstation, 0).open();
            return true;
         }
      }

      new RecipesHubGui(player).open();
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1) {
         return Collections.emptyList();
      }
      List<String> options = new ArrayList<>();
      options.add("refresh");
      for (RecipeWorkstation workstation : RecipeWorkstation.values()) {
         options.add(workstation.name().toLowerCase(Locale.ROOT));
      }
      String prefix = args[0].toLowerCase(Locale.ROOT);
      List<String> matches = new ArrayList<>();
      for (String option : options) {
         if (option.startsWith(prefix)) {
            matches.add(option);
         }
      }
      return matches;
   }

   private static RecipeWorkstation parseWorkstation(String raw) {
      if (raw == null) {
         return null;
      }
      for (RecipeWorkstation workstation : RecipeWorkstation.values()) {
         if (workstation.name().equalsIgnoreCase(raw)
            || workstation.displayName().equalsIgnoreCase(raw)
            || workstation.displayName().replace(" ", "").equalsIgnoreCase(raw)) {
            return workstation;
         }
      }
      return null;
   }
}
