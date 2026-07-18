package gg.drak.opendonut.workbench;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class WorkbenchCommands {
   private WorkbenchCommands() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.workbenches-enabled")) {
         return;
      }

      bind(plugin, "workbench", new WorkbenchCommand());
      bind(plugin, "craft", new WorkbenchCommand(WorkbenchType.CRAFTING));
      bind(plugin, "anvil", new WorkbenchCommand(WorkbenchType.ANVIL));
      bind(plugin, "stonecutter", new WorkbenchCommand(WorkbenchType.STONECUTTER));
      bind(plugin, "smith", new WorkbenchCommand(WorkbenchType.SMITHING));
      bind(plugin, "grindstone", new WorkbenchCommand(WorkbenchType.GRINDSTONE));
      bind(plugin, "loom", new WorkbenchCommand(WorkbenchType.LOOM));
      bind(plugin, "cartography", new WorkbenchCommand(WorkbenchType.CARTOGRAPHY));
      bind(plugin, "enchanting", new WorkbenchCommand(WorkbenchType.ENCHANTING));
   }

   private static void bind(JavaPlugin plugin, String name, WorkbenchCommand handler) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("Workbench command /" + name + " is missing from plugin.yml");
         return;
      }
      command.setExecutor(handler);
      command.setTabCompleter(handler);
   }
}
