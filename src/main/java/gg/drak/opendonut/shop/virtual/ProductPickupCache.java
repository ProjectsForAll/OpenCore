package gg.drak.opendonut.shop.virtual;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class ProductPickupCache {
   private static final NamespacedKey KEY = new NamespacedKey("opendonut", "picked_product");
   private static final Map<UUID, PickedProduct> CACHE = new ConcurrentHashMap<>();

   private ProductPickupCache() {
   }

   public static ItemStack tag(ItemStack preview, String shopId, VirtualProduct product) {
      UUID id = UUID.randomUUID();
      CACHE.put(id, new PickedProduct(shopId, product.copy()));
      ItemStack tagged = preview.clone();
      ItemMeta meta = tagged.getItemMeta();
      if (meta != null) {
         meta.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, id.toString());
         tagged.setItemMeta(meta);
      }
      return tagged;
   }

   public static PickedProduct peek(ItemStack item) {
      UUID id = idOf(item);
      return id == null ? null : CACHE.get(id);
   }

   public static PickedProduct take(ItemStack item) {
      UUID id = idOf(item);
      if (id == null) {
         return null;
      }
      return CACHE.remove(id);
   }

   public static boolean isPicked(ItemStack item) {
      return peek(item) != null;
   }

   private static UUID idOf(ItemStack item) {
      if (item == null || !item.hasItemMeta()) {
         return null;
      }
      String raw = item.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
      if (raw == null) {
         return null;
      }
      try {
         return UUID.fromString(raw);
      } catch (IllegalArgumentException ignored) {
         return null;
      }
   }

   public record PickedProduct(String shopId, VirtualProduct product) {
   }
}
