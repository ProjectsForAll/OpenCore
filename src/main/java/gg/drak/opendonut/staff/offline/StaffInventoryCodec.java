package gg.drak.opendonut.staff.offline;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Base64;
import org.bukkit.inventory.ItemStack;

final class StaffInventoryCodec {
   private StaffInventoryCodec() {
   }

   static String serializeItems(ItemStack[] items) {
      if (items == null) {
         return "";
      }
      try {
         ByteArrayOutputStream bytes = new ByteArrayOutputStream();
         try (DataOutputStream data = new DataOutputStream(bytes)) {
            data.writeInt(items.length);
            for (ItemStack item : items) {
               writeItem(data, item);
            }
         }
         return Base64.getEncoder().encodeToString(bytes.toByteArray());
      } catch (IOException exception) {
         return "";
      }
   }

   static ItemStack[] deserializeItems(String encoded, int length) {
      ItemStack[] items = new ItemStack[length];
      if (encoded == null || encoded.isBlank()) {
         return items;
      }
      try {
         byte[] raw = Base64.getDecoder().decode(encoded);
         try (DataInputStream data = new DataInputStream(new ByteArrayInputStream(raw))) {
            int size = data.readInt();
            for (int index = 0; index < length; index++) {
               items[index] = index < size ? readItem(data) : null;
            }
            return items;
         }
      } catch (IOException | IllegalArgumentException exception) {
         return items;
      }
   }

   static String serializeItem(ItemStack item) {
      try {
         ByteArrayOutputStream bytes = new ByteArrayOutputStream();
         try (DataOutputStream data = new DataOutputStream(bytes)) {
            writeItem(data, item);
         }
         return Base64.getEncoder().encodeToString(bytes.toByteArray());
      } catch (IOException exception) {
         return "";
      }
   }

   static ItemStack deserializeItem(String encoded) {
      if (encoded == null || encoded.isBlank()) {
         return ItemStack.empty();
      }
      try {
         byte[] raw = Base64.getDecoder().decode(encoded);
         try (DataInputStream data = new DataInputStream(new ByteArrayInputStream(raw))) {
            return readItem(data);
         }
      } catch (IOException | IllegalArgumentException exception) {
         return ItemStack.empty();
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

   private static ItemStack readItem(DataInputStream data) throws IOException {
      int length = data.readInt();
      if (length <= 0) {
         return null;
      }
      byte[] bytes = data.readNBytes(length);
      return ItemStack.deserializeBytes(bytes);
   }
}
