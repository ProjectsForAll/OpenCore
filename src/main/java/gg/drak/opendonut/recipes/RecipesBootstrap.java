package gg.drak.opendonut.recipes;

import gg.drak.opendonut.DonutSMPCore;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class RecipesBootstrap {
   private static final String[] COMMANDS = {"recipes", "recipe"};
   private static boolean listenersRegistered;

   private RecipesBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.recipes-enabled")) {
         unregister(core);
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
      ensureInCommandMap(plugin, command);
   }

   private static void ensureInCommandMap(JavaPlugin plugin, PluginCommand command) {
      try {
         Field commandMapField = Bukkit.getServer().getClass().getDeclaredField("commandMap");
         commandMapField.setAccessible(true);
         CommandMap commandMap = (CommandMap) commandMapField.get(Bukkit.getServer());
         commandMap.register(plugin.getDescription().getName().toLowerCase(), command);
      } catch (ReflectiveOperationException exception) {
         plugin.getLogger().warning(
            "[Recipes] Failed to re-register /" + command.getName() + " in command map: " + exception.getMessage()
         );
      }
   }
}
