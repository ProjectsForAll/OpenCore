package gg.drak.opendonut.alias;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class AliasCommands {
   private AliasCommands() {
   }

   public static void register(JavaPlugin plugin) {
      AliasRepository repository = new AliasRepository();
      new AliasManager(plugin, repository);

      AliasEditorChatInput.register(plugin);
      AliasEditorChatGui.bindChatInput(AliasEditorChatInput.getInstance());

      AliasEditorCommand editorCommand = new AliasEditorCommand();
      bind(plugin, "aliaseditor", editorCommand, editorCommand);
   }

   private static void bind(JavaPlugin plugin, String name, Object handler, Object tabCompleter) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("Alias command /" + name + " is missing from plugin.yml");
         return;
      }

      if (handler instanceof org.bukkit.command.CommandExecutor executor) {
         command.setExecutor(executor);
      }
      if (tabCompleter instanceof org.bukkit.command.TabCompleter completer) {
         command.setTabCompleter(completer);
      }
   }
}
