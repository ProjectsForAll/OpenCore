package gg.drak.opendonut.staff;

import gg.drak.opendonut.staff.invsee.InvSeeCommand;
import gg.drak.opendonut.staff.invsee.InvSeeGuiListener;
import gg.drak.opendonut.staff.offline.StaffOfflineService;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class StaffCommands {
   private StaffCommands() {
   }

   public static void register(JavaPlugin plugin) {
      new StaffOfflineService(plugin);

      GodCommand godCommand = new GodCommand();
      InvSeeGuiListener invSeeListener = new InvSeeGuiListener(plugin);
      plugin.getServer().getPluginManager().registerEvents(new PlayerFreezeListener(), plugin);
      plugin.getServer().getPluginManager().registerEvents(godCommand, plugin);
      plugin.getServer().getPluginManager().registerEvents(invSeeListener, plugin);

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
      bind(plugin, "tpo", new TpCommand());
      bind(plugin, "tpohere", new TeleportStaffCommand(true));
      bind(plugin, "tpopos", new TeleportStaffCommand(false));
      bind(plugin, "i", new ItemCommand());
      bind(plugin, "freeze", new FreezeCommand());
      bind(plugin, "jump", new JumpCommand());
      bind(plugin, "top", new TopCommand());
      bind(plugin, "down", new DownCommand());
      bind(plugin, "upper", new UpperCommand());
      bind(plugin, "air", new AirCommand());
      bind(plugin, "invsee", new InvSeeCommand());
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
