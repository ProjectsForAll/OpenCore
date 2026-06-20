package gg.drak.opendonut.alias;

import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.plugin.Plugin;

public final class AliasDynamicCommand extends Command implements PluginIdentifiableCommand {
   private final AliasManager manager;
   private final Plugin plugin;

   AliasDynamicCommand(String name, AliasManager manager, Plugin plugin) {
      super(name);
      this.manager = manager;
      this.plugin = plugin;
   }

   @Override
   public boolean execute(CommandSender sender, String commandLabel, String[] args) {
      return this.manager.executeAlias(this.getName(), sender, commandLabel, args);
   }

   @Override
   public List<String> tabComplete(CommandSender sender, String alias, String[] args) throws IllegalArgumentException {
      CustomAlias customAlias = this.manager.getAlias(this.getName());
      return AliasTabCompleter.complete(customAlias, sender, args);
   }

   @Override
   public Plugin getPlugin() {
      return this.plugin;
   }

   public void unregisterFromMap(org.bukkit.command.CommandMap commandMap) {
      if (commandMap == null) {
         return;
      }
      commandMap.getKnownCommands().entrySet().removeIf(entry -> entry.getValue() == this);
   }
}
