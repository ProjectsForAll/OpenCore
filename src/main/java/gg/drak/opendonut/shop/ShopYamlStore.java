package gg.drak.opendonut.shop;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.gui.GuiLayout;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import skido.o0KoOKo0K;
import skido.o0oOKKKoOK;
import skido.o0oOo0o0oOK;
import skido.oOKo0Ko0K;
import skido.oOo0KoOK;
import skido.oOoOo0o0K;

public final class ShopYamlStore {
   private static final String SHOP_FOLDER = "guis/shop";
   private static final String REMOVED_FILE = "removed.yml";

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

   public static Map<String, String> listCategoryToShopFile() {
      YamlConfiguration main = YamlConfiguration.loadConfiguration(getShopFile("shopgui"));
      ConfigurationSection categories = main.getConfigurationSection("categories");
      LinkedHashMap<String, String> shops = new LinkedHashMap<>();
      if (categories != null) {
         for (String key : categories.getKeys(false)) {
            String shopFile = categories.getString(key + ".shop-file");
            if (shopFile == null || shopFile.isBlank()) {
               shopFile = key + "shop.yml";
            }
            shops.put(key.toLowerCase(Locale.ROOT), shopFile.replace(".yml", ""));
         }
      }
      for (String file : listShopFiles()) {
         if (!"shopgui".equals(file)) {
            shops.putIfAbsent(file.replace("shop", "").toLowerCase(Locale.ROOT), file);
         }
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
      String key = categoryOrShop.toLowerCase(Locale.ROOT).replace(".yml", "");
      Map<String, String> categories = listCategoryToShopFile();
      if (categories.containsKey(key)) {
         return categories.get(key);
      }
      if (listShopFiles().contains(key)) {
         return key;
      }
      if (listShopFiles().contains(key + "shop")) {
         return key + "shop";
      }
      return null;
   }

   public static YamlConfiguration loadShop(String shopId) {
      return YamlConfiguration.loadConfiguration(getShopFile(shopId));
   }

   public static void saveShop(String shopId, YamlConfiguration config) throws IOException {
      config.save(getShopFile(shopId));
   }

   public static void reloadRuntimeShop() {
      // /shop reads oOo0KoOK (shopgui.yml categories). Individual category GUIs
      // are the other loaders — the same set DonutSMPCore uses on plugin reload.
      loadShopRuntime(oOo0KoOK::load);
      loadShopRuntime(o0oOo0o0oOK::load);
      loadShopRuntime(oOKo0Ko0K::load);
      loadShopRuntime(o0KoOKo0K::load);
      loadShopRuntime(o0oOKKKoOK::load);
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin != null && plugin.isFeatureEnabled("features.shards-enabled")) {
         loadShopRuntime(oOoOo0o0K::load);
      }
      pruneRemovedShops();
   }

   private static void loadShopRuntime(Runnable loader) {
      try {
         loader.run();
      } catch (RuntimeException exception) {
         DonutSMPCore plugin = DonutSMPCore.getInstance();
         if (plugin != null) {
            plugin.getLogger().warning("[OpenDonut] Shop reload failed: " + exception.getMessage());
         }
      }
   }

