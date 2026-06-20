package gg.drak.opendonut.staff;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class StaffCommands {
   private StaffCommands() {
   }

   public static void register(JavaPlugin plugin) {
      GodCommand godCommand = new GodCommand();
      plugin.getServer().getPluginManager().registerEvents(new PlayerFreezeListener(), plugin);
      plugin.getServer().getPluginManager().registerEvents(godCommand, plugin);

      bind(plugin, "heal", new HealFeedCommand(true));
      bind(plugin, "feed", new HealFeedCommand(false));
      bind(plugin, "fly", new FlyCommand());
      bind(plugin, "flyspeed", new FlyspeedCommand());
      bind(plugin, "god", godCommand);
      bind(plugin, "gmc", GamemodeCommand.forLabel("gmc"));
      bind(plugin, "gma", GamemodeCommand.forLabel("gma"));
      bind(plugin, "gmsp", GamemodeCommand.forLabel("gmsp"));
      bind(plugin, "gms", GamemodeCommand.forLabel("gms"));
      bind(plugin, "tp", new TpCommand());
      bind(plugin, "tphere", new TeleportStaffCommand(true));
      bind(plugin, "tppos", new TeleportStaffCommand(false));
      bind(plugin, "i", new ItemCommand());
      bind(plugin, "freeze", new FreezeCommand());
      bind(plugin, "jump", new JumpCommand());
   }

   private static void bind(JavaPlugin plugin, String name, Object handler) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("Staff command /" + name + " is missing from plugin.yml");
         return;
      }

      if (handler instanceof org.bukkit.command.CommandExecutor executor) {
         command.setExecutor(executor);
      }
      if (handler instanceof org.bukkit.command.TabCompleter completer) {
         command.setTabCompleter(completer);
      }
   }
}
