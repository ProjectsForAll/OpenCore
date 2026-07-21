package gg.drak.opendonut.playtime;

import gg.drak.opendonut.leaderboards.gui.LeaderboardGuiBootstrap;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlaytimeBootstrap {
   private PlaytimeBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      LeaderboardGuiBootstrap.ensureRegistered(plugin);
      plugin.getServer().getPluginManager().registerEvents(new PlaytimeGuiListener(), plugin);

      PlaytimeCommand playtimeCommand = new PlaytimeCommand();
      bind(plugin, "playtime", playtimeCommand, playtimeCommand);
      bind(plugin, "playtimetop", new PlaytimeTopCommand(), null);

      plugin.getLogger().info("[Playtime] /playtime and /playtimetop GUIs ready.");
   }

   private static void bind(JavaPlugin plugin, String name, Object executor, Object completer) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("[Playtime] Command /" + name + " is missing from plugin.yml");
         return;
      }
      if (executor instanceof org.bukkit.command.CommandExecutor commandExecutor) {
         command.setExecutor(commandExecutor);
      }
      if (completer instanceof org.bukkit.command.TabCompleter tabCompleter) {
         command.setTabCompleter(tabCompleter);
      }
   }
}