   /**
    * Default shop classes copy missing YAML back from the jar. Delete those
    * restores so removed shops stay gone after /shopeditor and plugin reload.
    */
   public static void pruneRemovedShops() {
      for (String shopId : loadRemovedShopIds()) {
         File file = getShopFile(shopId);
         if (file.exists()) {
            try {
               deleteShopFile(file);
            } catch (IOException ignored) {
            }
         }
      }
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
               section.getString("give-command"),
               section.getStringList("enchantments"),
               section.getStringList("effects")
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
      if (entry.enchantments() != null && !entry.enchantments().isEmpty()) {
         config.set(path + ".enchantments", entry.enchantments());
      } else {
         config.set(path + ".enchantments", null);
      }
      if (entry.effects() != null && !entry.effects().isEmpty()) {
         config.set(path + ".effects", entry.effects());
      } else {
         config.set(path + ".effects", null);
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

   public static int findNextAvailableSlot(String shopId) {
      int size = getShopSize(shopId);
      int backSlot = getBackSlot(shopId);
      Map<String, ShopItemEntry> items = loadItems(shopId);
      boolean[] used = new boolean[size];
      for (ShopItemEntry entry : items.values()) {
         if (entry.slot() >= 0 && entry.slot() < size) {
            used[entry.slot()] = true;
         }
      }
      used[backSlot] = true;
      for (int slot = 0; slot < size; slot++) {
         if (!used[slot]) {
            return slot;
         }
      }
      return -1;
   }

   public static List<ShopCategory> listEditorShops() {
      LinkedHashMap<String, ShopCategory> byShopId = new LinkedHashMap<>();
      YamlConfiguration main = YamlConfiguration.loadConfiguration(getShopFile("shopgui"));
      ConfigurationSection categories = main.getConfigurationSection("categories");
      if (categories != null) {
         for (String key : categories.getKeys(false)) {
            ConfigurationSection section = categories.getConfigurationSection(key);
            if (section == null) {
               continue;
            }
            String shopFile = section.getString("shop-file");
            if (shopFile == null || shopFile.isBlank()) {
               shopFile = key + "shop.yml";
            }
            String shopId = shopFile.replace(".yml", "");
            if (isRemovedShop(shopId) || isRemovedShop(key)) {
               continue;
            }
            byShopId.put(
               shopId,
               new ShopCategory(
                  key,
                  shopId,
                  section.getString("material", "CHEST"),
                  section.getInt("slot", 0),
                  section.getString("name", key),
                  section.getStringList("lore")
               )
            );
         }
      }
      for (String file : listShopFiles()) {
         if ("shopgui".equals(file) || REMOVED_FILE.replace(".yml", "").equals(file)) {
            continue;
         }
         if (isRemovedShop(file)) {
            continue;
         }
         byShopId.putIfAbsent(
            file,
            new ShopCategory(file.replace("shop", ""), file, "CHEST", -1, file, List.of())
         );
      }
      return new ArrayList<>(byShopId.values());
   }

   public static ShopCategory getCategory(String shopId) {
      if (shopId == null || shopId.isBlank()) {
         return null;
      }
      String key = shopId.toLowerCase(Locale.ROOT).replace(".yml", "");
      for (ShopCategory category : listEditorShops()) {
         if (category.shopId().equalsIgnoreCase(key) || category.categoryId().equalsIgnoreCase(key)) {
            return category;
         }
      }
      return null;
   }

   public static String getShopTitle(String shopId) {
      return loadShop(shopId).getString("title", shopId);
   }

   public static boolean isShardShop(String shopId) {
      return loadShop(shopId).getBoolean("shard-shop", false);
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
      String id = normalizeShopId(rawId);
      if (id == null || "shopgui".equals(id)) {
         throw new IllegalArgumentException("bad_name");
      }
      String shopId = id.endsWith("shop") ? id : id + "shop";
      boolean recreating = isRemovedShop(shopId) || isRemovedShop(id);
      if (!recreating && (getShopFile(shopId).exists() || getCategory(shopId) != null || getCategory(id) != null)) {
         throw new IllegalArgumentException("exists");
      }

      String display = capitalizeUnderscored(id);
      YamlConfiguration shop = new YamlConfiguration();
      shop.set("title", "ѕʜᴏᴘ - " + display);
      shop.set("size", 27);
      shop.set("back.material", "OAK_DOOR");
      shop.set("back.slot", 22);
      shop.set("back.name", "#FF0000ʙᴀᴄᴋ");
      shop.set("back.lore", List.of("#FFFFFFClick to return"));
      saveShop(shopId, shop);

      YamlConfiguration main = YamlConfiguration.loadConfiguration(getShopFile("shopgui"));
      String path = "categories." + id;
      main.set(path + ".material", "CHEST");
      main.set(path + ".slot", findNextMenuSlot(main));
      main.set(path + ".name", "#00FC88" + display);
      main.set(path + ".lore", List.of("#FFFFFFClick to view the " + id + " shop"));
      main.set(path + ".shop-file", shopId + ".yml");
      main.save(getShopFile("shopgui"));
      unmarkRemovedShop(id);
      unmarkRemovedShop(shopId);
      return shopId;
   }

   public static void deleteShop(String shopId) throws IOException {
      if (shopId == null || "shopgui".equalsIgnoreCase(shopId.replace(".yml", ""))) {
         throw new IllegalArgumentException("protected");
      }
      String resolved = shopId.replace(".yml", "");
      ShopCategory category = getCategory(resolved);

      YamlConfiguration main = YamlConfiguration.loadConfiguration(getShopFile("shopgui"));
      ConfigurationSection categories = main.getConfigurationSection("categories");
      boolean removedCategory = false;
      if (categories != null) {
         ArrayList<String> toRemove = new ArrayList<>();
         for (String key : categories.getKeys(false)) {
            String shopFile = categories.getString(key + ".shop-file", key + "shop.yml");
            String mappedId = shopFile.replace(".yml", "");
            if (mappedId.equalsIgnoreCase(resolved)
               || key.equalsIgnoreCase(resolved)
               || category != null && key.equalsIgnoreCase(category.categoryId())) {
               toRemove.add(key);
            }
         }
         for (String key : toRemove) {
            main.set("categories." + key, null);
            removedCategory = true;
         }
         if (removedCategory) {
            main.save(getShopFile("shopgui"));
         }
      }

      File file = getShopFile(resolved);
      boolean fileGone = !file.exists();
      if (file.exists()) {
         deleteShopFile(file);
         fileGone = !file.exists();
      }

      if (!removedCategory && !fileGone) {
         throw new IOException("Shop not found: " + resolved);
      }
      markRemovedShop(resolved);
      if (category != null) {
         markRemovedShop(category.categoryId());
      }
   }

   private static File getRemovedFile() {
      return new File(getShopFolder(), REMOVED_FILE);
   }

   private static Set<String> loadRemovedShopIds() {
      File file = getRemovedFile();
      if (!file.exists()) {
         return Set.of();
      }
      YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
      HashSet<String> ids = new HashSet<>();
      for (String id : config.getStringList("shops")) {
         if (id != null && !id.isBlank()) {
            ids.add(id.toLowerCase(Locale.ROOT).replace(".yml", ""));
         }
      }
      return ids;
   }

   private static boolean isRemovedShop(String shopId) {
      if (shopId == null || shopId.isBlank()) {
         return false;
      }
      String id = shopId.toLowerCase(Locale.ROOT).replace(".yml", "");
      Set<String> removed = loadRemovedShopIds();
      return removed.contains(id) || removed.contains(id + "shop") || removed.contains(id.replace("shop", ""));
   }

   private static void markRemovedShop(String shopId) throws IOException {
      if (shopId == null || shopId.isBlank() || "shopgui".equalsIgnoreCase(shopId)) {
         return;
      }
      String id = shopId.toLowerCase(Locale.ROOT).replace(".yml", "");
      YamlConfiguration config = YamlConfiguration.loadConfiguration(getRemovedFile());
      ArrayList<String> shops = new ArrayList<>(config.getStringList("shops"));
      if (!shops.contains(id)) {
         shops.add(id);
         config.set("shops", shops);
         config.save(getRemovedFile());
      }
   }

   private static void unmarkRemovedShop(String shopId) throws IOException {
      if (shopId == null || shopId.isBlank()) {
         return;
      }
      String id = shopId.toLowerCase(Locale.ROOT).replace(".yml", "");
      File file = getRemovedFile();
      if (!file.exists()) {
         return;
      }
      YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
      ArrayList<String> shops = new ArrayList<>(config.getStringList("shops"));
      boolean changed = shops.removeIf(existing -> existing.equalsIgnoreCase(id));
      if (changed) {
         config.set("shops", shops);
         config.save(file);
      }
   }

   private static void deleteShopFile(File file) throws IOException {
      try {
         Files.deleteIfExists(file.toPath());
      } catch (IOException ignored) {
         file.setWritable(true);
         try {
            Files.deleteIfExists(file.toPath());
         } catch (IOException retry) {
            try (FileOutputStream ignoredStream = new FileOutputStream(file)) {
               // truncate so a locked copy cannot keep serving old items
            }
            Files.deleteIfExists(file.toPath());
         }
      }
      if (file.exists()) {
         throw new IOException("Could not delete " + file.getName() + " (file in use). Close it and try again.");
      }
   }

   public static void setCategoryName(String shopId, String name) throws IOException {
      mutateCategory(shopId, (main, categoryId) -> main.set("categories." + categoryId + ".name", name));
      YamlConfiguration shop = loadShop(shopId);
      shop.set("title", name);
      saveShop(shopId, shop);
   }

   public static void setCategoryLore(String shopId, List<String> lore) throws IOException {
      mutateCategory(shopId, (main, categoryId) -> main.set("categories." + categoryId + ".lore", lore));
   }

   public static void setCategoryMaterial(String shopId, String material) throws IOException {
      mutateCategory(shopId, (main, categoryId) -> main.set("categories." + categoryId + ".material", material));
   }

   public static void setCategorySlot(String shopId, int slot) throws IOException {
      mutateCategory(shopId, (main, categoryId) -> main.set("categories." + categoryId + ".slot", slot));
   }

   public static void setShopSize(String shopId, int size) throws IOException {
      YamlConfiguration config = loadShop(shopId);
      config.set("size", size);
      if (!config.contains("back.material")) {
         config.set("back.material", "OAK_DOOR");
         config.set("back.name", "#FF0000ʙᴀᴄᴋ");
         config.set("back.lore", List.of("#FFFFFFClick to return"));
      }
      config.set("back.slot", GuiLayout.defaultBackSlot(size));
      saveShop(shopId, config);
   }

   public static int nextShopSize(int current) {
      return switch (current) {
         case 27 -> 36;
         case 36 -> 54;
         default -> 27;
      };
   }

   private static void mutateCategory(String shopId, java.util.function.BiConsumer<YamlConfiguration, String> mutator)
      throws IOException {
      ShopCategory category = getCategory(shopId);
      String categoryId = category != null ? category.categoryId() : shopId.replace("shop", "");
      if (categoryId == null || categoryId.isBlank()) {
         categoryId = shopId;
      }
      YamlConfiguration main = YamlConfiguration.loadConfiguration(getShopFile("shopgui"));
      String path = "categories." + categoryId;
      if (main.getConfigurationSection(path) == null) {
         main.set(path + ".material", "CHEST");
         main.set(path + ".slot", findNextMenuSlot(main));
         main.set(path + ".name", "#00FC88" + categoryId);
         main.set(path + ".lore", List.of("#FFFFFFClick to view the " + categoryId + " shop"));
         main.set(path + ".shop-file", shopId + ".yml");
      }
      mutator.accept(main, categoryId);
      main.save(getShopFile("shopgui"));
   }

   private static int findNextMenuSlot(YamlConfiguration main) {
      ConfigurationSection categories = main.getConfigurationSection("categories");
      boolean[] used = new boolean[27];
      if (categories != null) {
         for (String key : categories.getKeys(false)) {
            int slot = categories.getInt(key + ".slot", -1);
            if (slot >= 0 && slot < 27) {
               used[slot] = true;
            }
         }
      }
      for (int slot = 0; slot < 27; slot++) {
         if (!used[slot]) {
            return slot;
         }
      }
      return 0;
   }

   public static ShopItemEntry fromItemStack(
      String key,
      int slot,
      ItemStack item,
      double price,
      String giveCommand
   ) {
      List<String> lore = new ArrayList<>(ShopItemMetadata.playerLoreOf(item));
      lore.add("#FFFFFFBuy price: #55FF55%price%");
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
