package gg.drak.opendonut.staff.invsee;

import gg.drak.opendonut.staff.offline.OfflinePlayerDataService;
import gg.drak.opendonut.util.LegacyColors;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

final class InvSeeSession implements InventoryHolder {
   private static final int SIZE = 54;

   private final UUID targetUuid;
   private final String targetName;
   private final Player onlineTarget;
   private final Inventory inventory;

   private InvSeeSession(UUID targetUuid, String targetName, Player onlineTarget, Inventory inventory) {
      this.targetUuid = targetUuid;
      this.targetName = targetName;
      this.onlineTarget = onlineTarget;
      this.inventory = inventory;
   }

   static InvSeeSession createOnline(Player target) {
      Inventory inventory = Bukkit.createInventory(null, SIZE, LegacyColors.color("#38C1FC" + target.getName() + "'s Inventory"));
      InvSeeSession session = new InvSeeSession(target.getUniqueId(), target.getName(), target, inventory);
      session.populateFromOnline(target);
      return session;
   }

   static InvSeeSession createOffline(UUID targetUuid, String targetName, OfflinePlayerDataService.OfflineInventoryData data) {
      Inventory inventory = Bukkit.createInventory(null, SIZE, LegacyColors.color("#38C1FC" + targetName + "'s Inventory"));
      InvSeeSession session = new InvSeeSession(targetUuid, targetName, null, inventory);
      session.populateFromOffline(data);
      return session;
   }

   UUID targetUuid() {
      return targetUuid;
   }

   String targetName() {
      return targetName;
   }

   Player onlineTarget() {
      return onlineTarget;
   }

   @Override
   public Inventory getInventory() {
      return inventory;
   }

   Inventory inventory() {
      return inventory;
   }

   ItemStack[] readContents() {
      ItemStack[] contents = new ItemStack[36];
      for (int slot = 0; slot < 36; slot++) {
         contents[slot] = cloneOrNull(inventory.getItem(slot));
      }
      return contents;
   }

   ItemStack[] readArmor() {
      return new ItemStack[] {
         cloneOrNull(inventory.getItem(45)),
         cloneOrNull(inventory.getItem(46)),
         cloneOrNull(inventory.getItem(47)),
         cloneOrNull(inventory.getItem(48))
      };
   }

   ItemStack readOffHand() {
      ItemStack offHand = inventory.getItem(49);
      return offHand == null ? ItemStack.empty() : offHand.clone();
   }

   OfflinePlayerDataService.OfflineInventoryData toOfflineData() {
      return new OfflinePlayerDataService.OfflineInventoryData(readContents(), readArmor(), readOffHand());
   }

   private void populateFromOnline(Player target) {
      PlayerInventory playerInventory = target.getInventory();
      copyArray(playerInventory.getContents(), 0, 36);
      ItemStack[] armor = playerInventory.getArmorContents();
      inventory.setItem(45, cloneOrNull(armor.length > 3 ? armor[3] : null));
      inventory.setItem(46, cloneOrNull(armor.length > 2 ? armor[2] : null));
      inventory.setItem(47, cloneOrNull(armor.length > 1 ? armor[1] : null));
      inventory.setItem(48, cloneOrNull(armor.length > 0 ? armor[0] : null));
      inventory.setItem(49, cloneOrNull(playerInventory.getItemInOffHand()));
   }

   private void populateFromOffline(OfflinePlayerDataService.OfflineInventoryData data) {
      copyArray(data.contents(), 0, 36);
      ItemStack[] armor = data.armor();
      inventory.setItem(45, cloneOrNull(armor.length > 3 ? armor[3] : null));
      inventory.setItem(46, cloneOrNull(armor.length > 2 ? armor[2] : null));
      inventory.setItem(47, cloneOrNull(armor.length > 1 ? armor[1] : null));
      inventory.setItem(48, cloneOrNull(armor.length > 0 ? armor[0] : null));
      inventory.setItem(49, cloneOrNull(data.offHand()));
   }

   private void copyArray(ItemStack[] items, int startSlot, int length) {
      for (int index = 0; index < length; index++) {
         ItemStack item = index < items.length ? items[index] : null;
         inventory.setItem(startSlot + index, cloneOrNull(item));
      }
   }

   private static ItemStack cloneOrNull(ItemStack item) {
      if (item == null || item.isEmpty()) {
         return null;
      }
      return item.clone();
   }
}
