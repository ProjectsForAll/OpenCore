package gg.drak.opendonut.crates;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class RewardItemSerializer {
   private RewardItemSerializer() {
   }

   public static Map<String, Object> toRewardMap(ItemStack item) {
      if (item == null || item.getType().isAir()) {
         return Map.of(
            "material", Material.GRAY_STAINED_GLASS_PANE.name(),
            "display-name", " ",
            "lore", List.of("#AAAAAAFiller slot")
         );
      }

      HashMap<String, Object> map = new HashMap<>();
      map.put("material", item.getType().name());
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         if (meta.hasDisplayName()) {
            map.put("display-name", meta.getDisplayName());
         }
         if (meta.hasLore() && meta.getLore() != null && !meta.getLore().isEmpty()) {
            map.put("lore", new ArrayList<>(meta.getLore()));
         }
         if (!meta.getEnchants().isEmpty()) {
            ArrayList<String> enchants = new ArrayList<>();
            for (Map.Entry<Enchantment, Integer> entry : meta.getEnchants().entrySet()) {
               enchants.add(entry.getKey().getKey().getKey().toUpperCase(Locale.ROOT) + ":" + entry.getValue());
            }
            map.put("enchants", enchants);
         }
         if (!meta.getItemFlags().isEmpty()) {
            ArrayList<String> flags = new ArrayList<>();
            for (ItemFlag flag : meta.getItemFlags()) {
               flags.add(flag.name());
            }
            map.put("flags", flags);
         }
      }
      return map;
   }

   public static Map<String, Object> fillerMap(String loreLine) {
      return Map.of(
         "material", Material.GRAY_STAINED_GLASS_PANE.name(),
         "display-name", " ",
         "lore", loreLine == null ? List.of("#AAAAAAFiller slot") : List.of(loreLine)
      );
   }
}
