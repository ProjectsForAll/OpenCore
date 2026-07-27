package gg.drak.opendonut.shop;

import java.lang.reflect.Field;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import skido.KKKKoOoOK;
import skido.Ko0KKoOoOK;
import skido.oOKo0Ko0K;
import skido.oOKoOoOKoOK;
import skido.oOo0o0oOK;

/**
 * Ensures shop category buttons open the buy GUI with a full ItemStack template
 * when the shop product has name / enchant / effect metadata.
 */
public final class ShopBuyMetadataSupport {
   private static final Field BUTTONS_FIELD = findField(skido.KKo0o0oOK.class, "buttons");
   private static final Field PLAYER_FIELD = findField(skido.KKo0o0oOK.class, "player");
   private static final Field CURRENT_PAGE_FIELD = findField(oOo0o0oOK.class, "currentPage");

   private ShopBuyMetadataSupport() {
   }

   public static void rewriteBuyButtons(Ko0KKoOoOK shop) {
      if (shop == null) {
         return;
      }
      Player player = getPlayer(shop);
      if (player == null) {
         return;
      }

      int page = getInt(shop, CURRENT_PAGE_FIELD, 0);
      Map<String, oOKo0Ko0K.K> items = oOKo0Ko0K.getItemsForPage(page);
      if (items == null || items.isEmpty()) {
         return;
      }

      Map<Integer, oOKoOoOKoOK> buttons = getButtons(shop);
      for (oOKo0Ko0K.K item : items.values()) {
         if (!needsMetadataBuy(item)) {
            continue;
         }
         oOKoOoOKoOK button = buttons.get(item.slot);
         if (button == null) {
            continue;
         }
         ItemStack display = button.getItemStack();
         ItemStack template = buildTemplate(item, display);
         button.consumer(event -> {
            KKKKoOoOK buyGui = new KKKKoOoOK(player, template.clone(), item.amount, item.price, Ko0KKoOoOK.class);
            buyGui.open();
         });
         if (display != null) {
            button.item(display);
            shop.setItem(item.slot, display);
         }
      }
   }

   private static boolean needsMetadataBuy(oOKo0Ko0K.K item) {
      if (item == null) {
         return false;
      }
      if (item.name != null && !item.name.isBlank()) {
         return true;
      }
      if (item.hasEnchantments()) {
         return true;
      }
      return item.effects != null && !item.effects.isEmpty();
   }

   private static ItemStack buildTemplate(oOKo0Ko0K.K item, ItemStack display) {
      if (display != null && !display.getType().isAir()) {
         ItemStack clone = display.clone();
         clone.setAmount(1);
         if (clone.hasItemMeta()) {
            var meta = clone.getItemMeta();
            if (meta != null && meta.hasLore() && meta.getLore() != null) {
               java.util.ArrayList<String> cleaned = new java.util.ArrayList<>();
               for (String line : meta.getLore()) {
                  if (!ShopItemMetadata.isBuyPriceLore(line)) {
                     cleaned.add(line);
                  }
               }
               meta.setLore(cleaned.isEmpty() ? null : cleaned);
               clone.setItemMeta(meta);
            }
         }
         return clone;
      }

      Material material = item.material == null ? Material.STONE : item.material;
      java.util.ArrayList<String> enchantments = new java.util.ArrayList<>();
      if (item.enchantments != null) {
         item.enchantments.forEach((enchantment, level) ->
            enchantments.add(enchantment.getKey().getKey() + ":" + level)
         );
      }
      java.util.ArrayList<String> effects = new java.util.ArrayList<>();
      if (item.effects != null) {
         for (var effect : item.effects) {
            effects.add(effect.getType().getName() + ":" + effect.getDuration() + ":" + effect.getAmplifier());
         }
      }
      return ShopItemMetadata.buildPurchaseTemplate(material, item.name, item.lore, enchantments, effects);
   }

   @SuppressWarnings("unchecked")
   private static Map<Integer, oOKoOoOKoOK> getButtons(Ko0KKoOoOK shop) {
      try {
         Object value = BUTTONS_FIELD.get(shop);
         return value instanceof Map<?, ?> map ? (Map<Integer, oOKoOoOKoOK>) map : Map.of();
      } catch (ReflectiveOperationException exception) {
         return Map.of();
      }
   }

   private static Player getPlayer(Ko0KKoOoOK shop) {
      try {
         Object value = PLAYER_FIELD.get(shop);
         return value instanceof Player player ? player : null;
      } catch (ReflectiveOperationException exception) {
         return null;
      }
   }

   private static int getInt(Object target, Field field, int fallback) {
      if (field == null) {
         return fallback;
      }
      try {
         return field.getInt(target);
      } catch (ReflectiveOperationException exception) {
         return fallback;
      }
   }

   private static Field findField(Class<?> type, String name) {
      Class<?> current = type;
      while (current != null) {
         try {
            Field field = current.getDeclaredField(name);
            field.setAccessible(true);
            return field;
         } catch (NoSuchFieldException ignored) {
            current = current.getSuperclass();
         }
      }
      return null;
   }
}
