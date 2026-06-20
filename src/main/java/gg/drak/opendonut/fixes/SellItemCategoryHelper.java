package gg.drak.opendonut.fixes;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import skido.KKoOK;
import skido.Ko0o0KoOoOK;
import skido.o0o0Ko0K;
import skido.o0oOoOo0KoOK;

/**
 * Computes per-category sell totals for sell-axe chest sales so they count toward sell multi.
 */
final class SellItemCategoryHelper {
   private static final Method GET_ITEM_CATEGORY;

   static {
      Method method = null;
      try {
         method = o0o0Ko0K.class.getDeclaredMethod("getItemCategory", Material.class);
         method.setAccessible(true);
      } catch (ReflectiveOperationException ignored) {
      }
      GET_ITEM_CATEGORY = method;
   }

   private SellItemCategoryHelper() {
   }

   static Map<String, Double> totalsForContainer(Inventory inventory, Player player) {
      Map<String, Double> totals = new HashMap<>();
      if (inventory == null) {
         return totals;
      }

      Ko0o0KoOoOK prices = Ko0o0KoOoOK.getInstance();
      o0o0Ko0K categoryHelper = new o0o0Ko0K(player);

      for (ItemStack stack : inventory.getContents()) {
         accumulateStack(totals, stack, prices, categoryHelper, player);
      }
      return totals;
   }

   private static void accumulateStack(
      Map<String, Double> totals, ItemStack stack, Ko0o0KoOoOK prices, o0o0Ko0K categoryHelper, Player player
   ) {
      if (stack == null || stack.getType().isAir()) {
         return;
      }

      if (isShulkerBox(stack.getType())) {
         if (stack.getItemMeta() instanceof BlockStateMeta blockStateMeta
            && blockStateMeta.getBlockState() instanceof ShulkerBox shulkerBox) {
            for (ItemStack inner : shulkerBox.getInventory().getContents()) {
               accumulateStack(totals, inner, prices, categoryHelper, player);
            }
         }
         return;
      }

      Double unitPrice = prices.getPrice(stack);
      if (unitPrice == null || unitPrice <= 0.0) {
         return;
      }

      double value = unitPrice * stack.getAmount();
      String category = resolveCategory(stack.getType(), categoryHelper);
      totals.merge(category, value, Double::sum);
   }

   private static boolean isShulkerBox(Material material) {
      return material != null && material.name().contains("SHULKER_BOX");
   }

   private static String resolveCategory(Material material, o0o0Ko0K categoryHelper) {
      if (GET_ITEM_CATEGORY != null) {
         try {
            return (String)GET_ITEM_CATEGORY.invoke(categoryHelper, material);
         } catch (ReflectiveOperationException ignored) {
         }
      }
      return KKoOK.CATEGORY_BLOCKS;
   }

   static boolean isSellAxe(ItemStack item) {
      return o0oOoOo0KoOK.isAmethystSellAxe(item);
   }
}
