package gg.drak.opendonut.shop;

import gg.drak.opendonut.shop.virtual.VirtualProduct;
import gg.drak.opendonut.shop.virtual.VirtualShop;
import gg.drak.opendonut.shop.virtual.VirtualShopRegistry;
import gg.drak.opendonut.shop.virtual.VirtualShopStore;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

public final class ShopYamlStore {
   private ShopYamlStore() {
   }

   public static File getShopFolder() {
      return VirtualShopStore.getShopFolder();
   }

   public static File getShopFile(String shopId) {
      return VirtualShopStore.getShopFile(shopId);
   }

   public static List<String> listShopFiles() {
      return VirtualShopStore.listShopFiles();
   }

   public static Map<String, String> listCategoryToShopFile() {
      LinkedHashMap<String, String> shops = new LinkedHashMap<>();
      for (VirtualShop shop : VirtualShopRegistry.get().shops()) {
         shops.put(shop.categoryId().toLowerCase(Locale.ROOT), shop.shopId());
      }
      return shops;
   }

   public static List<String> listCategoryShops() {
      return new ArrayList<>(listCategoryToShopFile().values());
   }

   public static List<String> listCategoryIds() {
      return new ArrayList<>(listCategoryToShopFile().keySet());
   }

   public static String resolveShopId(String categoryOrShop) {
      if (categoryOrShop == null || categoryOrShop.isBlank()) {
         return null;
      }
      VirtualShop shop = VirtualShopRegistry.get().shop(categoryOrShop);
      return shop == null ? null : shop.shopId();
   }

   public static YamlConfiguration loadShop(String shopId) {
      return YamlConfiguration.loadConfiguration(getShopFile(shopId));
   }

   public static void saveShop(String shopId, YamlConfiguration config) throws IOException {
      config.save(getShopFile(shopId));
      VirtualShopRegistry.get().load();
   }

   public static void reloadRuntimeShop() {
      VirtualShopRegistry.get().load();
   }

   public static void pruneRemovedShops() {
      VirtualShopStore.pruneRemovedShops();
   }

   public static int getShopSize(String shopId) {
      return 54;
   }

   public static int getBackSlot(String shopId) {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      if (shop == null) {
         return 49;
      }
      return VirtualShopRegistry.get().layout(shop.layoutForPage(1)).backSlot();
   }

   public static ShopItemEntry getItemBySlot(String shopId, int slot) {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      if (shop == null) {
         return null;
      }
      VirtualProduct product = shop.productAt(1, slot);
      return product == null ? null : toEntry(product);
   }

   public static void removeItemAtSlot(String shopId, int slot) throws IOException {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      if (shop == null) {
         return;
      }
      VirtualProduct product = shop.productAt(1, slot);
      if (product != null) {
         shop.removeProduct(product.key());
         VirtualShopRegistry.get().save(shop);
      }
   }

   public static Map<String, ShopItemEntry> loadItems(String shopId) {
      LinkedHashMap<String, ShopItemEntry> loaded = new LinkedHashMap<>();
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      if (shop == null) {
         return loaded;
      }
      for (VirtualProduct product : shop.products().values()) {
         loaded.put(product.key(), toEntry(product));
      }
      return loaded;
   }

   public static void saveItem(String shopId, ShopItemEntry entry) throws IOException {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      if (shop == null) {
         throw new IOException("Unknown shop: " + shopId);
      }
      VirtualProduct product = shop.product(entry.key());
      if (product == null) {
         product = fromEntry(entry, shop);
      } else {
         applyEntry(product, entry);
      }
      shop.putProduct(product);
      VirtualShopRegistry.get().save(shop);
   }

   public static void removeItem(String shopId, String itemKey) throws IOException {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      if (shop == null) {
         return;
      }
      shop.removeProduct(itemKey);
      VirtualShopRegistry.get().save(shop);
   }

   public static String createItemKey(String shopId, int slot) {
      return ("slot_" + slot + "_" + System.currentTimeMillis()).toLowerCase(Locale.ROOT);
   }

