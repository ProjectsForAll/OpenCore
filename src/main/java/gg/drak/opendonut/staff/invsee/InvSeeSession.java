package gg.drak.opendonut.staff.invsee;

import gg.drak.opendonut.staff.offline.OfflinePlayerDataService;
import gg.drak.opendonut.staff.offline.StaffInventorySyncService;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;

final class InvSeeSession implements InventoryHolder {
   static final int SIZE = 54;

   static final int SLOT_HELMET = 0;
   static final int SLOT_LEGGINGS = 1;
   static final int SLOT_OFFHAND = 2;
   static final int SLOT_MAP = 4;
   static final int SLOT_ENDER = 5;
   static final int SLOT_CRAFT_1 = 6;
   static final int SLOT_CRAFT_2 = 7;
   static final int SLOT_CRAFT_RESULT = 8;
   static final int SLOT_CHESTPLATE = 9;
   static final int SLOT_BOOTS = 10;
   static final int SLOT_CURSOR = 11;
   static final int SLOT_POTION_INFO = 12;
   static final int SLOT_PLAYER_INFO = 13;
   static final int SLOT_CRAFT_3 = 15;
   static final int SLOT_CRAFT_4 = 16;

   private static final NamespacedKey ICON_KEY = new NamespacedKey("opendonut", "invsee_icon");
   private static final NamespacedKey FILLER_KEY = new NamespacedKey("opendonut", "invsee_filler");

   private final JavaPlugin plugin;
   private final UUID targetUuid;
   private final String targetName;
   private final Player watcher;
   private Player onlineTarget;
   private final Inventory inventory;
   private final boolean canEdit;
   private final boolean showLocation;
   private ItemStack[] cachedContents;
   private ItemStack[] cachedArmor;
   private ItemStack cachedOffHand;
   private ItemStack cachedCursor;
   private boolean tempLocked;
   private int lockTaskId = -1;
   private int syncTaskId = -1;

   private InvSeeSession(
      JavaPlugin plugin,
      Player watcher,
      UUID targetUuid,
      String targetName,
      Player onlineTarget,
      boolean canEdit,
      boolean showLocation
   ) {
      this.plugin = plugin;
      this.watcher = watcher;
      this.targetUuid = targetUuid;
      this.targetName = targetName;
      this.onlineTarget = onlineTarget;
      this.canEdit = canEdit;
      this.showLocation = showLocation;
      this.inventory = Bukkit.createInventory(this, SIZE, LegacyColors.color("#38C1FC" + targetName + "'s Inventory"));
   }

   static InvSeeSession openOnline(JavaPlugin plugin, Player watcher, Player target, boolean canEdit, boolean showLocation) {
      InvSeeSession session = new InvSeeSession(plugin, watcher, target.getUniqueId(), target.getName(), target, canEdit, showLocation);
      session.refreshFromTarget();
      session.startSyncTask();
      return session;
   }

   static InvSeeSession openOffline(
      JavaPlugin plugin,
      Player watcher,
      UUID targetUuid,
      String targetName,
      OfflinePlayerDataService.OfflineInventoryData data,
      boolean canEdit,
      boolean showLocation
   ) {
      InvSeeSession session = new InvSeeSession(plugin, watcher, targetUuid, targetName, null, canEdit, showLocation);
      session.applyOfflineData(data);
      session.refreshFromTarget();
      return session;
   }

   UUID targetUuid() {
      return targetUuid;
   }

   String targetName() {
      return targetName;
   }

   Player watcher() {
      return watcher;
   }

   Player onlineTarget() {
      return onlineTarget;
   }

   void setOnlineTarget(Player onlineTarget) {
      this.onlineTarget = onlineTarget;
   }

   boolean canEdit() {
      return canEdit;
   }

   boolean isTempLocked() {
      return tempLocked;
   }

