package gg.drak.opendonut.tags;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class TagCommands {
   private TagCommands() {
   }

   public static void register(JavaPlugin plugin) {
      TagRepository repository = new TagRepository();
      new TagManager(repository);

      plugin.getServer().getPluginManager().registerEvents(new TagsGuiListener(), plugin);
      plugin.getServer().getPluginManager().registerEvents(new TagPlayerListener(), plugin);

      for (Player online : Bukkit.getOnlinePlayers()) {
         TagManager.getInstance().loadPlayer(online.getUniqueId());
      }

      TagCommand tagCommand = new TagCommand();
      bind(plugin, "tag", tagCommand, tagCommand);

      TagsGuiCommand tagsGuiCommand = new TagsGuiCommand();
      bind(plugin, "tags", tagsGuiCommand, tagsGuiCommand);

      plugin.getLogger().info("[Tags] Chat tags system initialized.");
   }

   private static void bind(JavaPlugin plugin, String name, Object executor, Object completer) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("Tag command /" + name + " is missing from plugin.yml");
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
