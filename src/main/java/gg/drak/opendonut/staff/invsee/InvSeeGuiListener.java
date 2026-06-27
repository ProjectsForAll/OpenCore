package gg.drak.opendonut.staff.invsee;

import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.staff.offline.OfflinePlayerDataService;
import gg.drak.opendonut.util.LegacyColors;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import skido.oOKoOoOK;

public final class InvSeeGuiListener implements Listener {
   private static InvSeeGuiListener instance;

   private final JavaPlugin plugin;
   private final Map<UUID, InvSeeSession> sessions = new HashMap<>();

   public InvSeeGuiListener(JavaPlugin plugin) {
      this.plugin = plugin;
      instance = this;
   }

   public static InvSeeGuiListener getInstance() {
      return instance;
   }

   public boolean open(Player viewer, StaffTarget target) {
      if (target.isOnline()) {
         return openOnline(viewer, target.player().orElseThrow());
      }
      return openOffline(viewer, target);
   }

   private boolean openOnline(Player viewer, Player target) {
      InvSeeSession session = InvSeeSession.createOnline(target);
      sessions.put(viewer.getUniqueId(), session);
      viewer.openInventory(session.inventory());
      return true;
   }

   private boolean openOffline(Player viewer, StaffTarget target) {
      OfflinePlayerDataService.OfflineInventoryData data = OfflinePlayerDataService.loadInventory(target.uuid(), target.name())
         .orElse(OfflinePlayerDataService.OfflineInventoryData.empty());
      InvSeeSession session = InvSeeSession.createOffline(target.uuid(), target.name(), data);
      sessions.put(viewer.getUniqueId(), session);
      viewer.openInventory(session.inventory());
      viewer.sendMessage(LegacyColors.color("#AAAAAAViewing offline inventory for #38C1FC" + target.name() + "#AAAAAA."));
      return true;
   }

   @EventHandler(ignoreCancelled = true)
   public void onInventoryClick(InventoryClickEvent event) {
      if (!(event.getWhoClicked() instanceof Player viewer)) {
         return;
      }
      InvSeeSession session = sessions.get(viewer.getUniqueId());
      if (session == null || !event.getView().getTopInventory().equals(session.inventory())) {
         return;
      }
      if (event.getClickedInventory() == null) {
         return;
      }
      if (!event.getClickedInventory().equals(session.inventory())) {
         event.setCancelled(true);
         return;
      }
      oOKoOoOK.getInstance().runLater(() -> syncOnlineTarget(session), 1L);
   }

   @EventHandler(ignoreCancelled = true)
   public void onInventoryDrag(InventoryDragEvent event) {
      if (!(event.getWhoClicked() instanceof Player viewer)) {
         return;
      }
      InvSeeSession session = sessions.get(viewer.getUniqueId());
      if (session == null || !event.getView().getTopInventory().equals(session.inventory())) {
         return;
      }
      if (event.getRawSlots().stream().anyMatch(slot -> slot < session.inventory().getSize())) {
         oOKoOoOK.getInstance().runLater(() -> syncOnlineTarget(session), 1L);
      }
   }

   @EventHandler
   public void onInventoryClose(InventoryCloseEvent event) {
      if (!(event.getPlayer() instanceof Player viewer)) {
         return;
      }
      InvSeeSession session = sessions.remove(viewer.getUniqueId());
      if (session == null) {
         return;
      }
      if (session.onlineTarget() != null && session.onlineTarget().isOnline()) {
         applyToOnlineInventory(session);
         return;
      }
      OfflinePlayerDataService.saveInventory(
         session.targetUuid(),
         session.targetName(),
         session.toOfflineData()
      );
   }

   private void syncOnlineTarget(InvSeeSession session) {
      if (session.onlineTarget() == null || !session.onlineTarget().isOnline()) {
         return;
      }
      applyToOnlineInventory(session);
   }

   private void applyToOnlineInventory(InvSeeSession session) {
      Player target = session.onlineTarget();
      if (target == null || !target.isOnline()) {
         return;
      }
      PlayerInventory inventory = target.getInventory();
      ItemStack[] contents = session.readContents();
      ItemStack[] armor = session.readArmor();
      inventory.setContents(fit(contents, inventory.getSize()));
      inventory.setArmorContents(fit(armor, 4));
      inventory.setItemInOffHand(cloneOrEmpty(session.readOffHand()));
   }

   private static ItemStack[] fit(ItemStack[] source, int size) {
      ItemStack[] result = new ItemStack[size];
      for (int i = 0; i < size && i < source.length; i++) {
         ItemStack item = source[i];
         result[i] = item == null || item.isEmpty() ? null : item.clone();
      }
      return result;
   }

   private static ItemStack cloneOrEmpty(ItemStack item) {
      if (item == null || item.isEmpty()) {
         return ItemStack.empty();
      }
      return item.clone();
   }
}