   public static int findNextAvailableSlot(String shopId) {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      if (shop == null) {
         return 0;
      }
      boolean[] used = new boolean[VirtualShop.PRODUCT_SLOTS];
      for (VirtualProduct product : shop.normalProducts()) {
         if (product.page() == 1 && product.slot() >= 0 && product.slot() < used.length) {
            used[product.slot()] = true;
         }
      }
      for (int slot = 0; slot < used.length; slot++) {
         if (!used[slot]) {
            return slot;
         }
      }
      return -1;
   }

   public static List<ShopCategory> listEditorShops() {
      ArrayList<ShopCategory> shops = new ArrayList<>();
      for (VirtualShop shop : VirtualShopRegistry.get().listedShops()) {
         shops.add(toCategory(shop));
      }
      return shops;
   }

   public static ShopCategory getCategory(String shopId) {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      return shop == null ? null : toCategory(shop);
   }

   public static String getShopTitle(String shopId) {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      return shop == null ? shopId : shop.name();
   }

   public static boolean isShardShop(String shopId) {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      return shop != null && shop.defaultCurrency() == gg.drak.opendonut.shop.virtual.ShopEnums.ShopCurrency.SHARDS;
   }

   public static String capitalizeUnderscored(String id) {
      if (id == null || id.isBlank()) {
         return "";
      }
      String[] parts = id.split("_");
      StringBuilder builder = new StringBuilder();
      for (String part : parts) {
         if (part.isEmpty()) {
            continue;
         }
         if (builder.length() > 0) {
            builder.append(' ');
         }
         builder.append(Character.toUpperCase(part.charAt(0)));
         if (part.length() > 1) {
            builder.append(part.substring(1).toLowerCase(Locale.ROOT));
         }
      }
      return builder.toString();
   }

   public static String normalizeShopId(String rawId) {
      if (rawId == null) {
         return null;
      }
      String id = rawId.trim().toLowerCase(Locale.ROOT);
      if (!id.matches("[a-z0-9_]+")) {
         return null;
      }
      return id;
   }

   public static String createShop(String rawId) throws IOException {
      return VirtualShopRegistry.get().createShop(rawId).shopId();
   }

   public static void deleteShop(String shopId) throws IOException {
      VirtualShopRegistry.get().deleteShop(shopId);
   }

   public static void setCategoryName(String shopId, String name) throws IOException {
      VirtualShop shop = requireShop(shopId);
      shop.setName(name);
      persistCategory(shop);
      VirtualShopRegistry.get().save(shop);
   }

   public static void setCategoryLore(String shopId, List<String> lore) throws IOException {
      VirtualShop shop = requireShop(shopId);
      shop.setDescription(lore);
      persistCategory(shop);
      VirtualShopRegistry.get().save(shop);
   }

   public static void setCategoryMaterial(String shopId, String material) throws IOException {
      VirtualShop shop = requireShop(shopId);
      org.bukkit.Material matched = org.bukkit.Material.matchMaterial(material);
      shop.setIcon(matched == null ? org.bukkit.Material.CHEST : matched);
      persistCategory(shop);
      VirtualShopRegistry.get().save(shop);
   }

   public static void setCategorySlot(String shopId, int slot) throws IOException {
      VirtualShop shop = requireShop(shopId);
      shop.menuSlots().clear();
      shop.menuSlots().add(slot);
      persistCategory(shop);
      VirtualShopRegistry.get().save(shop);
   }

   public static void setShopSize(String shopId, int size) throws IOException {
      VirtualShop shop = requireShop(shopId);
      shop.setPages(Math.max(1, size / 45));
      VirtualShopRegistry.get().save(shop);
   }

   public static int nextShopSize(int current) {
      return current >= 54 ? 27 : current + 9;
   }

   public static ShopItemEntry fromItemStack(
      String key,
      int slot,
      ItemStack item,
      double price,
      String giveCommand
   ) {
      List<String> lore = new ArrayList<>(ShopItemMetadata.playerLoreOf(item));
      return new ShopItemEntry(
         key,
         item.getType().name(),
         slot,
         Math.max(1, item.getAmount()),
         price,
         ShopItemMetadata.displayNameOf(item),
         lore,
         giveCommand,
         ShopItemMetadata.encodeEnchantments(item),
         ShopItemMetadata.encodeEffects(item)
      );
   }

