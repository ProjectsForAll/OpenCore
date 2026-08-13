package gg.drak.opendonut.worth;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.gui.RuntimeGuiSupport;
import gg.drak.opendonut.shop.virtual.ShopSellPriceLookup;
import skido.KKoOoOKoOK;

/**
 * Config-backed rules for worth lore injection and sell pricing.
 */
public final class WorthItemPolicy {
   private static final String SET_LORE_PATH = "worth.set-lore";
   private static final String RESPECT_METADATA_PATH = "worth.respect-metadata";
   private static final String WORTH_PREFIX = "Worth:";

   private static Method asBukkitCopyMethod;

   private WorthItemPolicy() {
   }

   /**
    * Shop sell price for this stack, or {@code null} to fall back to {@code itemprices.yml}.
    * Called from the patched {@link skido.Ko0o0KoOoOK#getPrice(ItemStack)} before the worth list.
    */
   public static Double shopSellPrice(ItemStack stack) {
      if (stack == null || stack.getType().isAir()) {
         return null;
      }
      if (RuntimeGuiSupport.isDecorativeFiller(stack)) {
         return null;
      }
      try {
         return ShopSellPriceLookup.unitMoneySellPrice(stack);
      } catch (RuntimeException ignored) {
         return null;
      }
   }

   /**
    * Whether {@link skido.Ko0o0KoOoOK#getPrice(ItemStack)} should return a price for this stack.
    */
   public static boolean shouldPriceItem(ItemStack stack) {
      if (stack == null || stack.getType().isAir()) {
         return false;
      }
      // Never price GUI-builder filler panes, even when metadata respect is disabled.
      if (RuntimeGuiSupport.isDecorativeFiller(stack)) {
         return false;
      }
      if (!isRespectMetadataEnabled()) {
         return true;
      }
      return hasBasicMetadata(stack);
   }

   /**
    * Guard for NMS worth-lore injection. When {@code worth.set-lore} is false, lore is only
    * applied/updated if the item already shows a Worth line.
    */
   public static boolean shouldApplyWorthLore(Object nmsItem) {
      if (nmsItem == null) {
         return false;
      }
      if (isSetLoreEnabled()) {
         return true;
      }
      ItemStack stack = toBukkit(nmsItem);
      return stack != null && hasWorthLore(stack);
   }

   public static boolean isSetLoreEnabled() {
      return config().map(config -> config.getBoolean(SET_LORE_PATH, true)).orElse(true);
   }

   public static boolean isRespectMetadataEnabled() {
      return config().map(config -> config.getBoolean(RESPECT_METADATA_PATH, true)).orElse(true);
   }

   public static boolean hasBasicMetadata(ItemStack stack) {
      if (stack == null || stack.getType().isAir()) {
         return false;
      }

      ItemStack baseline = new ItemStack(stack.getType());
      if (stack.getType() == Material.ENCHANTED_BOOK
         && stack.getItemMeta() instanceof EnchantmentStorageMeta storage
         && storage.hasStoredEnchants()) {
         ItemMeta baselineMeta = baseline.getItemMeta();
         if (baselineMeta instanceof EnchantmentStorageMeta baselineStorage) {
            for (Map.Entry<Enchantment, Integer> entry : storage.getStoredEnchants().entrySet()) {
               baselineStorage.addStoredEnchant(entry.getKey(), entry.getValue(), true);
            }
            baseline.setItemMeta(baselineStorage);
         }
      }

      return stack.isSimilar(baseline);
   }

   public static boolean hasWorthLore(ItemStack stack) {
      if (stack == null || !stack.hasItemMeta()) {
         return false;
      }
      ItemMeta meta = stack.getItemMeta();
      if (meta == null || !meta.hasLore()) {
         return false;
      }
      List<String> lore = meta.getLore();
      if (lore == null || lore.isEmpty()) {
         return false;
      }
      for (String line : lore) {
         if (line == null) {
            continue;
         }
         String stripped = ChatColor.stripColor(line).trim();
         if (stripped.startsWith(WORTH_PREFIX)) {
            return true;
         }
      }
      return false;
   }

   private static java.util.Optional<FileConfiguration> config() {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return java.util.Optional.empty();
      }
      return java.util.Optional.of(plugin.getConfig());
   }

   private static ItemStack toBukkit(Object nmsItem) {
      try {
         Method method = asBukkitCopy();
         if (method == null) {
            return null;
         }
         Object copy = method.invoke(null, nmsItem);
         return copy instanceof ItemStack itemStack ? itemStack : null;
      } catch (ReflectiveOperationException ignored) {
         return null;
      }
   }

   private static Method asBukkitCopy() throws ReflectiveOperationException {
      if (asBukkitCopyMethod != null) {
         return asBukkitCopyMethod;
      }

      Class<?> craftItemStackClass = KKoOoOKoOK.getCraftBukkitClass("inventory.CraftItemStack");
      Method fallback = null;
      for (Method method : craftItemStackClass.getMethods()) {
         if (!method.getName().equals("asBukkitCopy") || method.getParameterCount() != 1) {
            continue;
         }
         if (!ItemStack.class.isAssignableFrom(method.getReturnType())) {
            continue;
         }
         Class<?> parameterType = method.getParameterTypes()[0];
         if (parameterType.getName().endsWith("ItemStackTemplate")) {
            continue;
         }
         fallback = method;
         if (parameterType.getName().contains("world.item.ItemStack")) {
            asBukkitCopyMethod = method;
            return method;
         }
      }
      asBukkitCopyMethod = fallback;
      return fallback;
   }
}
