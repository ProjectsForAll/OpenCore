package gg.drak.opendonut.stream;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class StreamBootstrap {
   private StreamBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      StreamerRepository repository = new StreamerRepository();
      new StreamerService(repository);

      ImLiveCommand imLiveCommand = new ImLiveCommand();
      StreamerCommand streamerCommand = new StreamerCommand();
      bind(plugin, "imlive", imLiveCommand, imLiveCommand);
      bind(plugin, "streamer", streamerCommand, streamerCommand);

      plugin.getLogger().info("[Stream] Live announce + streamer list ready ("
         + StreamerService.getInstance().size() + " streamers).");
   }

   private static void bind(JavaPlugin plugin, String name, Object executor, Object completer) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("[Stream] Command /" + name + " is missing from plugin.yml");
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
