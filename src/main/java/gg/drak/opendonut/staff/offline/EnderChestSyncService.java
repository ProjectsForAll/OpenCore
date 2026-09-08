package gg.drak.opendonut.staff.offline;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import skido.oOKo0o0K;
import skido.oOKoOoOK;

/**
 * Keeps a database copy of player ender chests so staff can view and edit them
 * while the owner is offline, and so a death is a durable checkpoint.
 *
 * <p>Saves are change-detected: a player whose ender chest has not moved since
 * the last save is not written again. There is deliberately no periodic full
 * sync here, unlike {@link StaffInventorySyncService} - ender chests only change
 * behind an inventory the player has to open and close.
 *
 * <p>Reading the expanded slots goes through {@code loadExtraItemsSync}, which
 * opens a database connection, so every path that touches them runs off the
 * server thread. Only the vanilla contents are read on-thread.
 */
public final class EnderChestSyncService implements Listener {
   /**
    * Rows always store 54 slots. The expanded ender chest is a runtime-toggleable
    * feature, so normalising to the larger size keeps slots 27-53 intact when it
    * is switched off rather than truncating them away.
    */
   public static final int MAX_SIZE = 54;

   private static EnderChestSyncService instance;

   private final EnderChestRepository repository;
   /** Last-saved fingerprint per player; absent means dirty, never clean. */
   private final Map<UUID, String> lastSaved = new ConcurrentHashMap<>();
   private final Map<UUID, PendingEdit> pendingOfflineEdits = new ConcurrentHashMap<>();

   public EnderChestSyncService(JavaPlugin plugin) {
      this.repository = new EnderChestRepository();
      instance = this;
      plugin.getServer().getPluginManager().registerEvents(this, plugin);
   }

   public static EnderChestSyncService getInstance() {
      return instance;
   }

   public EnderChestRepository repository() {
      return repository;
   }

   /**
    * Contents to show staff for a player who may be offline. Must be called off
    * the server thread.
    */
   public ItemStack[] loadForOffline(UUID uuid) {
      EnderChestRepository.CachedEnderChest cached = repository.load(uuid).orElse(null);
      PendingEdit pending = pendingOfflineEdits.get(uuid);
      if (pending != null && (cached == null || !cached.pendingOfflineEdit() || pending.savedAt() >= cached.syncedAt())) {
         return fit(pending.contents());
      }
      if (cached != null) {
         return fit(cached.contents());
      }
      return migrateFromExpandedStorage(uuid);
   }