   void setTempLocked(boolean tempLocked) {
      this.tempLocked = tempLocked;
      if (tempLocked) {
         if (lockTaskId != -1) {
            Bukkit.getScheduler().cancelTask(lockTaskId);
         }
         lockTaskId = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            this.tempLocked = false;
            lockTaskId = -1;
         }, 2L).getTaskId();
      }
   }

   @Override
   public Inventory getInventory() {
      return inventory;
   }

   Inventory inventory() {
      return inventory;
   }

   boolean targetVisible() {
      return onlineTarget != null && onlineTarget.isOnline() && watcher.canSee(onlineTarget);
   }

   void startSyncTask() {
      if (onlineTarget == null) {
         return;
      }
      syncTaskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
         if (onlineTarget == null || !onlineTarget.isOnline()) {
            return;
         }
         if (!targetVisible()) {
            return;
         }
         if (inventoryChangedExternally()) {
            setTempLocked(true);
            refreshFromTarget();
         }
      }, 1L, 1L).getTaskId();
   }

   void stopSyncTask() {
      if (syncTaskId != -1) {
         Bukkit.getScheduler().cancelTask(syncTaskId);
         syncTaskId = -1;
      }
      if (lockTaskId != -1) {
         Bukkit.getScheduler().cancelTask(lockTaskId);
         lockTaskId = -1;
      }
   }

   void refreshFromTarget() {
      if (onlineTarget != null && onlineTarget.isOnline()) {
         populateFromOnline(onlineTarget);
         cacheTargetState();
         return;
      }
      populateDecorations(null, false);
   }

   void applyInventoryFromGui() {
      if (onlineTarget == null || !onlineTarget.isOnline()) {
         return;
      }
      PlayerInventory playerInventory = onlineTarget.getInventory();
      // Storage only — setContents() would wipe armor/offhand and retrigger sync locks.
      playerInventory.setStorageContents(fit(readContents(), 36));
      onlineTarget.updateInventory();
      cacheTargetState();
   }

   void applyToTarget() {
      if (onlineTarget != null && onlineTarget.isOnline()) {
         applyToOnlineInventory(onlineTarget);
         cacheTargetState();
         return;
      }
      OfflinePlayerDataService.OfflineInventoryData data = toOfflineData();
      StaffInventorySyncService inventorySync = StaffInventorySyncService.getInstance();
      if (inventorySync != null) {
         inventorySync.saveOfflineEdit(targetUuid, targetName, data);
      } else {
         OfflinePlayerDataService.saveInventory(targetUuid, targetName, data);
      }
   }

   void applyOfflineData(OfflinePlayerDataService.OfflineInventoryData data) {
      ItemStack[] contents = cloneArray(data.contents(), 36);
      ItemStack[] armor = cloneArray(data.armor(), 4);
      ItemStack offHand = cloneOrNull(data.offHand());
      populateInventorySlots(canEdit ? contents : hideItems(contents));
      populateArmorSlots(canEdit ? armor : hideItems(armor), canEdit);
      inventory.setItem(SLOT_OFFHAND, canEdit ? cloneOrNull(offHand) : cloneOrNull(offHand));
      populateDecorations(null, false);
      cacheFromGui();
   }

   OfflinePlayerDataService.OfflineInventoryData toOfflineData() {
      return new OfflinePlayerDataService.OfflineInventoryData(readContents(), readArmor(), readOffHand());
   }

   boolean isEditableSlot(int slot) {
      if (!canEdit) {
         return false;
      }
      if (slot >= 18 && slot <= 44) {
         return true;
      }
      if (slot >= 45 && slot <= 53) {
         return true;
      }
      if (slot == SLOT_HELMET || slot == SLOT_LEGGINGS || slot == SLOT_CHESTPLATE || slot == SLOT_BOOTS) {
         return true;
      }
      if (slot == SLOT_OFFHAND) {
         return true;
      }
      return slot == SLOT_CURSOR && targetVisible() && onlineTarget != null && onlineTarget.isOnline();
   }

   boolean isInteractiveButton(int slot) {
      return slot == SLOT_MAP || slot == SLOT_ENDER;
   }

   boolean isLockedSlot(int slot) {
      if (isInteractiveButton(slot)) {
         return false;
      }
      return !isEditableSlot(slot);
   }

   int inventoryIndexForGuiSlot(int guiSlot) {
      if (guiSlot >= 45 && guiSlot <= 53) {
         return guiSlot - 45;
      }
      if (guiSlot >= 18 && guiSlot <= 44) {
         return guiSlot - 9;
      }
      return -1;
   }

   int armorIndexForGuiSlot(int guiSlot) {
      return switch (guiSlot) {
         case SLOT_HELMET -> 3;
         case SLOT_LEGGINGS -> 1;
         case SLOT_CHESTPLATE -> 2;
         case SLOT_BOOTS -> 0;
         default -> -1;
      };
   }

   boolean validInventoryClick(int guiSlot, ItemStack clickedItem) {
      if (guiSlot < 0 || guiSlot > 53) {
         return true;
      }
      if (guiSlot >= 3 && guiSlot <= 8 || guiSlot >= 12 && guiSlot <= 17) {
         return true;
      }
      if (guiSlot == SLOT_HELMET || guiSlot == SLOT_LEGGINGS || guiSlot == SLOT_CHESTPLATE || guiSlot == SLOT_BOOTS) {
         return true;
      }
      ItemStack cursor = watcher.getItemOnCursor();
      if (cursor != null && !cursor.getType().isAir()) {
         return true;
      }
      if (clickedItem == null) {
         clickedItem = cursor;
      }
      ItemStack targetItem = targetItemForGuiSlot(guiSlot);
      if (targetItem == null || clickedItem != null && !clickedItem.getType().isAir()) {
         return true;
      }
      return itemsEqual(targetItem, clickedItem);
   }

   void handleSpecialClick(int guiSlot) {
      ItemStack guiItem = inventory.getItem(guiSlot);
      switch (guiSlot) {
         case SLOT_HELMET, SLOT_LEGGINGS, SLOT_CHESTPLATE, SLOT_BOOTS -> handleArmorClick(guiSlot, guiItem);
         case SLOT_OFFHAND -> handleOffhandClick(guiItem);
         case SLOT_CURSOR -> handleCursorClick(guiItem);
         default -> {
         }
      }
      if (onlineTarget != null && onlineTarget.isOnline()) {
         onlineTarget.updateInventory();
         refreshFromTarget();
         return;
      }
      // Offline: refresh armor placeholders from the GUI after cursor swaps.
      populateArmorSlots(readArmor(), canEdit);
      cacheFromGui();
   }

   void syncInventorySlot(int guiSlot) {
      if (onlineTarget == null || !onlineTarget.isOnline()) {
         return;
      }
      int index = inventoryIndexForGuiSlot(guiSlot);
      if (index < 0) {
         return;
      }
      onlineTarget.getInventory().setItem(index, cloneOrNull(inventory.getItem(guiSlot)));
      onlineTarget.updateInventory();
      cacheTargetState();
   }

   private void handleArmorClick(int guiSlot, ItemStack guiItem) {
      int armorIndex = armorIndexForGuiSlot(guiSlot);
      if (armorIndex < 0) {
         return;
      }

      ItemStack current = null;
      if (onlineTarget != null && onlineTarget.isOnline()) {
         ItemStack[] wornArmor = onlineTarget.getInventory().getArmorContents();
         if (wornArmor.length > armorIndex) {
            current = wornArmor[armorIndex];
         }
      } else if (!isIconItem(guiItem)) {
         current = guiItem;
      }
      current = normalize(current);

      ItemStack cursor = normalize(watcher.getItemOnCursor());
      ItemStackSwap swap = swapWithCursor(current, cursor);
      if (swap == null) {
         return;
      }

      watcher.setItemOnCursor(swap.cursor());
      if (onlineTarget != null && onlineTarget.isOnline()) {
         ItemStack[] armor = onlineTarget.getInventory().getArmorContents();
         armor[armorIndex] = swap.slot();
         onlineTarget.getInventory().setArmorContents(armor);
         return;
      }
      inventory.setItem(guiSlot, swap.slot() != null ? swap.slot().clone() : armorPlaceholder(guiSlot));
   }

   private void handleOffhandClick(ItemStack guiItem) {
      ItemStack current;
      if (onlineTarget != null && onlineTarget.isOnline()) {
         current = onlineTarget.getInventory().getItemInOffHand();
      } else {
         current = guiItem;
      }
      current = normalize(current);

      ItemStack cursor = normalize(watcher.getItemOnCursor());
      ItemStackSwap swap = swapWithCursor(current, cursor);
      if (swap == null) {
         return;
      }

      watcher.setItemOnCursor(swap.cursor());
      if (onlineTarget != null && onlineTarget.isOnline()) {
         onlineTarget.getInventory().setItemInOffHand(cloneOrEmpty(swap.slot()));
         return;
      }
      inventory.setItem(SLOT_OFFHAND, cloneOrNull(swap.slot()));
   }

   private void handleCursorClick(ItemStack guiItem) {
      if (onlineTarget == null || !onlineTarget.isOnline()) {
         return;
      }
      ItemStack current = normalize(onlineTarget.getItemOnCursor());
      ItemStack cursor = normalize(watcher.getItemOnCursor());
      ItemStackSwap swap = swapWithCursor(current, cursor);
      if (swap == null) {
         return;
      }
      watcher.setItemOnCursor(swap.cursor());
      onlineTarget.setItemOnCursor(cloneOrEmpty(swap.slot()));
   }

   /**
    * Swap the watcher's cursor with a special slot (armor / offhand / target cursor).
    * Placeholder icon items are treated as empty.
    */
   private static ItemStackSwap swapWithCursor(ItemStack slotItem, ItemStack cursorItem) {
      if (slotItem == null && cursorItem == null) {
         return null;
      }
      if (slotItem != null && cursorItem == null) {
         return new ItemStackSwap(null, slotItem.clone());
      }
      if (slotItem == null) {
         return new ItemStackSwap(cursorItem.clone(), null);
      }
      return new ItemStackSwap(cursorItem.clone(), slotItem.clone());
   }

   private ItemStack armorPlaceholder(int guiSlot) {
      return switch (guiSlot) {
         case SLOT_HELMET -> iconItem(Material.CHAINMAIL_HELMET);
         case SLOT_LEGGINGS -> iconItem(Material.CHAINMAIL_LEGGINGS);
         case SLOT_CHESTPLATE -> iconItem(Material.CHAINMAIL_CHESTPLATE);
         case SLOT_BOOTS -> iconItem(Material.CHAINMAIL_BOOTS);
         default -> null;
      };
   }

   private static ItemStack normalize(ItemStack item) {
      if (item == null || item.getType().isAir() || item.getAmount() <= 0) {
         return null;
      }
      return item;
   }

   private record ItemStackSwap(ItemStack slot, ItemStack cursor) {
   }

   private ItemStack targetItemForGuiSlot(int guiSlot) {
      if (onlineTarget == null || !onlineTarget.isOnline()) {
         return null;
      }
      int armorIndex = armorIndexForGuiSlot(guiSlot);
      if (armorIndex >= 0) {
         ItemStack[] armor = onlineTarget.getInventory().getArmorContents();
         return armor.length > armorIndex ? armor[armorIndex] : null;
      }
      if (guiSlot == SLOT_OFFHAND) {
         return onlineTarget.getInventory().getItemInOffHand();
      }
      if (guiSlot == SLOT_CURSOR) {
         return onlineTarget.getItemOnCursor();
      }
      int index = inventoryIndexForGuiSlot(guiSlot);
      if (index >= 0) {
         return onlineTarget.getInventory().getItem(index);
      }
      return null;
   }

   private void populateFromOnline(Player target) {
      ItemStack[] contents = target.getInventory().getContents();
      ItemStack[] armor = target.getInventory().getArmorContents();
      populateInventorySlots(canEdit ? contents : hideItems(contents));
      populateArmorSlots(canEdit ? armor : hideItems(armor), canEdit);
      inventory.setItem(SLOT_OFFHAND, cloneOrNull(target.getInventory().getItemInOffHand()));
      populateDecorations(target, targetVisible());
      cacheTargetState();
   }

   private void populateInventorySlots(ItemStack[] contents) {
      int index = 0;
      for (int slot = 45; slot <= 53; slot++) {
         inventory.setItem(slot, cloneOrNull(index < contents.length ? contents[index] : null));
         index++;
      }
      index = 9;
      for (int slot = 18; slot <= 44; slot++) {
         inventory.setItem(slot, cloneOrNull(index < contents.length ? contents[index] : null));
         index++;
      }
   }

   private void populateArmorSlots(ItemStack[] armor, boolean editable) {
      inventory.setItem(SLOT_HELMET, armorSlotItem(armor, 3, Material.CHAINMAIL_HELMET, editable));
      inventory.setItem(SLOT_LEGGINGS, armorSlotItem(armor, 1, Material.CHAINMAIL_LEGGINGS, editable));
      inventory.setItem(SLOT_CHESTPLATE, armorSlotItem(armor, 2, Material.CHAINMAIL_CHESTPLATE, editable));
      inventory.setItem(SLOT_BOOTS, armorSlotItem(armor, 0, Material.CHAINMAIL_BOOTS, editable));
   }

   private void populateDecorations(Player target, boolean visible) {
      inventory.setItem(3, fillerItem());
      inventory.setItem(14, fillerItem());
      inventory.setItem(17, fillerItem());

      if (showLocation && target != null && target.getLocation().getWorld() != null) {
         inventory.setItem(SLOT_MAP, locationItem(target));
      } else {
         inventory.setItem(SLOT_MAP, fillerItem());
      }

      inventory.setItem(SLOT_ENDER, enderButtonItem());

      if (visible && target != null) {
         ItemStack[] crafting = readCraftingInventory(target);
         inventory.setItem(SLOT_CRAFT_1, cloneOrNull(crafting[1]));
         inventory.setItem(SLOT_CRAFT_2, cloneOrNull(crafting[2]));
         inventory.setItem(SLOT_CRAFT_3, cloneOrNull(crafting[3]));
         inventory.setItem(SLOT_CRAFT_4, cloneOrNull(crafting[4]));
         inventory.setItem(SLOT_CRAFT_RESULT, cloneOrNull(crafting[0]));
         inventory.setItem(SLOT_CURSOR, cloneOrNull(target.getItemOnCursor()));
      } else {
         inventory.setItem(SLOT_CRAFT_1, fillerItem());
         inventory.setItem(SLOT_CRAFT_2, fillerItem());
         inventory.setItem(SLOT_CRAFT_3, fillerItem());
         inventory.setItem(SLOT_CRAFT_4, fillerItem());
         inventory.setItem(SLOT_CRAFT_RESULT, fillerItem());
         inventory.setItem(SLOT_CURSOR, fillerItem());
      }

      if (target != null) {
         inventory.setItem(SLOT_POTION_INFO, potionInfoItem(target));
         inventory.setItem(SLOT_PLAYER_INFO, playerInfoItem(target));
      } else {
         inventory.setItem(SLOT_POTION_INFO, fillerItem());
         inventory.setItem(SLOT_PLAYER_INFO, fillerItem());
      }
   }

   private ItemStack[] readCraftingInventory(Player target) {
      ItemStack[] crafting = new ItemStack[5];
      Inventory top = target.getOpenInventory().getTopInventory();
      if (top.getType() == org.bukkit.event.inventory.InventoryType.CRAFTING && top.getSize() >= 5) {
         ItemStack[] contents = top.getContents();
         for (int i = 0; i < 5 && i < contents.length; i++) {
            crafting[i] = contents[i];
         }
      }
      return crafting;
   }

   private void applyToOnlineInventory(Player target) {
      PlayerInventory playerInventory = target.getInventory();
      ItemStack[] contents = readContents();
      ItemStack[] armor = readArmor();
      playerInventory.setContents(fit(contents, playerInventory.getSize()));
      playerInventory.setArmorContents(fit(armor, 4));
      playerInventory.setItemInOffHand(cloneOrEmpty(readOffHand()));
      target.updateInventory();
   }

   private ItemStack[] readContents() {
      ItemStack[] contents = new ItemStack[36];
      int hotbarIndex = 0;
      for (int slot = 45; slot <= 53; slot++) {
         contents[hotbarIndex++] = cloneOrNull(inventory.getItem(slot));
      }
      int mainIndex = 9;
      for (int slot = 18; slot <= 44; slot++) {
         contents[mainIndex++] = cloneOrNull(inventory.getItem(slot));
      }
      return contents;
   }

   private ItemStack[] readArmor() {
      return new ItemStack[] {
         readArmorPiece(SLOT_BOOTS),
         readArmorPiece(SLOT_LEGGINGS),
         readArmorPiece(SLOT_CHESTPLATE),
         readArmorPiece(SLOT_HELMET)
      };
   }

   private ItemStack readArmorPiece(int slot) {
      ItemStack item = inventory.getItem(slot);
      if (isIconItem(item)) {
         return null;
      }
      return cloneOrNull(item);
   }

   private ItemStack readOffHand() {
      ItemStack offHand = inventory.getItem(SLOT_OFFHAND);
      return offHand == null ? ItemStack.empty() : offHand.clone();
   }

   private boolean inventoryChangedExternally() {
      if (onlineTarget == null || !onlineTarget.isOnline()) {
         return false;
      }
      // Normalize the same way as cacheTargetState (air → null) so empty stacks
      // are not treated as perpetual external changes that temp-lock the GUI.
      ItemStack[] contents = cloneArray(onlineTarget.getInventory().getContents(), 36);
      if (!arraysEqual(canEdit ? contents : hideItems(contents), cachedContents)) {
         return true;
      }
      ItemStack[] armor = cloneArray(onlineTarget.getInventory().getArmorContents(), 4);
      if (!arraysEqual(canEdit ? armor : hideItems(armor), cachedArmor)) {
         return true;
      }
      if (!itemsEqual(onlineTarget.getInventory().getItemInOffHand(), cachedOffHand)) {
         return true;
      }
      return !itemsEqual(onlineTarget.getItemOnCursor(), cachedCursor);
   }

   private void cacheTargetState() {
      if (onlineTarget == null || !onlineTarget.isOnline()) {
         cacheFromGui();
         return;
      }
      cachedContents = cloneArray(onlineTarget.getInventory().getContents(), 36);
      cachedArmor = cloneArray(onlineTarget.getInventory().getArmorContents(), 4);
      cachedOffHand = cloneOrNull(onlineTarget.getInventory().getItemInOffHand());
      cachedCursor = cloneOrNull(onlineTarget.getItemOnCursor());
   }

   private void cacheFromGui() {
      cachedContents = readContents();
      cachedArmor = readArmor();
      cachedOffHand = readOffHand();
      cachedCursor = inventory.getItem(SLOT_CURSOR);
   }

   private static ItemStack armorSlotItem(ItemStack[] armor, int index, Material placeholder, boolean editable) {
      ItemStack worn = armor.length > index ? armor[index] : null;
      if (worn != null && !worn.getType().isAir()) {
         return worn.clone();
      }
      if (!editable) {
         return null;
      }
      return iconItem(placeholder);
   }

   private static ItemStack iconItem(Material material) {
      ItemStack item = new ItemStack(material);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.getPersistentDataContainer().set(ICON_KEY, PersistentDataType.BYTE, (byte) 1);
         item.setItemMeta(meta);
      }
      return item;
   }

   private static boolean isIconItem(ItemStack item) {
      if (item == null || !item.hasItemMeta()) {
         return false;
      }
      return item.getItemMeta().getPersistentDataContainer().has(ICON_KEY, PersistentDataType.BYTE);
   }

   private static ItemStack fillerItem() {
      ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(" ");
         meta.getPersistentDataContainer().set(FILLER_KEY, PersistentDataType.BYTE, (byte) 1);
         item.setItemMeta(meta);
      }
      return item;
   }

   private static ItemStack enderButtonItem() {
      ItemStack item = new ItemStack(Material.ENDER_CHEST);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color("#00FC88Ender Chest"));
         item.setItemMeta(meta);
      }
      return item;
   }

   private ItemStack locationItem(Player target) {
      ItemStack item = new ItemStack(Material.MAP);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         org.bukkit.Location location = target.getLocation();
         meta.setDisplayName(LegacyColors.color("#00FC88Location"));
         List<String> lore = new ArrayList<>();
         lore.add(LegacyColors.color("#AAAAAAWorld: #FFFFFF" + location.getWorld().getName()));
         lore.add(LegacyColors.color("#AAAAAAX: #FFFFFF" + formatCoord(location.getX())));
         lore.add(LegacyColors.color("#AAAAAAY: #FFFFFF" + formatCoord(location.getY())));
         lore.add(LegacyColors.color("#AAAAAAZ: #FFFFFF" + formatCoord(location.getZ())));
         lore.add(LegacyColors.color("#AAAAAAPitch: #FFFFFF" + formatCoord(location.getPitch())));
         lore.add(LegacyColors.color("#AAAAAAYaw: #FFFFFF" + formatCoord(location.getYaw())));
         meta.setLore(lore);
         item.setItemMeta(meta);
      }
      return item;
   }

   private ItemStack potionInfoItem(Player target) {
      ItemStack item = new ItemStack(Material.POTION);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color("#00FC88Potion Effects"));
         List<String> lore = new ArrayList<>();
         if (target.getActivePotionEffects().isEmpty()) {
            lore.add(LegacyColors.color("#AAAAAANo active potion effects"));
         } else {
            for (PotionEffect effect : target.getActivePotionEffects()) {
               lore.add(LegacyColors.color("#FFFFFF" + effect.getType().getKey().getKey()
                  + " " + (effect.getAmplifier() + 1) + " (" + effect.getDuration() / 20 + "s)"));
            }
         }
         meta.setLore(lore);
         item.setItemMeta(meta);
      }
      return item;
   }

   private ItemStack playerInfoItem(Player target) {
      ItemStack item = new ItemStack(Material.BOOK);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color("#00FC88Information"));
         List<String> lore = new ArrayList<>();
         lore.add(LegacyColors.color("#AAAAAAHealth: #FFFFFF" + formatCoord(target.getHealth()) + "/" + formatCoord(target.getMaxHealth())));
         lore.add(LegacyColors.color("#AAAAAAHunger: #FFFFFF" + target.getFoodLevel()));
         lore.add(LegacyColors.color("#AAAAAASaturation: #FFFFFF" + target.getSaturation()));
         lore.add(LegacyColors.color("#AAAAAAExp: #FFFFFF" + target.getExp()));
         lore.add(LegacyColors.color("#AAAAAAGameMode: #FFFFFF" + target.getGameMode().name().toLowerCase()));
         lore.add(LegacyColors.color("#AAAAAAFlying: #FFFFFF" + target.getAllowFlight()));
         lore.add(LegacyColors.color("#AAAAAAUUID: #FFFFFF" + target.getUniqueId()));
         meta.setLore(lore);
         item.setItemMeta(meta);
      }
      return item;
   }

   private static ItemStack[] hideItems(ItemStack[] source) {
      ItemStack[] result = new ItemStack[source.length];
      for (int i = 0; i < source.length; i++) {
         ItemStack item = source[i];
         if (item == null || item.getType().isAir()) {
            result[i] = null;
            continue;
         }
         Material type = item.getType();
         if (type == Material.WRITTEN_BOOK || type.name().endsWith("SHULKER_BOX")) {
            ItemStack hidden = new ItemStack(type);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
               ItemMeta copy = hidden.getItemMeta();
               if (copy != null) {
                  if (meta.hasDisplayName()) {
                     copy.setDisplayName(meta.getDisplayName());
                  }
                  if (meta.hasLore()) {
                     copy.setLore(meta.getLore());
                  }
                  hidden.setItemMeta(copy);
               }
            }
            result[i] = hidden;
         } else {
            result[i] = item.clone();
         }
      }
      return result;
   }

   private static boolean itemsEqual(ItemStack left, ItemStack right) {
      boolean leftEmpty = left == null || left.getType().isAir() || left.getAmount() <= 0;
      boolean rightEmpty = right == null || right.getType().isAir() || right.getAmount() <= 0;
      if (leftEmpty || rightEmpty) {
         return leftEmpty && rightEmpty;
      }
      return left.isSimilar(right) && left.getAmount() == right.getAmount();
   }

   private static boolean arraysEqual(ItemStack[] left, ItemStack[] right) {
      if (left == null || right == null) {
         return left == right;
      }
      int length = Math.min(left.length, right.length);
      for (int i = 0; i < length; i++) {
         if (!itemsEqual(left[i], right[i])) {
            return false;
         }
      }
      return true;
   }

   private static ItemStack[] cloneArray(ItemStack[] source, int length) {
      ItemStack[] copy = new ItemStack[length];
      for (int i = 0; i < length && i < source.length; i++) {
         copy[i] = cloneOrNull(source[i]);
      }
      return copy;
   }

   private static ItemStack cloneOrNull(ItemStack item) {
      if (item == null || item.getType().isAir()) {
         return null;
      }
      return item.clone();
   }

   private static ItemStack cloneOrEmpty(ItemStack item) {
      if (item == null || item.getType().isAir()) {
         return ItemStack.empty();
      }
      return item.clone();
   }

   private static ItemStack[] fit(ItemStack[] source, int size) {
      ItemStack[] result = new ItemStack[size];
      for (int i = 0; i < size && i < source.length; i++) {
         result[i] = cloneOrNull(source[i]);
      }
      return result;
   }

   private static String formatCoord(double value) {
      return String.format(Locale.ROOT, "%.2f", value);
   }
}
