package gg.drak.opendonut.staff.invsee;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.staff.offline.OfflinePlayerDataService;
import gg.drak.opendonut.staff.offline.StaffInventorySyncService;
import gg.drak.opendonut.staff.offline.StaffOfflineService;
import gg.drak.opendonut.util.LegacyColors;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import skido.oOKoOoOK;

public final class InvSeeGuiListener implements Listener {
   public static final String EDIT_PERMISSION = "donutsmpcore.staff.invsee.edit";
   public static final String PREVENT_MODIFY_PERMISSION = "donutsmpcore.staff.invsee.preventmodify";
   public static final String LOCATION_PERMISSION = "donutsmpcore.staff.invsee.location";

   private static InvSeeGuiListener instance;

   private final JavaPlugin plugin;
   private final Map<UUID, InvSeeSession> watchers = new HashMap<>();
   private final Map<UUID, InvSeeSession> slaves = new HashMap<>();

   public InvSeeGuiListener(JavaPlugin plugin) {
      this.plugin = plugin;
      instance = this;
   }

   public static InvSeeGuiListener getInstance() {
      return instance;
   }

   public boolean open(Player viewer, StaffTarget target) {
      closeExisting(viewer);
      boolean canEdit = canEdit(viewer, target);
      boolean showLocation = viewer.hasPermission(LOCATION_PERMISSION);
      if (target.isOnline()) {
         Player online = target.player().orElse(null);
         if (online == null) {
            return false;
         }
         InvSeeSession session = InvSeeSession.openOnline(plugin, viewer, online, canEdit, showLocation);
         register(session);
         viewer.openInventory(session.inventory());
         return true;
      }

      StaffInventorySyncService inventorySync = StaffInventorySyncService.getInstance();
      OfflinePlayerDataService.OfflineInventoryData data = inventorySync == null
         ? OfflinePlayerDataService.loadInventory(target.uuid(), target.name())
            .orElse(OfflinePlayerDataService.OfflineInventoryData.empty())
         : inventorySync.loadForOffline(target.uuid(), target.name());
      InvSeeSession session = InvSeeSession.openOffline(plugin, viewer, target.uuid(), target.name(), data, canEdit, showLocation);
      register(session);
      viewer.openInventory(session.inventory());
      return true;
   }

   private static boolean canEdit(Player viewer, StaffTarget target) {
      if (!viewer.hasPermission(EDIT_PERMISSION)) {
         return false;
      }
      if (target.isOnline()) {
         Player online = target.player().orElse(null);
         return online == null || !online.hasPermission(PREVENT_MODIFY_PERMISSION);
      }
      return true;
   }

   private void register(InvSeeSession session) {
      watchers.put(session.watcher().getUniqueId(), session);
      if (session.onlineTarget() != null) {
         slaves.put(session.onlineTarget().getUniqueId(), session);
      }
   }

