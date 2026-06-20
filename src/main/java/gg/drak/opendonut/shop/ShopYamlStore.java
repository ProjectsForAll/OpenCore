package gg.drak.opendonut.shop;

import gg.drak.opendonut.DonutSMPCore;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import skido.oOKo0Ko0K;

public final class ShopYamlStore {
   private static final String SHOP_FOLDER = "guis/shop";

   private ShopYamlStore() {
   }

   public static File getShopFolder() {
      File folder = new File(DonutSMPCore.getInstance().getDataFolder(), SHOP_FOLDER);
      if (!folder.exists()) {
         folder.mkdirs();
      }
      return folder;
   }

   public static File getShopFile(String shopId) {
      return new File(getShopFolder(), shopId.endsWith(".yml") ? shopId : shopId + ".yml");
   }

   public static List<String> listShopFiles() {
      File[] files = getShopFolder().listFiles((dir, name) -> name.endsWith(".yml"));
      if (files == null) {
         return Collections.emptyList();
      }
      ArrayList<String> ids = new ArrayList<>();
      for (File file : files) {
         ids.add(file.getName().replace(".yml", ""));
      }
      Collections.sort(ids);
      return ids;
   }

   public static List<String> listCategoryShops() {
      YamlConfiguration main = YamlConfiguration.loadConfiguration(getShopFile("shopgui"));
      ConfigurationSection categories = main.getConfigurationSection("categories");
      LinkedHashMap<String, String> shops = new LinkedHashMap<>();
      if (categories != null) {
         for (String key : categories.getKeys(false)) {
            String shopFile = categories.getString(key + ".shop-file");
            if (shopFile == null || shopFile.isBlank()) {
               shopFile = key + "shop.yml";
            }
            shops.put(key, shopFile.replace(".yml", ""));
         }
      }
      for (String file : listShopFiles()) {
         if (!"shopgui".equals(file)) {
            shops.putIfAbsent(file.replace("shop", ""), file);
         }
      }
      return new ArrayList<>(shops.values());
   }

   public static YamlConfiguration loadShop(String shopId) {
      return YamlConfiguration.loadConfiguration(getShopFile(shopId));
   }

   public static void saveShop(String shopId, YamlConfiguration config) throws IOException {
      config.save(getShopFile(shopId));
   }

   public static void reloadRuntimeShop() {
      oOKo0Ko0K.reload();
      skido.o0KoOKo0K.reload();
   }

   public static int getShopSize(String shopId) {
      return loadShop(shopId).getInt("size", 27);
   }

   public static int getBackSlot(String shopId) {
      return loadShop(shopId).getInt("back.slot", 18);
   }

   public static ShopItemEntry getItemBySlot(String shopId, int slot) {
      for (ShopItemEntry entry : loadItems(shopId).values()) {
         if (entry.slot() == slot) {
            return entry;
         }
      }
      return null;
   }

   public static void removeItemAtSlot(String shopId, int slot) throws IOException {
      ShopItemEntry entry = getItemBySlot(shopId, slot);
      if (entry != null) {
         removeItem(shopId, entry.key());
      }
   }

   public static Map<String, ShopItemEntry> loadItems(String shopId) {
      YamlConfiguration config = loadShop(shopId);
      ConfigurationSection items = config.getConfigurationSection("items");
      LinkedHashMap<String, ShopItemEntry> loaded = new LinkedHashMap<>();
      if (items == null) {
         return loaded;
      }

      for (String key : items.getKeys(false)) {
         ConfigurationSection section = items.getConfigurationSection(key);
         if (section == null) {
            continue;
         }
         loaded.put(
            key,
            new ShopItemEntry(
               key,
               section.getString("material", "STONE"),
               section.getInt("slot", 0),
               section.getInt("amount", 1),
               section.getDouble("price", 0.0D),
               section.getString("name"),
               section.getStringList("lore"),
               section.getString("give-command")
            )
         );
      }
      return loaded;
   }

   public static void saveItem(String shopId, ShopItemEntry entry) throws IOException {
      YamlConfiguration config = loadShop(shopId);
      String path = "items." + entry.key();
      config.set(path + ".material", entry.material());
      config.set(path + ".slot", entry.slot());
      config.set(path + ".amount", entry.amount());
      config.set(path + ".price", entry.price());
      if (entry.displayName() != null && !entry.displayName().isBlank()) {
         config.set(path + ".name", entry.displayName());
      } else {
         config.set(path + ".name", null);
      }
      config.set(path + ".lore", entry.lore());
      if (entry.giveCommand() != null && !entry.giveCommand().isBlank()) {
         config.set(path + ".give-command", entry.giveCommand());
      } else {
         config.set(path + ".give-command", null);
      }
      saveShop(shopId, config);
   }

   public static void removeItem(String shopId, String itemKey) throws IOException {
      YamlConfiguration config = loadShop(shopId);
      config.set("items." + itemKey, null);
      saveShop(shopId, config);
   }

   public static String createItemKey(String shopId, int slot) {
      return ("slot_" + slot + "_" + System.currentTimeMillis()).toLowerCase(Locale.ROOT);
   }

   public record ShopItemEntry(
      String key,
      String material,
      int slot,
      int amount,
      double price,
      String displayName,
      List<String> lore,
      String giveCommand
   ) {
      public ShopItemEntry withPrice(double newPrice) {
         return new ShopItemEntry(this.key, this.material, this.slot, this.amount, newPrice, this.displayName, this.lore, this.giveCommand);
      }

      public ShopItemEntry withGiveCommand(String command) {
         return new ShopItemEntry(this.key, this.material, this.slot, this.amount, this.price, this.displayName, this.lore, command);
      }
   }
}
