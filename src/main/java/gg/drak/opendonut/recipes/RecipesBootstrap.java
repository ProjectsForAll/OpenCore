package gg.drak.opendonut.recipes;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.commands.CommandSupport;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class RecipesBootstrap {
   private static final String[] COMMANDS = {"recipes"};
   private static boolean listenersRegistered;

   private RecipesBootstrap() {
   }

   public static void resetForPluginReload() {
      listenersRegistered = false;
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.recipes-enabled")) {
         CommandSupport.bindDisabled(plugin, COMMANDS);
         plugin.getLogger().info("[Recipes] Disabled via features.recipes-enabled.");
         return;
      }

      RecipesService service = RecipesService.getInstance();
      if (!listenersRegistered || service == null) {
         service = new RecipesService();
         plugin.getServer().getPluginManager().registerEvents(new RecipesGuiListener(), plugin);
         listenersRegistered = true;
         Bukkit.getScheduler().runTask(plugin, () -> {
            RecipesService current = RecipesService.getInstance();
            if (current != null) {
               current.reload();
               plugin.getLogger().info("[Recipes] Loaded " + current.totalRecipes() + " server recipes.");
            }
         });
      } else {
         service.reload();
      }

      RecipesCommand command = new RecipesCommand();
      CommandSupport.bind(plugin, "recipes", command, command);

      plugin.getLogger().info("[Recipes] Recipe browser initialized.");
   }
}
