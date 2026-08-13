package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.shop.virtual.ShopEnums.ProductType;
import gg.drak.opendonut.shop.virtual.ShopEnums.ShopCurrency;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Resolves the money sell price of an item from loaded virtual shops.
 * Shop prices always win over {@code itemprices.yml} when a matching product can be sold.
 */
public final class ShopSellPriceLookup {
   private ShopSellPriceLookup() {
   }

   /**
    * Unit money sell price for {@code stack}, or {@code null} if no shop lists a sell price.
    * Prefers NBT-strict products over material-only matches.
    */
   public static Double unitMoneySellPrice(ItemStack stack) {
      if (stack == null || stack.getType().isAir()) {
         return null;
      }
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin != null && !plugin.isFeatureEnabled("features.shop-enabled")) {
         return null;
      }

      VirtualShopRegistry registry = VirtualShopRegistry.get();
      Map<UUID, ShopRuntimeState.ProductState> productStates = registry.state().products();
      Double materialPrice = null;
      Material type = stack.getType();

      for (VirtualShop shop : registry.shops()) {
         for (VirtualProduct product : shop.products().values()) {
            if (!isMoneySellableItem(product) || !sameMaterial(product, type)) {
               continue;
            }
            if (!ShopTransactionService.matches(product, stack)) {
               continue;
            }
            double unit = product.pricing().currentSell(productStates.get(product.uuid()));
            if (unit < 0.0D) {
               continue;
            }
            if (product.compareNbt()) {
               return unit;
            }
            if (materialPrice == null) {
               materialPrice = unit;
            }
         }
      }
      return materialPrice;
   }

   private static boolean isMoneySellableItem(VirtualProduct product) {
      return product.type() == ProductType.ITEM
         && product.currency() == ShopCurrency.MONEY
         && product.pricing().canSell();
   }

   private static boolean sameMaterial(VirtualProduct product, Material type) {
      Material matched = Material.matchMaterial(product.material());
      return matched == type;
   }
}
