package gg.drak.opendonut.alias;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.command.SimpleCommandMap;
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

   public void unregisterFromMap(CommandMap commandMap) {
      if (commandMap == null) {
         return;
      }

      if (this.unregister(commandMap)) {
         return;
      }

      this.unregisterViaReflection(commandMap);
   }

   private void unregisterViaReflection(CommandMap commandMap) {
      try {
         Field field = SimpleCommandMap.class.getDeclaredField("knownCommands");
         field.setAccessible(true);
         @SuppressWarnings("unchecked")
         Map<String, Command> knownCommands = (Map<String, Command>) field.get(commandMap);
         knownCommands.entrySet().removeIf(entry -> entry.getValue() == this);
      } catch (ReflectiveOperationException exception) {
         this.plugin.getLogger().warning("[Aliases] Failed to unregister /" + this.getName() + ": " + exception.getMessage());
      }
   }
}
