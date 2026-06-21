package gg.drak.opendonut.alias;

import gg.drak.opendonut.util.LegacyColors;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class AliasManager {
   private static AliasManager instance;

   private final JavaPlugin plugin;
   private final AliasRepository repository;
   private final Map<String, CustomAlias> aliases = new LinkedHashMap<>();
   private final Map<String, AliasDynamicCommand> registeredCommands = new LinkedHashMap<>();

   public AliasManager(JavaPlugin plugin, AliasRepository repository) {
      this.plugin = plugin;
      this.repository = repository;
      instance = this;
      this.reloadFromDatabase();
   }

   public static AliasManager getInstance() {
      return instance;
   }

   public void reloadFromDatabase() {
      this.unregisterAll();
      this.aliases.clear();
      this.aliases.putAll(this.repository.loadAll());
      for (CustomAlias alias : this.aliases.values()) {
         this.registerAlias(alias);
      }
   }

   public Map<String, CustomAlias> getAliases() {
      return Collections.unmodifiableMap(this.aliases);
   }

   public CustomAlias getAlias(String name) {
      return this.aliases.get(name.toLowerCase(Locale.ROOT));
   }

   public boolean saveAlias(CustomAlias alias) {
      if (!this.repository.saveAlias(alias)) {
         return false;
      }
      this.unregisterAlias(alias.name());
      this.aliases.put(alias.name().toLowerCase(Locale.ROOT), alias);
      this.registerAlias(alias);
      return true;
   }

   public boolean deleteAlias(String name) {
      String key = name.toLowerCase(Locale.ROOT);
      if (!this.repository.deleteAlias(key)) {
         return false;
      }
      this.unregisterAlias(key);
      this.aliases.remove(key);
      return true;
   }

   public boolean executeAlias(String aliasName, CommandSender sender, String label, String[] args) {
      CustomAlias alias = this.getAlias(aliasName);
      if (alias == null) {
         return false;
      }

      if (alias.permission() != null && !alias.permission().isBlank() && !sender.hasPermission(alias.permission())) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }

      Player contextPlayer = sender instanceof Player player ? player : null;
      List<String> lines = alias.resolveBranchCommands(args);
      if (lines.isEmpty()) {
         sender.sendMessage(LegacyColors.color("#FF5555This alias has no commands configured."));
         return true;
      }

      SpecializedCommandEngine.executeLines(lines, sender, contextPlayer, args, alias.name(), alias.name());
      return true;
   }

   private void registerAlias(CustomAlias alias) {
      AliasDynamicCommand command = new AliasDynamicCommand(alias.name(), this, this.plugin);
      CommandMap commandMap = resolveCommandMap();
      if (commandMap == null) {
         this.plugin.getLogger().warning("[Aliases] Could not access command map for /" + alias.name());
         return;
      }
      commandMap.register(this.plugin.getName().toLowerCase(Locale.ROOT), command);
      this.registeredCommands.put(alias.name().toLowerCase(Locale.ROOT), command);
   }

   private void unregisterAlias(String aliasName) {
      AliasDynamicCommand command = this.registeredCommands.remove(aliasName.toLowerCase(Locale.ROOT));
      if (command == null) {
         return;
      }
      command.unregisterFromMap(resolveCommandMap());
   }

   private void unregisterAll() {
      CommandMap commandMap = resolveCommandMap();
      for (String aliasName : new ArrayList<>(this.registeredCommands.keySet())) {
         AliasDynamicCommand command = this.registeredCommands.remove(aliasName);
         if (command != null) {
            command.unregisterFromMap(commandMap);
         }
      }
   }

   private CommandMap resolveCommandMap() {
      try {
         Field field = Bukkit.getServer().getClass().getDeclaredField("commandMap");
         field.setAccessible(true);
         return (CommandMap) field.get(Bukkit.getServer());
      } catch (ReflectiveOperationException exception) {
         this.plugin.getLogger().warning("[Aliases] Failed to access command map: " + exception.getMessage());
         return null;
      }
   }
}
