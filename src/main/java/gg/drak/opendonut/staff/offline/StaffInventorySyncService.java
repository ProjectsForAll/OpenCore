package gg.drak.opendonut.staff.offline;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import skido.oOKoOoOK;

/**
 * Keeps a database copy of player inventories for offline /invsee.
 * The live Bukkit inventory is the source of truth while a player is online,
 * except when staff edits an offline inventory through /inv.
 */
public final class StaffInventorySyncService implements Listener {
   private static StaffInventorySyncService instance;

   private final JavaPlugin plugin;
   private final StaffInventoryRepository repository;
   private final Map<UUID, PendingOfflineEdit> pendingOfflineEdits = new ConcurrentHashMap<>();
   private int periodicTaskId = -1;

   public StaffInventorySyncService(JavaPlugin plugin) {
      this.plugin = plugin;
      this.repository = new StaffInventoryRepository();
      instance = this;
      plugin.getServer().getPluginManager().registerEvents(this, plugin);
      periodicTaskId = Bukkit.getScheduler().runTaskTimer(plugin, this::syncAllOnlinePlayers, 1200L, 1200L).getTaskId();
      oOKoOoOK.getInstance().runLater(this::syncAllOnlinePlayers, 40L);
   }

   public static StaffInventorySyncService getInstance() {
      return instance;
   }

   public StaffInventoryRepository repository() {
      return repository;
   }

   public OfflinePlayerDataService.OfflineInventoryData loadForOffline(UUID uuid, String playerName) {
      StaffInventoryRepository.CachedInventory cached = repository.load(uuid).orElse(null);
      PendingOfflineEdit pending = pendingOfflineEdits.get(uuid);
      if (pending != null && (cached == null || !cached.pendingOfflineEdit() || pending.savedAt() >= cached.syncedAt())) {
         return pending.inventory();
      }
      return cached == null ? migrateFromPlayerData(uuid, playerName) : cached.toOfflineData();
   }

