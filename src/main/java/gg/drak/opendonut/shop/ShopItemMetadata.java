package gg.drak.opendonut.shop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Helpers for persisting and rebuilding shop item enchantments / potion effects.
 */
public final class ShopItemMetadata {
   private ShopItemMetadata() {
   }

   public static List<String> encodeEnchantments(ItemStack item) {
      ArrayList<String> encoded = new ArrayList<>();
      if (item == null) {
         return encoded;
      }
      for (Map.Entry<Enchantment, Integer> entry : item.getEnchantments().entrySet()) {
         encoded.add(enchantKey(entry.getKey()) + ":" + entry.getValue());
      }
      return encoded;
   }

   public static List<String> encodeEffects(ItemStack item) {
      ArrayList<String> encoded = new ArrayList<>();
      if (item == null || !(item.getItemMeta() instanceof PotionMeta potionMeta)) {
         return encoded;
      }
      for (PotionEffect effect : potionMeta.getCustomEffects()) {
         PotionEffectType type = effect.getType();
         if (type == null) {
            continue;
         }
         encoded.add(type.getName() + ":" + effect.getDuration() + ":" + effect.getAmplifier());
      }
      return encoded;
   }

   public static String displayNameOf(ItemStack item) {
      if (item == null || !item.hasItemMeta()) {
         return null;
      }
      ItemMeta meta = item.getItemMeta();
      if (meta == null || !meta.hasDisplayName()) {
         return null;
      }
      String name = meta.getDisplayName();
      return name == null || name.isBlank() ? null : name;
   }

   public static List<String> playerLoreOf(ItemStack item) {
      if (item == null || !item.hasItemMeta()) {
         return List.of();
      }
      ItemMeta meta = item.getItemMeta();
      if (meta == null || !meta.hasLore() || meta.getLore() == null) {
         return List.of();
      }
      ArrayList<String> lore = new ArrayList<>();
      for (String line : meta.getLore()) {
         if (line != null && !isBuyPriceLore(line)) {
            lore.add(line);
         }
      }
      return lore;
   }

   public static boolean isBuyPriceLore(String line) {
      if (line == null) {
         return false;
      }
      String plain = org.bukkit.ChatColor.stripColor(line);
      if (plain == null) {
         return false;
      }
      String lower = plain.toLowerCase(Locale.ROOT);
      return lower.contains("buy price") || lower.contains("%price%");
   }

   public static ItemStack buildPurchaseTemplate(
      Material material,
      String displayName,
      List<String> lore,
      List<String> enchantments,
      List<String> effects
   ) {
      ItemStack item = new ItemStack(material == null ? Material.STONE : material);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         if (displayName != null && !displayName.isBlank()) {
            meta.setDisplayName(displayName);
         }
         ArrayList<String> cleanLore = new ArrayList<>();
         if (lore != null) {
            for (String line : lore) {
               if (line != null && !isBuyPriceLore(line)) {
                  cleanLore.add(line);
               }
            }
         }
         meta.setLore(cleanLore.isEmpty() ? null : cleanLore);
         if (meta instanceof PotionMeta potionMeta && effects != null) {
            for (String encoded : effects) {
               PotionEffect effect = parseEffect(encoded);
               if (effect != null) {
                  potionMeta.addCustomEffect(effect, true);
               }
            }
         }
         item.setItemMeta(meta);
      }

      if (enchantments != null) {
         for (String encoded : enchantments) {
            Map.Entry<Enchantment, Integer> entry = parseEnchantment(encoded);
            if (entry != null) {
               item.addUnsafeEnchantment(entry.getKey(), entry.getValue());
            }
         }
      }
      return item;
   }

   public static boolean hasPersistentMetadata(
      String displayName,
      List<String> enchantments,
      List<String> effects
   ) {
      if (displayName != null && !displayName.isBlank()) {
         return true;
      }
      if (enchantments != null && !enchantments.isEmpty()) {
         return true;
      }
      return effects != null && !effects.isEmpty();
   }

   private static String enchantKey(Enchantment enchantment) {
      if (enchantment.getKey() != null) {
         return enchantment.getKey().getKey().toLowerCase(Locale.ROOT);
      }
      return enchantment.getName().toLowerCase(Locale.ROOT);
   }

   private static Map.Entry<Enchantment, Integer> parseEnchantment(String encoded) {
      if (encoded == null || encoded.isBlank()) {
         return null;
      }
      String[] parts = encoded.split(":");
      if (parts.length != 2) {
         return null;
      }
      try {
         Enchantment enchantment = Enchantment.getByKey(org.bukkit.NamespacedKey.minecraft(parts[0].toLowerCase(Locale.ROOT)));
         if (enchantment == null) {
            enchantment = Enchantment.getByName(parts[0].toUpperCase(Locale.ROOT));
         }
         if (enchantment == null) {
            return null;
         }
         return Map.entry(enchantment, Integer.parseInt(parts[1]));
      } catch (IllegalArgumentException ignored) {
         return null;
      }
   }

   private static PotionEffect parseEffect(String encoded) {
      if (encoded == null || encoded.isBlank()) {
         return null;
      }
      String[] parts = encoded.split(":");
      if (parts.length != 3) {
         return null;
      }
      try {
         PotionEffectType type = PotionEffectType.getByName(parts[0]);
         if (type == null) {
            return null;
         }
         return new PotionEffect(type, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
      } catch (IllegalArgumentException ignored) {
         return null;
      }
   }

   public static Map<Enchantment, Integer> decodeEnchantments(List<String> encoded) {
      LinkedHashMap<Enchantment, Integer> map = new LinkedHashMap<>();
      if (encoded == null) {
         return map;
      }
      for (String line : encoded) {
         Map.Entry<Enchantment, Integer> entry = parseEnchantment(line);
         if (entry != null) {
            map.put(entry.getKey(), entry.getValue());
         }
      }
      return map;
   }
}
