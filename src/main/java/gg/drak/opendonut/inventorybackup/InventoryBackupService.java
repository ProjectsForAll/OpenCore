package gg.drak.opendonut.inventorybackup;

import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;
import skido.oOKoOoOK;

public final class InventoryBackupService {
   private static InventoryBackupService instance;

   private final InventoryBackupRepository repository;
   private final InventoryBackupWriter writer;
   private InventoryBackupConfig config;
   private final Set<UUID> applyingRestore = ConcurrentHashMap.newKeySet();

   public InventoryBackupService(InventoryBackupRepository repository) {
      this.repository = repository;
      this.writer = new InventoryBackupWriter(repository);
      this.config = InventoryBackupConfig.load();
      instance = this;
   }

   public static InventoryBackupService getInstance() {
      return instance;
   }

   public InventoryBackupRepository repository() {
      return repository;
   }

   public void reload() {
      this.config = InventoryBackupConfig.load();
   }

   public void shutdown() {
      this.writer.shutdown();
   }

   public boolean isEnabled() {
      return config.isEnabled();
   }

   public void save(Player player, SaveTrigger trigger) {
      save(player, trigger, false);
   }

   public void save(Player player, SaveTrigger trigger, boolean force) {
      if (!canSave(player, force)) {
         return;
      }

      InventorySnapshot snapshot = InventorySnapshot.capture(player);
      UUID uuid = player.getUniqueId();
      writer.enqueue(
         uuid,
         player.getWorld().getName(),
         trigger,
         snapshot,
         config.maxSnapshotsPerPlayer(),
         shouldTrim(trigger, force)
      );
   }

   public void saveDelayed(Player player, SaveTrigger trigger, long delayTicks) {
      if (!config.isEnabled() || player == null) {
         return;
      }
      oOKoOoOK.getInstance().runAtEntity(player, () -> {
         if (!player.isOnline()) {
            return;
         }
         oOKoOoOK.getInstance().runLater(() -> {
            if (player.isOnline()) {
               save(player, trigger);
            }
         }, delayTicks);
      });
   }

   public void openRestoreGui(Player admin, Player target) {
      UUID targetId = target.getUniqueId();
      oOKoOoOK.getInstance().runAsync(() -> {
         List<SnapshotSummary> summaries = repository.listSummaries(targetId, 45);
         oOKoOoOK.getInstance().runAtEntity(admin, () -> {
            if (!admin.isOnline()) {
               return;
            }
            if (!target.isOnline()) {
               admin.sendMessage(LegacyColors.color("#FF5555That player is no longer online."));
               return;
            }
            new InventoryRestoreGui(admin, target, summaries).open();
         });
      });
   }

   public void restoreSnapshot(Player target, long snapshotId, boolean includeExperience, Player notifier) {
      oOKoOoOK.getInstance().runAsync(() -> {
         InventorySnapshot snapshot = repository.loadSnapshot(snapshotId).orElse(null);
         if (snapshot == null) {
            notify(notifier, "#FF5555That snapshot no longer exists.");
            return;
         }

         oOKoOoOK.getInstance().runAtEntity(target, () -> {
            if (!target.isOnline()) {
               notify(notifier, "#FF5555That player is no longer online.");
               return;
            }

            UUID targetId = target.getUniqueId();
            applyingRestore.add(targetId);
            try {
               snapshot.applyItems(target);
               if (includeExperience) {
                  snapshot.applyExperience(target);
               }
            } finally {
               oOKoOoOK.getInstance().runLater(() -> applyingRestore.remove(targetId), 5L);
            }

            String expSuffix = includeExperience ? " and XP" : "";
            notify(notifier, "#00FC88Restored inventory" + expSuffix + " for #38C1FC" + target.getName() + "#00FC88.");
            if (notifier != null && !notifier.getUniqueId().equals(targetId)) {
               target.sendMessage(LegacyColors.color("#00FC88Your inventory" + expSuffix + " was restored by staff."));
            }
         });
      });
   }

   public InventoryBackupConfig config() {
      return config;
   }

   private void notify(Player player, String message) {
      if (player != null && player.isOnline()) {
         player.sendMessage(LegacyColors.color(message));
      }
   }

   private boolean canSave(Player player, boolean force) {
      if (!config.isEnabled() || player == null) {
         return false;
      }
      if (!force && applyingRestore.contains(player.getUniqueId())) {
         return false;
      }
      return config.isWorldTracked(player.getWorld().getName());
   }

   private static boolean shouldTrim(SaveTrigger trigger, boolean force) {
      if (force) {
         return true;
      }
      return switch (trigger) {
         case JOIN, LEAVE, DEATH -> true;
         default -> false;
      };
   }
}
