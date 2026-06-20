package gg.drak.opendonut.inventorybackup;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class InventorySnapshot {
   private final List<ItemStack> contents;
   private final List<ItemStack> armor;
   private final ItemStack offHand;
   private final int level;
   private final float exp;
   private final int totalExperience;

   private InventorySnapshot(
      List<ItemStack> contents,
      List<ItemStack> armor,
      ItemStack offHand,
      int level,
      float exp,
      int totalExperience
   ) {
      this.contents = contents;
      this.armor = armor;
      this.offHand = offHand;
      this.level = level;
      this.exp = exp;
      this.totalExperience = totalExperience;
   }

   public static InventorySnapshot capture(Player player) {
      PlayerInventory inventory = player.getInventory();
      return new InventorySnapshot(
         cloneList(inventory.getContents()),
         cloneList(inventory.getArmorContents()),
         cloneItem(inventory.getItemInOffHand()),
         player.getLevel(),
         player.getExp(),
         player.getTotalExperience()
      );
   }

   public void applyItems(Player player) {
      PlayerInventory inventory = player.getInventory();
      inventory.setContents(toArray(contents, inventory.getSize()));
      inventory.setArmorContents(toArray(armor, 4));
      inventory.setItemInOffHand(offHand == null ? ItemStack.empty() : offHand.clone());
   }

   public void applyExperience(Player player) {
      player.setTotalExperience(totalExperience);
   }

   public int totalExperience() {
      return totalExperience;
   }

   public int level() {
      return level;
   }

   public int itemCount() {
      int count = 0;
      count += countItems(contents);
      count += countItems(armor);
      if (offHand != null && !offHand.isEmpty()) {
         count++;
      }
      return count;
   }

   private static int countItems(List<ItemStack> items) {
      int count = 0;
      for (ItemStack item : items) {
         if (item != null && !item.isEmpty()) {
            count++;
         }
      }
      return count;
   }

   public String serialize() throws IOException {
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      try (DataOutputStream data = new DataOutputStream(output)) {
         writeItems(data, contents);
         writeItems(data, armor);
         writeItem(data, offHand);
         data.writeInt(level);
         data.writeFloat(exp);
         data.writeInt(totalExperience);
      }
      return Base64.getEncoder().encodeToString(output.toByteArray());
   }

   public static InventorySnapshot deserialize(String encoded) throws IOException {
      if (encoded == null || encoded.isBlank()) {
         return null;
      }
      byte[] bytes = Base64.getDecoder().decode(encoded);
      try (DataInputStream data = new DataInputStream(new ByteArrayInputStream(bytes))) {
         List<ItemStack> contents = readItems(data);
         List<ItemStack> armor = readItems(data);
         ItemStack offHand = readItem(data);
         int level = data.readInt();
         float exp = data.readFloat();
         int totalExperience = data.readInt();
         return new InventorySnapshot(contents, armor, offHand, level, exp, totalExperience);
      }
   }

   private static void writeItems(DataOutputStream data, List<ItemStack> items) throws IOException {
      data.writeInt(items.size());
      for (ItemStack item : items) {
         writeItem(data, item);
      }
   }

   private static void writeItem(DataOutputStream data, ItemStack item) throws IOException {
      if (item == null || item.isEmpty()) {
         data.writeInt(0);
         return;
      }
      byte[] bytes = item.serializeAsBytes();
      data.writeInt(bytes.length);
      data.write(bytes);
   }

   private static List<ItemStack> readItems(DataInputStream data) throws IOException {
      int size = data.readInt();
      ArrayList<ItemStack> items = new ArrayList<>(size);
      for (int i = 0; i < size; i++) {
         items.add(readItem(data));
      }
      return items;
   }

   private static ItemStack readItem(DataInputStream data) throws IOException {
      int length = data.readInt();
      if (length <= 0) {
         return ItemStack.empty();
      }
      byte[] bytes = data.readNBytes(length);
      return ItemStack.deserializeBytes(bytes);
   }

   private static List<ItemStack> cloneList(ItemStack[] items) {
      ArrayList<ItemStack> list = new ArrayList<>(items.length);
      for (ItemStack item : items) {
         list.add(cloneItem(item));
      }
      return list;
   }

   private static ItemStack cloneItem(ItemStack item) {
      if (item == null || item.isEmpty()) {
         return ItemStack.empty();
      }
      return item.clone();
   }

   private static ItemStack[] toArray(List<ItemStack> items, int size) {
      ItemStack[] array = new ItemStack[size];
      for (int i = 0; i < size; i++) {
         if (i < items.size()) {
            ItemStack item = items.get(i);
            array[i] = item == null || item.isEmpty() ? null : item.clone();
         }
      }
      return array;
   }
}