   /** Records a staff edit made while the owner is offline; applied on their join. */
   public void saveOfflineEdit(UUID uuid, String playerName, ItemStack[] contents) {
      ItemStack[] normalized = fit(contents);
      PendingEdit pending = new PendingEdit(normalized, System.currentTimeMillis());
      pendingOfflineEdits.compute(uuid, (ignored, previous) ->
         previous == null || pending.savedAt() >= previous.savedAt() ? pending : previous
      );
      lastSaved.put(uuid, fingerprint(normalized));
      oOKoOoOK.getInstance().runAsync(() ->
         repository.saveOfflineEdit(uuid, playerName, normalized, pending.savedAt())
      );
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onJoin(PlayerJoinEvent event) {
      oOKoOoOK.getInstance().runAtEntityLater(event.getPlayer(), () -> applyJoin(event.getPlayer()), 5L);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      // The fingerprint is dropped at the end of the save, not here: removing it
      // now would race the async write and leave a stale "clean" entry behind,
      // which would make the next join skip its baseline save.
      captureOnQuit(event.getPlayer());
   }

   /** A death does not drop ender chest contents, so this is a checkpoint. */
   @EventHandler(priority = EventPriority.MONITOR)
   public void onDeath(PlayerDeathEvent event) {
      if (!saveOnDeathEnabled()) {
         return;
      }
      capture(event.getEntity());
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onInventoryClose(InventoryCloseEvent event) {
      if (!(event.getPlayer() instanceof Player player)) {
         return;
      }
      if (event.getInventory().getType() != InventoryType.ENDER_CHEST
         && !isExpandedView(event.getInventory())) {
         return;
      }
      capture(player);
   }

   private void applyJoin(Player player) {
      if (!player.isOnline()) {
         return;
      }
      UUID uuid = player.getUniqueId();
      oOKoOoOK.getInstance().runAsync(() -> {
         EnderChestRepository.CachedEnderChest cached = repository.load(uuid).orElse(null);
         PendingEdit pending = pendingOfflineEdits.get(uuid);

         ItemStack[] apply;
         long expectedEditAt;
         boolean ensurePendingRow;
         if (pending != null
            && (cached == null || !cached.pendingOfflineEdit() || pending.savedAt() >= cached.syncedAt())) {
            apply = pending.contents();
            expectedEditAt = pending.savedAt();
            ensurePendingRow = true;
         } else if (cached != null && cached.pendingOfflineEdit()) {
            apply = cached.contents();
            expectedEditAt = cached.syncedAt();
            ensurePendingRow = false;
         } else {
            // Nothing pending; record what they joined with so the first change is detected.
            captureAsync(player, uuid, false);
            return;
         }

         String name = player.getName() == null ? uuid.toString() : player.getName();
         boolean expanded = isExpandedEnabled();
         oOKoOoOK.getInstance().runAtEntity(player, () -> {
            if (!player.isOnline()) {
               return;
            }
            int vanillaSize = applyVanilla(player, apply);
            ItemStack[] vanilla = player.getEnderChest().getContents();
            long appliedAt = System.currentTimeMillis();

            oOKoOoOK.getInstance().runAsync(() -> {
               ItemStack[] applied = fit(vanilla);
               if (expanded) {
                  // Write the tail through to the expanded store and keep it in the row.
                  ItemStack[] extra = new ItemStack[MAX_SIZE - vanillaSize];
                  System.arraycopy(apply, vanillaSize, extra, 0, Math.min(extra.length, apply.length - vanillaSize));
                  EnderChestStaffAccess.saveExtraItems(uuid, extra);
                  System.arraycopy(extra, 0, applied, vanillaSize, extra.length);
               } else {
                  // Expanded is off, so the tail has nowhere to live on the player.
                  // Carry it through untouched instead of letting the re-save erase it.
                  System.arraycopy(apply, vanillaSize, applied, vanillaSize, MAX_SIZE - vanillaSize);
               }
               lastSaved.put(uuid, fingerprint(applied));

               if (ensurePendingRow && pending != null) {
                  repository.saveOfflineEdit(uuid, name, pending.contents(), pending.savedAt());
               }
               if (repository.saveAppliedOfflineEdit(uuid, name, applied, expectedEditAt, appliedAt)
                  && pending != null) {
                  pendingOfflineEdits.remove(uuid, pending);
               }
            });
         });
      });
   }

   /**
    * Writes the vanilla slots on the entity thread and returns how many there
    * were, so the caller knows where the expanded tail begins.
    */
   private static int applyVanilla(Player player, ItemStack[] contents) {
      ItemStack[] normalized = fit(contents);
      Inventory enderChest = player.getEnderChest();
      int vanillaSize = enderChest.getSize();
      ItemStack[] vanilla = new ItemStack[vanillaSize];
      System.arraycopy(normalized, 0, vanilla, 0, Math.min(vanillaSize, normalized.length));
      enderChest.setContents(vanilla);
      player.updateInventory();
      return vanillaSize;
   }

   /**
    * Reads the vanilla contents on the caller thread, then finishes the compare
    * and write asynchronously because the expanded slots require a query.
    */
   private void capture(Player player) {
      if (player == null || !player.isOnline()) {
         return;
      }
      captureAsync(player, player.getUniqueId(), false);
   }

   /** Quit fires while the player is still connected, so read their chest now. */
   private void captureOnQuit(Player player) {
      if (player == null) {
         return;
      }
      captureAsync(player, player.getUniqueId(), true);
   }

   /**
    * @param forget drop the cached fingerprint once the save finishes, for a
    *               player who is leaving
    */
   private void captureAsync(Player player, UUID uuid, boolean forget) {
      ItemStack[] vanilla = player.getEnderChest().getContents();
      String name = player.getName() == null ? uuid.toString() : player.getName();
      long capturedAt = System.currentTimeMillis();
      boolean expanded = isExpandedEnabled();

      oOKoOoOK.getInstance().runAsync(() -> {
         ItemStack[] contents = fit(vanilla);
         if (expanded) {
            ItemStack[] extra = EnderChestStaffAccess.loadExtraItems(uuid);
            for (int index = 0; index < extra.length && vanilla.length + index < MAX_SIZE; index++) {
               ItemStack item = extra[index];
               if (item != null && !item.isEmpty()) {
                  contents[vanilla.length + index] = item.clone();
               }
            }
         } else {
            // Preserve any stored tail rather than saving nulls over it.
            EnderChestRepository.CachedEnderChest cached = repository.load(uuid).orElse(null);
            if (cached != null) {
               ItemStack[] stored = fit(cached.contents());
               System.arraycopy(stored, vanilla.length, contents, vanilla.length, MAX_SIZE - vanilla.length);
            }
         }

         String fingerprint = fingerprint(contents);
         // An absent entry counts as dirty, so a fresh start always saves once.
         if (!fingerprint.equals(lastSaved.get(uuid))) {
            lastSaved.put(uuid, fingerprint);
            repository.saveSnapshot(uuid, name, contents, capturedAt);
         }
         if (forget) {
            lastSaved.remove(uuid);
         }
      });
   }

   /** First-time migration for a player who has expanded storage but no cache row. */
   private ItemStack[] migrateFromExpandedStorage(UUID uuid) {
      ItemStack[] contents = new ItemStack[MAX_SIZE];
      if (!isExpandedEnabled()) {
         return contents;
      }
      ItemStack[] vanilla = EnderChestStaffAccess.loadVanillaItems(uuid);
      ItemStack[] extra = EnderChestStaffAccess.loadExtraItems(uuid);
      for (int index = 0; index < vanilla.length && index < MAX_SIZE; index++) {
         contents[index] = vanilla[index];
      }
      for (int index = 0; index < extra.length && vanilla.length + index < MAX_SIZE; index++) {
         contents[vanilla.length + index] = extra[index];
      }
      return contents;
   }

   private static boolean isExpandedEnabled() {
      try {
         oOKo0o0K manager = oOKo0o0K.getInstance();
         return manager != null && manager.isEnabled();
      } catch (Throwable ignored) {
         return false;
      }
   }

   private static boolean isExpandedView(Inventory inventory) {
      return inventory.getSize() == MAX_SIZE
         && inventory.getType() == InventoryType.CHEST
         && isExpandedEnabled();
   }

   private static boolean saveOnDeathEnabled() {
      gg.drak.opendonut.DonutSMPCore plugin = gg.drak.opendonut.DonutSMPCore.getInstance();
      return plugin == null || plugin.getConfig().getBoolean("enderchest.save-on-death", true);
   }

   private static ItemStack[] fit(ItemStack[] source) {
      ItemStack[] result = new ItemStack[MAX_SIZE];
      if (source == null) {
         return result;
      }
      for (int index = 0; index < MAX_SIZE && index < source.length; index++) {
         ItemStack item = source[index];
         if (item != null && !item.isEmpty()) {
            result[index] = item.clone();
         }
      }
      return result;
   }

   /** Cheap identity for change detection; the serialized form already covers NBT. */
   private static String fingerprint(ItemStack[] contents) {
      return StaffInventoryCodec.serializeItems(contents);
   }

   private record PendingEdit(ItemStack[] contents, long savedAt) {
   }
}