   private static VirtualShop requireShop(String shopId) throws IOException {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      if (shop == null) {
         throw new IOException("Unknown shop: " + shopId);
      }
      return shop;
   }

   private static void persistCategory(VirtualShop shop) throws IOException {
      int slot = shop.menuSlots().isEmpty() ? VirtualShopStore.findNextMenuSlot() : shop.menuSlots().get(0);
      VirtualShopStore.upsertCategory(
         shop.categoryId(),
         shop.shopId(),
         shop.icon().name(),
         slot,
         shop.name(),
         shop.description()
      );
   }

   private static ShopCategory toCategory(VirtualShop shop) {
      int slot = shop.menuSlots().isEmpty() ? -1 : shop.menuSlots().get(0);
      return new ShopCategory(
         shop.categoryId(),
         shop.shopId(),
         shop.icon().name(),
         slot,
         shop.name(),
         shop.description()
      );
   }

   private static ShopItemEntry toEntry(VirtualProduct product) {
      String command = product.commands().isEmpty() ? null : product.commands().get(0);
      return new ShopItemEntry(
         product.key(),
         product.material(),
         product.slot(),
         product.amount(),
         product.pricing().buy(),
         product.displayName(),
         product.lore(),
         command,
         product.enchantments(),
         product.effects()
      );
   }

   private static VirtualProduct fromEntry(ShopItemEntry entry, VirtualShop shop) {
      VirtualProduct product = new VirtualProduct();
      applyEntry(product, entry);
      product.setCurrency(shop.defaultCurrency());
      product.setPage(1);
      return product;
   }

   private static void applyEntry(VirtualProduct product, ShopItemEntry entry) {
      product.setKey(entry.key());
      product.setMaterial(entry.material());
      product.setSlot(entry.slot());
      product.setAmount(entry.amount());
      product.pricing().setBuy(entry.price());
      product.setDisplayName(entry.displayName());
      product.setLore(entry.lore());
      product.setEnchantments(entry.enchantments());
      product.setEffects(entry.effects());
      if (entry.giveCommand() != null && !entry.giveCommand().isBlank()) {
         product.setType(gg.drak.opendonut.shop.virtual.ShopEnums.ProductType.COMMAND);
         product.setCommands(List.of(entry.giveCommand()));
      } else {
         product.setType(gg.drak.opendonut.shop.virtual.ShopEnums.ProductType.ITEM);
      }
   }

   public record ShopItemEntry(
      String key,
      String material,
      int slot,
      int amount,
      double price,
      String displayName,
      List<String> lore,
      String giveCommand,
      List<String> enchantments,
      List<String> effects
   ) {
      public ShopItemEntry {
         lore = lore == null ? List.of() : List.copyOf(lore);
         enchantments = enchantments == null ? List.of() : List.copyOf(enchantments);
         effects = effects == null ? List.of() : List.copyOf(effects);
      }

      public ShopItemEntry withPrice(double newPrice) {
         return new ShopItemEntry(
            this.key,
            this.material,
            this.slot,
            this.amount,
            newPrice,
            this.displayName,
            this.lore,
            this.giveCommand,
            this.enchantments,
            this.effects
         );
      }

      public ShopItemEntry withGiveCommand(String command) {
         return new ShopItemEntry(
            this.key,
            this.material,
            this.slot,
            this.amount,
            this.price,
            this.displayName,
            this.lore,
            command,
            this.enchantments,
            this.effects
         );
      }

      public ShopItemEntry withSlot(int newSlot) {
         return new ShopItemEntry(
            this.key,
            this.material,
            newSlot,
            this.amount,
            this.price,
            this.displayName,
            this.lore,
            this.giveCommand,
            this.enchantments,
            this.effects
         );
      }

      public boolean hasItemMetadata() {
         return ShopItemMetadata.hasPersistentMetadata(this.displayName, this.enchantments, this.effects);
      }
   }

   public record ShopCategory(
      String categoryId,
      String shopId,
      String material,
      int slot,
      String name,
      List<String> lore
   ) {
      public ShopCategory {
         lore = lore == null ? List.of() : List.copyOf(lore);
      }
   }
}
