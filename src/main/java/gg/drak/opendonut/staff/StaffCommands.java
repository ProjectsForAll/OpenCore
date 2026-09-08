package gg.drak.opendonut.staff;

import gg.drak.opendonut.commands.CommandSupport;
import gg.drak.opendonut.staff.invsee.InvSeeCommand;
import gg.drak.opendonut.staff.invsee.InvSeeGuiListener;
import gg.drak.opendonut.staff.offline.EnderChestSyncService;
import gg.drak.opendonut.staff.offline.StaffInventorySyncService;
import gg.drak.opendonut.staff.offline.StaffOfflineService;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import skido.KKKoOoOK;

public final class StaffCommands {
   private StaffCommands() {
   }

   public static void register(JavaPlugin plugin) {
      new StaffOfflineService(plugin);
      new StaffInventorySyncService(plugin);
      new EnderChestSyncService(plugin);

      GodCommand godCommand = new GodCommand();
      InvSeeGuiListener invSeeListener = new InvSeeGuiListener(plugin);
      plugin.getServer().getPluginManager().registerEvents(new PlayerFreezeListener(), plugin);
      plugin.getServer().getPluginManager().registerEvents(godCommand, plugin);
      plugin.getServer().getPluginManager().registerEvents(invSeeListener, plugin);

      bind(plugin, "heal", new HealFeedCommand(true));
      bind(plugin, "feed", new HealFeedCommand(false));
      bind(plugin, "extinguish", new ExtinguishCommand());
      bind(plugin, "hat", new HatCommand());
      bind(plugin, "head", new HeadCommand());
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
      bind(plugin, "upper", new UpperCommand(), List.of("up"));
      bind(plugin, "air", new AirCommand());
      bind(plugin, "invsee", new InvSeeCommand());
      bind(plugin, "sudo", new SudoCommand());
      bind(plugin, "broadcast", new BroadcastCommand(), List.of("bc", "bcast"));
      bind(plugin, "near", new NearCommand());
   }

   private static void bind(JavaPlugin plugin, String name, Object handler) {
      bind(plugin, name, handler, List.of());
   }

   private static void bind(JavaPlugin plugin, String name, Object handler, List<String> aliases) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         command = createAndRegister(plugin, name, aliases);
      }
      if (command == null) {
         // Last resort: dynamic registrar used by legacy Donut commands.
         try {
            if (handler instanceof CommandExecutor executor && handler instanceof TabCompleter tabCompleter) {
               KKKoOoOK.getInstance().registerCommand(name, executor, tabCompleter);
            } else if (handler instanceof CommandExecutor executor) {
               KKKoOoOK.getInstance().registerCommand(name, executor);
            }
            plugin.getLogger().info("[Staff] Registered /" + name + " via KKKoOoOK fallback.");
            return;
         } catch (Throwable exception) {
            plugin.getLogger().warning(
               "[Staff] Command /" + name + " is missing from plugin.yml and could not be registered: "
                  + exception.getMessage()
            );
            return;
         }
      }

      if (handler instanceof CommandExecutor executor) {
         command.setExecutor(executor);
      }
      if (handler instanceof TabCompleter completer) {
         command.setTabCompleter(completer);
      }
      if (aliases != null && !aliases.isEmpty()) {
         command.setAliases(aliases);
      }
      // Keep staff commands resolvable in the live command map (including after
      // other plugins claim the same label, and for dynamically created commands).
      CommandSupport.ensureInCommandMap(plugin, command);
   }

   private static PluginCommand createAndRegister(JavaPlugin plugin, String name, List<String> aliases) {
      try {
         Constructor<PluginCommand> constructor = PluginCommand.class.getDeclaredConstructor(String.class, Plugin.class);
         constructor.setAccessible(true);
         PluginCommand command = constructor.newInstance(name, plugin);
         if (aliases != null && !aliases.isEmpty()) {
            command.setAliases(aliases);
         }

         Field commandMapField = Bukkit.getServer().getClass().getDeclaredField("commandMap");
         commandMapField.setAccessible(true);
         CommandMap commandMap = (CommandMap) commandMapField.get(Bukkit.getServer());
         commandMap.register(plugin.getDescription().getName().toLowerCase(), command);

         plugin.getLogger().info("[Staff] Dynamically registered missing command /" + name + ".");
         return command;
      } catch (ReflectiveOperationException exception) {
         plugin.getLogger().warning("[Staff] Failed to dynamically register /" + name + ": " + exception.getMessage());
         return null;
      }
   }
}