   public void saveOfflineEdit(UUID uuid, String playerName, OfflinePlayerDataService.OfflineInventoryData inventory) {
      PendingOfflineEdit pending = new PendingOfflineEdit(
         inventory,
         System.currentTimeMillis()
      );
      pendingOfflineEdits.compute(uuid, (ignored, previous) ->
         previous == null || pending.savedAt() >= previous.savedAt() ? pending : previous
      );
      oOKoOoOK.getInstance().runAsync(() ->
         repository.saveOfflineEdit(uuid, playerName, inventory, pending.savedAt())
      );
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onJoin(PlayerJoinEvent event) {
      oOKoOoOK.getInstance().runAtEntityLater(event.getPlayer(), () -> applyJoinInventory(event.getPlayer()), 5L);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      captureFromPlayer(event.getPlayer(), false);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onWorldChange(PlayerChangedWorldEvent event) {
      captureFromPlayer(event.getPlayer(), false);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onInventoryOpen(InventoryOpenEvent event) {
      if (!(event.getPlayer() instanceof Player player)) {
         return;
      }
      if (!shouldSyncInventoryView(event.getInventory().getType())) {
         return;
      }
      captureFromPlayer(player, false);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onInventoryClose(InventoryCloseEvent event) {
      if (!(event.getPlayer() instanceof Player player)) {
         return;
      }
      if (!shouldSyncInventoryView(event.getInventory().getType())) {
         return;
      }
      captureFromPlayer(player, false);
   }

   private void applyJoinInventory(Player player) {
      if (!player.isOnline()) {
         return;
      }

      UUID uuid = player.getUniqueId();
      StaffInventoryRepository.CachedInventory cached = repository.load(uuid).orElse(null);
      PendingOfflineEdit pending = pendingOfflineEdits.get(uuid);
      if (pending != null && (cached == null || !cached.pendingOfflineEdit() || pending.savedAt() >= cached.syncedAt())) {
         applyToPlayer(player, pending.inventory());
         finishOfflineEdit(player, pending, true, pending.savedAt());
         return;
      }
      if (cached != null && cached.pendingOfflineEdit()) {
         applyToPlayer(player, cached.toOfflineData());
         finishOfflineEdit(player, null, false, cached.syncedAt());
         return;
      }

      captureFromPlayer(player, false);
   }

   private void finishOfflineEdit(
      Player player,
      PendingOfflineEdit pending,
      boolean ensurePendingRow,
      long expectedEditAt
   ) {
      UUID uuid = player.getUniqueId();
      String name = player.getName() == null ? uuid.toString() : player.getName();
      OfflinePlayerDataService.OfflineInventoryData applied = snapshot(player);
      long appliedAt = System.currentTimeMillis();
      oOKoOoOK.getInstance().runAsync(() -> {
         if (ensurePendingRow && pending != null) {
            repository.saveOfflineEdit(uuid, name, pending.inventory(), pending.savedAt());
         }
         boolean saved = repository.saveAppliedOfflineEdit(uuid, name, applied, expectedEditAt, appliedAt);
         if (saved && pending != null) {
            pendingOfflineEdits.remove(uuid, pending);
         }
      });
   }

   private void syncAllOnlinePlayers() {
      for (Player player : Bukkit.getOnlinePlayers()) {
         captureFromPlayer(player, false);
      }
   }

   private void captureFromPlayer(Player player, boolean pendingOfflineEdit) {
      if (player == null || !player.isOnline()) {
         return;
      }

      OfflinePlayerDataService.OfflineInventoryData snapshot = snapshot(player);
      UUID uuid = player.getUniqueId();
      String name = player.getName() == null ? uuid.toString() : player.getName();
      long capturedAt = System.currentTimeMillis();
      oOKoOoOK.getInstance().runAsync(() -> {
         if (pendingOfflineEdit) {
            repository.saveOfflineEdit(uuid, name, snapshot, capturedAt);
         } else {
            repository.saveSnapshot(uuid, name, snapshot, capturedAt);
         }
      });
   }

   private static OfflinePlayerDataService.OfflineInventoryData snapshot(Player player) {
      PlayerInventory inventory = player.getInventory();
      ItemStack[] contents = fit(inventory.getStorageContents(), 36);
      ItemStack[] armor = fit(inventory.getArmorContents(), 4);
      ItemStack offHand = inventory.getItemInOffHand();
      return new OfflinePlayerDataService.OfflineInventoryData(
         contents,
         armor,
         offHand == null ? ItemStack.empty() : offHand.clone()
      );
   }

   private static void applyToPlayer(Player player, OfflinePlayerDataService.OfflineInventoryData inventory) {
      PlayerInventory playerInventory = player.getInventory();
      playerInventory.setStorageContents(fit(inventory.contents(), 36));
      playerInventory.setArmorContents(fit(inventory.armor(), 4));
      ItemStack offHand = inventory.offHand();
      playerInventory.setItemInOffHand(offHand == null ? ItemStack.empty() : offHand.clone());
      player.updateInventory();
   }

   private static ItemStack[] fit(ItemStack[] source, int size) {
      ItemStack[] result = new ItemStack[size];
      if (source == null) {
         return result;
      }
      for (int index = 0; index < size && index < source.length; index++) {
         ItemStack item = source[index];
         if (item != null && !item.isEmpty()) {
            result[index] = item.clone();
         }
      }
      return result;
   }

   private OfflinePlayerDataService.OfflineInventoryData migrateFromPlayerData(UUID uuid, String playerName) {
      OfflinePlayerDataService.OfflineInventoryData fromDisk = OfflinePlayerDataService.loadInventory(uuid, playerName)
         .orElse(OfflinePlayerDataService.OfflineInventoryData.empty());
      if (!isEmpty(fromDisk)) {
         repository.saveSnapshot(uuid, playerName, fromDisk);
      }
      return fromDisk;
   }

   private static boolean isEmpty(OfflinePlayerDataService.OfflineInventoryData inventory) {
      for (ItemStack item : inventory.contents()) {
         if (item != null && !item.isEmpty()) {
            return false;
         }
      }
      for (ItemStack item : inventory.armor()) {
         if (item != null && !item.isEmpty()) {
            return false;
         }
      }
      ItemStack offHand = inventory.offHand();
      return offHand == null || offHand.isEmpty();
   }

   private static boolean shouldSyncInventoryView(InventoryType type) {
      return switch (type) {
         case PLAYER, CRAFTING, CHEST, BARREL, SHULKER_BOX, ENDER_CHEST, HOPPER, DROPPER, DISPENSER,
              FURNACE, BLAST_FURNACE, SMOKER, BREWING, ANVIL, BEACON, ENCHANTING, GRINDSTONE, LECTERN,
              LOOM, STONECUTTER, CARTOGRAPHY, WORKBENCH -> true;
         default -> false;
      };
   }

   public void shutdown() {
      if (periodicTaskId != -1) {
         Bukkit.getScheduler().cancelTask(periodicTaskId);
         periodicTaskId = -1;
      }
   }

   private record PendingOfflineEdit(
      OfflinePlayerDataService.OfflineInventoryData inventory,
      long savedAt
   ) {
   }
}
