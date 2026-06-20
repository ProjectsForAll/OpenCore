package gg.drak.opendonut.inventorybackup;

import gg.drak.opendonut.DonutSMPCore;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class InventoryBackupConfig {
   private static final String ROOT = "inventory-backup.";

   private final boolean enabled;
   private final Set<String> worldWhitelist;
   private final Set<String> worldBlacklist;
   private final int maxSnapshotsPerPlayer;
   private final boolean saveOnJoin;
   private final boolean saveOnLeave;
   private final boolean saveOnContainerOpen;
   private final boolean saveOnContainerClose;
   private final boolean saveOnTeleport;
   private final boolean saveOnDeath;

   private InventoryBackupConfig(
      boolean enabled,
      Set<String> worldWhitelist,
      Set<String> worldBlacklist,
      int maxSnapshotsPerPlayer,
      boolean saveOnJoin,
      boolean saveOnLeave,
      boolean saveOnContainerOpen,
      boolean saveOnContainerClose,
      boolean saveOnTeleport,
      boolean saveOnDeath
   ) {
      this.enabled = enabled;
      this.worldWhitelist = worldWhitelist;
      this.worldBlacklist = worldBlacklist;
      this.maxSnapshotsPerPlayer = maxSnapshotsPerPlayer;
      this.saveOnJoin = saveOnJoin;
      this.saveOnLeave = saveOnLeave;
      this.saveOnContainerOpen = saveOnContainerOpen;
      this.saveOnContainerClose = saveOnContainerClose;
      this.saveOnTeleport = saveOnTeleport;
      this.saveOnDeath = saveOnDeath;
   }

   public static InventoryBackupConfig load() {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      return new InventoryBackupConfig(
         plugin.getConfig().getBoolean(ROOT + "enabled", false),
         toLowerSet(plugin.getConfig().getStringList(ROOT + "world-whitelist")),
         toLowerSet(plugin.getConfig().getStringList(ROOT + "world-blacklist")),
         plugin.getConfig().getInt(ROOT + "max-snapshots-per-player", 100),
         plugin.getConfig().getBoolean(ROOT + "save-on-join", true),
         plugin.getConfig().getBoolean(ROOT + "save-on-leave", true),
         plugin.getConfig().getBoolean(ROOT + "save-on-container-open", true),
         plugin.getConfig().getBoolean(ROOT + "save-on-container-close", true),
         plugin.getConfig().getBoolean(ROOT + "save-on-teleport", true),
         plugin.getConfig().getBoolean(ROOT + "save-on-death", true)
      );
   }

   private static Set<String> toLowerSet(List<String> values) {
      if (values == null || values.isEmpty()) {
         return Collections.emptySet();
      }
      HashSet<String> set = new HashSet<>();
      for (String value : values) {
         if (value != null && !value.isBlank()) {
            set.add(value.toLowerCase(Locale.ROOT));
         }
      }
      return set;
   }

   public boolean isEnabled() {
      return enabled;
   }

   public int maxSnapshotsPerPlayer() {
      return maxSnapshotsPerPlayer;
   }

   public boolean isWorldTracked(String worldName) {
      if (worldName == null || worldName.isBlank()) {
         return false;
      }
      String normalized = worldName.toLowerCase(Locale.ROOT);
      if (!worldWhitelist.isEmpty()) {
         return worldWhitelist.contains(normalized);
      }
      return !worldBlacklist.contains(normalized);
   }

   public boolean saveOnJoin() {
      return saveOnJoin;
   }

   public boolean saveOnLeave() {
      return saveOnLeave;
   }

   public boolean saveOnContainerOpen() {
      return saveOnContainerOpen;
   }

   public boolean saveOnContainerClose() {
      return saveOnContainerClose;
   }

   public boolean saveOnTeleport() {
      return saveOnTeleport;
   }

   public boolean saveOnDeath() {
      return saveOnDeath;
   }
}
