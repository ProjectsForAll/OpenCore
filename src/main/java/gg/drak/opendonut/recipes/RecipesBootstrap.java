package gg.drak.opendonut.recipes;

import gg.drak.opendonut.DonutSMPCore;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class RecipesBootstrap {
   private static final String[] COMMANDS = {"recipes", "recipe"};

   private RecipesBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.recipes-enabled")) {
         unregister(core);
         plugin.getLogger().info("[Recipes] Disabled via features.recipes-enabled.");
         return;
      }

      RecipesService service = new RecipesService();
      plugin.getServer().getPluginManager().registerEvents(new RecipesGuiListener(), plugin);

      // Vanilla recipes finish registering slightly after plugins enable — reload next tick.
      Bukkit.getScheduler().runTask(plugin, () -> {
         service.reload();
         plugin.getLogger().info("[Recipes] Loaded " + service.totalRecipes() + " server recipes.");
      });

      RecipesCommand command = new RecipesCommand();
      bind(plugin, "recipes", command, command);

      plugin.getLogger().info("[Recipes] Recipe browser initialized.");
   }

   private static void unregister(DonutSMPCore core) {
      if (core == null) {
         return;
      }
      try {
         Method method = DonutSMPCore.class.getDeclaredMethod("unregisterCommand", String[].class);
         method.setAccessible(true);
         method.invoke(core, (Object) COMMANDS);
      } catch (ReflectiveOperationException exception) {
         core.getLogger().warning("[Recipes] Failed to unregister commands: " + exception.getMessage());
      }
   }

   private static void bind(
      JavaPlugin plugin,
      String name,
      org.bukkit.command.CommandExecutor executor,
      org.bukkit.command.TabCompleter tabCompleter
   ) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("[Recipes] Command /" + name + " is missing from plugin.yml");
         return;
      }
      command.setExecutor(executor);
      if (tabCompleter != null) {
         command.setTabCompleter(tabCompleter);
      }
   }
}
