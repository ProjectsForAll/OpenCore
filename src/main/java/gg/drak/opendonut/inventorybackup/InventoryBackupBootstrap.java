package gg.drak.opendonut.inventorybackup;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class InventoryBackupBootstrap {
   private InventoryBackupBootstrap() {
   }

   public static InventoryBackupService register(JavaPlugin plugin) {
      InventoryBackupService service = new InventoryBackupService(new InventoryBackupRepository());
      InventoryBackupCommand command = new InventoryBackupCommand(service);

      PluginCommand donutInvs = plugin.getCommand("donutinvs");
      if (donutInvs != null) {
         donutInvs.setExecutor(command);
         donutInvs.setTabCompleter(command);
      } else {
         plugin.getLogger().warning("[InventoryBackup] /donutinvs command is missing from plugin.yml");
      }

      plugin.getServer().getPluginManager().registerEvents(new InventoryRestoreGuiListener(service), plugin);

      if (!service.isEnabled()) {
         plugin.getLogger().info("[InventoryBackup] Disabled in config (snapshots and /donutinvs restore GUI still available when enabled).");
         return service;
      }

      plugin.getServer().getPluginManager().registerEvents(new InventoryBackupListener(service), plugin);
      plugin.getLogger().info("[InventoryBackup] Inventory and XP snapshot backup enabled.");
      return service;
   }
}