   private void closeExisting(Player viewer) {
      InvSeeSession existing = watchers.remove(viewer.getUniqueId());
      if (existing == null) {
         return;
      }
      existing.stopSyncTask();
      if (existing.onlineTarget() != null) {
         slaves.remove(existing.onlineTarget().getUniqueId());
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onPlayerJoin(PlayerJoinEvent event) {
      reopenForWatcher(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onPlayerQuit(PlayerQuitEvent event) {
      reopenForWatcher(event.getPlayer());
   }

   private void reopenForWatcher(Player target) {
      InvSeeSession session = slaves.get(target.getUniqueId());
      if (session == null) {
         return;
      }
      Player watcher = session.watcher();
      if (watcher == null || !watcher.isOnline()) {
         return;
      }
      oOKoOoOK.getInstance().runLater(() -> {
         if (!target.isOnline()) {
            session.setOnlineTarget(null);
            session.refreshFromTarget();
            if (watcher.getOpenInventory().getTopInventory().equals(session.inventory())) {
               watcher.updateInventory();
            }
            return;
         }
         session.setOnlineTarget(target);
         session.refreshFromTarget();
         if (watcher.getOpenInventory().getTopInventory().equals(session.inventory())) {
            watcher.updateInventory();
         }
      }, 1L);
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onInventoryClick(InventoryClickEvent event) {
      if (!(event.getWhoClicked() instanceof Player viewer)) {
         return;
      }
      InvSeeSession session = watchers.get(viewer.getUniqueId());
      if (session == null || !event.getView().getTopInventory().equals(session.inventory())) {
         return;
      }

      int rawSlot = event.getRawSlot();
      boolean topInventory = rawSlot >= 0 && rawSlot < session.inventory().getSize();

      if (topInventory && session.isInteractiveButton(rawSlot)) {
         event.setCancelled(true);
         handleButtonClick(viewer, session, rawSlot);
         return;
      }

      if (session.isTempLocked()) {
         event.setCancelled(true);
         return;
      }

      if (topInventory && session.isLockedSlot(rawSlot)) {
         event.setCancelled(true);
         return;
      }

      if (topInventory && session.canEdit()) {
         if (!session.validInventoryClick(rawSlot, event.getCurrentItem())) {
            event.setCancelled(true);
            return;
         }
         if (isSpecialSlot(rawSlot)) {
            event.setCancelled(true);
            oOKoOoOK.getInstance().runLater(() -> {
               session.handleSpecialClick(rawSlot);
               session.setTempLocked(true);
            }, 1L);
            return;
         }
         oOKoOoOK.getInstance().runLater(() -> {
            session.applyInventoryFromGui();
            session.setTempLocked(true);
         }, 1L);
         return;
      }

      if (!topInventory && session.canEdit()) {
         oOKoOoOK.getInstance().runLater(() -> {
            session.applyInventoryFromGui();
            session.setTempLocked(true);
         }, 1L);
         return;
      }

      if (topInventory) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onInventoryClickMonitor(InventoryClickEvent event) {
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      tempLockSession(player);
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onInventoryDrag(InventoryDragEvent event) {
      if (!(event.getWhoClicked() instanceof Player viewer)) {
         return;
      }
      InvSeeSession session = watchers.get(viewer.getUniqueId());
      if (session == null || !event.getView().getTopInventory().equals(session.inventory())) {
         return;
      }
      if (!session.canEdit() || session.isTempLocked()) {
         event.setCancelled(true);
         return;
      }
      if (event.getRawSlots().stream().anyMatch(slot ->
         slot < session.inventory().getSize()
            && (session.isLockedSlot(slot) || isSpecialSlot(slot)))) {
         // Armor / offhand / cursor need click-swap handling, not storage sync.
         event.setCancelled(true);
         return;
      }
      oOKoOoOK.getInstance().runLater(() -> {
         session.applyInventoryFromGui();
         session.setTempLocked(true);
      }, 1L);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onInventoryDragMonitor(InventoryDragEvent event) {
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      tempLockSession(player);
   }

   @EventHandler
   public void onInventoryClose(InventoryCloseEvent event) {
      if (!(event.getPlayer() instanceof Player viewer)) {
         return;
      }
      InvSeeSession session = watchers.remove(viewer.getUniqueId());
      if (session == null) {
         return;
      }
      session.stopSyncTask();
      if (session.onlineTarget() != null) {
         slaves.remove(session.onlineTarget().getUniqueId());
      }
      session.applyToTarget();
   }

   private void handleButtonClick(Player viewer, InvSeeSession session, int slot) {
      if (slot == InvSeeSession.SLOT_ENDER) {
         viewer.closeInventory();
         viewer.performCommand("enderchest " + session.targetName());
         return;
      }
      if (slot == InvSeeSession.SLOT_MAP && viewer.hasPermission(LOCATION_PERMISSION)) {
         Location destination;
         if (session.onlineTarget() != null && session.onlineTarget().getLocation().getWorld() != null) {
            destination = session.onlineTarget().getLocation();
         } else {
            StaffOfflineService offlineService = StaffOfflineService.getInstance();
            destination = offlineService == null
               ? OfflinePlayerDataService.getLastLocation(session.targetUuid(), session.targetName()).orElse(null)
               : offlineService.resolveLocation(new StaffTarget(
                  Bukkit.getOfflinePlayer(session.targetUuid()),
                  null
               )).orElse(null);
         }
         if (destination == null || destination.getWorld() == null) {
            viewer.sendMessage(LegacyColors.color("#FF5555Could not resolve that player's location."));
            return;
         }
         StaffSupport.teleport(viewer, destination);
         viewer.sendMessage(LegacyColors.color("#00FC88Teleported to #38C1FC" + session.targetName() + "#00FC88."));
      }
   }

   private void tempLockSession(Player player) {
      InvSeeSession session = slaves.get(player.getUniqueId());
      if (session != null) {
         session.setTempLocked(true);
      }
   }

   private static boolean isSpecialSlot(int slot) {
      return slot == InvSeeSession.SLOT_HELMET
         || slot == InvSeeSession.SLOT_LEGGINGS
         || slot == InvSeeSession.SLOT_CHESTPLATE
         || slot == InvSeeSession.SLOT_BOOTS
         || slot == InvSeeSession.SLOT_OFFHAND
         || slot == InvSeeSession.SLOT_CURSOR;
   }
}
