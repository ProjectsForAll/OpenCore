package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.shop.virtual.ShopEnums.PriceType;
import gg.drak.opendonut.shop.virtual.ShopEnums.ProductType;
import gg.drak.opendonut.shop.virtual.ShopEnums.RefreshType;
import gg.drak.opendonut.shop.virtual.ShopEnums.ShopCurrency;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

public final class VirtualShopStore {
   private static final String SHOP_FOLDER = "guis/shop";
   private static final String LAYOUTS_FOLDER = "layouts";
   private static final String REMOVED_FILE = "removed.yml";
   private static final Set<String> RESERVED_FILES = Set.of("shopgui", "removed", "state");

   private VirtualShopStore() {
   }

   public static void ensureDefaults() {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return;
      }
      String[] files = {
         "shopgui.yml",
         "foodshop.yml",
         "nethershop.yml",
         "endshop.yml",
         "gearshop.yml",
         "shardshop.yml",
         "redstoneshop.yml",
         "layouts/default.yml"
      };
      getShopFolder();
      getLayoutsFolder();
      for (String file : files) {
         File dest = new File(getShopFolder(), file);
         if (!dest.exists()) {
            try {
               plugin.saveResource("guis/shop/" + file, false);
            } catch (IllegalArgumentException ignored) {
            }
         }
      }
   }

   public static File getShopFolder() {
      File folder = new File(DonutSMPCore.getInstance().getDataFolder(), SHOP_FOLDER);
      if (!folder.exists()) {
         folder.mkdirs();
      }
      return folder;
   }

   public static File getLayoutsFolder() {
      File folder = new File(getShopFolder(), LAYOUTS_FOLDER);
      if (!folder.exists()) {
         folder.mkdirs();
      }
      return folder;
   }

   public static File getShopFile(String shopId) {
      return new File(getShopFolder(), shopId.endsWith(".yml") ? shopId : shopId + ".yml");
   }

   public static File getMainMenuFile() {
      return getShopFile("shopgui");
   }

   public static List<String> listShopFiles() {
      File[] files = getShopFolder().listFiles(
         (dir, name) -> name.endsWith(".yml") && !name.endsWith(".invalid.yml")
      );
      if (files == null) {
         return Collections.emptyList();
      }
      ArrayList<String> ids = new ArrayList<>();
      for (File file : files) {
         String id = file.getName().replace(".yml", "");
         if (!RESERVED_FILES.contains(id)) {
            ids.add(id);
         }
      }
      Collections.sort(ids);
      return ids;
   }

   public static List<String> listLayoutIds() {
      File[] files = getLayoutsFolder().listFiles((dir, name) -> name.endsWith(".yml"));
      ArrayList<String> ids = new ArrayList<>();
      ids.add("default");
      if (files != null) {
         for (File file : files) {
            String id = file.getName().replace(".yml", "");
            if (!ids.contains(id)) {
               ids.add(id);
            }
         }
      }
      Collections.sort(ids);
      return ids;
   }

   public static VirtualShop loadShop(String shopId) {
      File file = getShopFile(shopId);
      YamlConfiguration config = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
      VirtualShop shop = new VirtualShop();
      shop.setShopId(shopId.replace(".yml", ""));
      boolean legacy = !config.contains("settings") && (config.contains("items") || config.contains("title"));

      ConfigurationSection settings = config.getConfigurationSection("settings");
      shop.setName(settings != null ? settings.getString("name", config.getString("title", shop.shopId())) : config.getString("title", shop.shopId()));
      shop.setDescription(settings != null ? settings.getStringList("description") : List.of());
      Material icon = Material.matchMaterial(settings != null ? settings.getString("icon", "CHEST") : "CHEST");
      shop.setIcon(icon == null ? Material.CHEST : icon);
      if (settings != null) {
         shop.aliases().addAll(settings.getStringList("aliases"));
         shop.setPermissionRequired(settings.getBoolean("permission-required", false));
         shop.setBuying(settings.getBoolean("buying", true));
         shop.setSelling(settings.getBoolean("selling", false));
         shop.setPages(settings.getInt("pages", 1));
         shop.menuSlots().addAll(settings.getIntegerList("main-menu-slots"));
         shop.setLayoutPaginated(settings.getBoolean("layout.paginated", false));
         ConfigurationSection byPage = settings.getConfigurationSection("layout.by-page");
         if (byPage != null) {
            for (String pageKey : byPage.getKeys(false)) {
               try {
                  shop.layoutByPage().put(Integer.parseInt(pageKey), byPage.getString(pageKey, "default"));
               } catch (NumberFormatException ignored) {
               }
            }
         }
      } else {
         shop.setBuying(true);
         shop.setSelling(false);
         shop.setPages(1);
      }
      if (config.getBoolean("shard-shop", false) || shop.shopId().toLowerCase(Locale.ROOT).contains("shard")) {
         shop.setDefaultCurrency(ShopCurrency.SHARDS);
      } else if (settings != null) {
         shop.setDefaultCurrency(ShopCurrency.from(settings.getString("currency", "money")));
      }

      ConfigurationSection items = config.getConfigurationSection("items");
      if (items != null) {
         for (String key : items.getKeys(false)) {
            ConfigurationSection section = items.getConfigurationSection(key);
            if (section == null) {
               continue;
            }
            shop.putProduct(readProduct(key, section, shop.defaultCurrency(), legacy));
         }
      }

      ConfigurationSection rotations = config.getConfigurationSection("rotations");
      if (rotations != null) {
         for (String key : rotations.getKeys(false)) {
            ConfigurationSection section = rotations.getConfigurationSection(key);
            if (section == null) {
               continue;
            }
            shop.rotations().put(key, readRotation(key, section));
         }
      }
      return shop;
   }

   public static void saveShop(VirtualShop shop) throws IOException {
      YamlConfiguration config = new YamlConfiguration();
      config.set("schema-version", 1);
      config.set("title", shop.name());
      config.set("size", 54);
      if (shop.defaultCurrency() == ShopCurrency.SHARDS) {
         config.set("shard-shop", true);
      }
      config.set("settings.name", shop.name());
      config.set("settings.description", shop.description());
      config.set("settings.icon", shop.icon().name());
      config.set("settings.aliases", new ArrayList<>(shop.aliases()));
      config.set("settings.permission-required", shop.permissionRequired());
      config.set("settings.buying", shop.buying());
      config.set("settings.selling", shop.selling());
      config.set("settings.pages", shop.pages());
      config.set("settings.currency", shop.defaultCurrency().name().toLowerCase(Locale.ROOT));
      config.set("settings.main-menu-slots", shop.menuSlots());
      config.set("settings.layout.paginated", shop.layoutPaginated());
      for (Map.Entry<Integer, String> entry : shop.layoutByPage().entrySet()) {
         config.set("settings.layout.by-page." + entry.getKey(), entry.getValue());
      }
      if (shop.layoutByPage().isEmpty()) {
         config.set("settings.layout.by-page.1", "default");
      }

      for (VirtualProduct product : shop.products().values()) {
         writeProduct(config, product);
      }
      for (ShopRotation rotation : shop.rotations().values()) {
         writeRotation(config, rotation);
      }
      config.save(getShopFile(shop.shopId()));
   }

   public static ShopLayoutConfig loadLayout(String id) {
      ShopLayoutConfig layout = ShopLayoutConfig.defaultLayout();
      layout.setId(id == null || id.isBlank() ? "default" : id);
      File file = new File(getLayoutsFolder(), layout.id() + ".yml");
      if (!file.exists()) {
         return layout;
      }
      YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
      layout.setTitle(config.getString("settings.title", layout.title()));
      layout.setSize(config.getInt("settings.size", 54));
      layout.setPreviousPage(matchMaterial(config.getString("buttons.previous-page.material"), Material.ARROW));
      layout.setPreviousSlot(config.getInt("buttons.previous-page.slot", 45));
      layout.setNextPage(matchMaterial(config.getString("buttons.next-page.material"), Material.ARROW));
      layout.setNextSlot(config.getInt("buttons.next-page.slot", 53));
      layout.setBack(matchMaterial(config.getString("buttons.back.material"), Material.ENDER_EYE));
      layout.setBackSlot(config.getInt("buttons.back.slot", 49));
      layout.setBalance(matchMaterial(config.getString("buttons.balance.material"), Material.PLAYER_HEAD));
      layout.setBalanceSlot(config.getInt("buttons.balance.slot", 47));
      layout.setSellAll(matchMaterial(config.getString("buttons.sell-all.material"), Material.GOLD_INGOT));
      layout.setSellAllSlot(config.getInt("buttons.sell-all.slot", 51));
      return layout;
   }

   public static void saveDefaultLayoutIfMissing() throws IOException {
      File file = new File(getLayoutsFolder(), "default.yml");
      if (file.exists()) {
         return;
      }
      YamlConfiguration config = new YamlConfiguration();
      ShopLayoutConfig layout = ShopLayoutConfig.defaultLayout();
      for (Map.Entry<String, Object> entry : layout.toMap().entrySet()) {
         config.set(entry.getKey(), entry.getValue());
      }
      config.save(file);
   }

   public static YamlConfiguration loadMainMenu() {
      return YamlConfiguration.loadConfiguration(getMainMenuFile());
   }

   public static void saveMainMenu(YamlConfiguration config) throws IOException {
      config.save(getMainMenuFile());
   }

   public static Map<String, CategoryRecord> loadCategories() {
      YamlConfiguration main = loadMainMenu();
      ConfigurationSection categories = main.getConfigurationSection("categories");
      LinkedHashMap<String, CategoryRecord> loaded = new LinkedHashMap<>();
      if (categories == null) {
         return loaded;
      }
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
         loaded.put(
            shopId,
            new CategoryRecord(
               key,
               shopId,
               section.getString("material", "CHEST"),
               section.getInt("slot", 0),
               section.getString("name", key),
               section.getStringList("lore")
            )
         );
      }
      return loaded;
   }

   public static void upsertCategory(String categoryId, String shopId, String material, int slot, String name, List<String> lore)
      throws IOException {
      YamlConfiguration main = loadMainMenu();
      String path = "categories." + categoryId;
      main.set(path + ".material", material);
      main.set(path + ".slot", slot);
      main.set(path + ".name", name);
      main.set(path + ".lore", lore);
      main.set(path + ".shop-file", shopId + ".yml");
      saveMainMenu(main);
   }

   public static void removeCategoryForShop(String shopId) throws IOException {
      YamlConfiguration main = loadMainMenu();
      ConfigurationSection categories = main.getConfigurationSection("categories");
      if (categories == null) {
         return;
      }
      ArrayList<String> toRemove = new ArrayList<>();
      for (String key : categories.getKeys(false)) {
         String shopFile = categories.getString(key + ".shop-file", key + "shop.yml");
         if (shopFile.replace(".yml", "").equalsIgnoreCase(shopId) || key.equalsIgnoreCase(shopId)) {
            toRemove.add(key);
         }
      }
      for (String key : toRemove) {
         main.set("categories." + key, null);
      }
      if (!toRemove.isEmpty()) {
         saveMainMenu(main);
      }
   }

   public static int findNextMenuSlot() {
      boolean[] used = new boolean[27];
      for (CategoryRecord category : loadCategories().values()) {
         if (category.slot() >= 0 && category.slot() < 27) {
            used[category.slot()] = true;
         }
      }
      for (int slot = 0; slot < 27; slot++) {
         if (!used[slot]) {
            return slot;
         }
      }
      return 0;
   }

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

   public static boolean isRemovedShop(String shopId) {
      if (shopId == null || shopId.isBlank()) {
         return false;
      }
      String id = shopId.toLowerCase(Locale.ROOT).replace(".yml", "");
      Set<String> removed = loadRemovedShopIds();
      return removed.contains(id) || removed.contains(id + "shop") || removed.contains(id.replace("shop", ""));
   }

   public static void markRemovedShop(String shopId) throws IOException {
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

   public static void unmarkRemovedShop(String shopId) throws IOException {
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

   public static void deleteShopFile(File file) throws IOException {
      try {
         Files.deleteIfExists(file.toPath());
      } catch (IOException ignored) {
         file.setWritable(true);
         try {
            Files.deleteIfExists(file.toPath());
         } catch (IOException retry) {
            try (FileOutputStream ignoredStream = new FileOutputStream(file)) {
            }
            Files.deleteIfExists(file.toPath());
         }
      }
      if (file.exists()) {
         throw new IOException("Could not delete " + file.getName() + " (file in use). Close it and try again.");
      }
   }

   public static Set<String> loadRemovedShopIds() {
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

   private static File getRemovedFile() {
      return new File(getShopFolder(), REMOVED_FILE);
   }

   private static VirtualProduct readProduct(String key, ConfigurationSection section, ShopCurrency shopCurrency, boolean legacy) {
      VirtualProduct product = new VirtualProduct();
      product.setKey(key);
      try {
         product.setUuid(UUID.fromString(section.getString("uuid", UUID.randomUUID().toString())));
      } catch (IllegalArgumentException ignored) {
         product.setUuid(UUID.randomUUID());
      }
      String giveCommand = section.getString("give-command");
      ProductType type = ProductType.from(section.getString("type"));
      if (giveCommand != null && !giveCommand.isBlank()) {
         type = ProductType.COMMAND;
      }
      product.setType(type);
      product.setCurrency(ShopCurrency.from(section.getString("currency", shopCurrency.name())));
      ItemStack stored = section.getItemStack("item");
      if (stored != null) {
         product.setItem(stored);
      }
      product.setMaterial(section.getString("material", product.material()));
      product.setAmount(section.getInt("amount", Math.max(1, product.amount())));
      product.setDisplayName(section.getString("name", product.displayName()));
      if (section.contains("lore")) {
         product.setLore(section.getStringList("lore"));
      }
      if (section.contains("enchantments")) {
         product.setEnchantments(section.getStringList("enchantments"));
      }
      if (section.contains("effects")) {
         product.setEffects(section.getStringList("effects"));
      }
      product.setCompareNbt(section.getBoolean("compare-nbt", true));
      if (section.contains("commands")) {
         product.setCommands(section.getStringList("commands"));
      } else if (giveCommand != null && !giveCommand.isBlank()) {
         product.setCommands(List.of(giveCommand));
      }
      product.setSlot(section.getInt("slot", section.getInt("slot-index", -1)));
      product.setPage(section.getInt("page", 1));
      product.setRotating(section.getBoolean("rotating", false));
      product.allowedRanks().addAll(section.getStringList("ranks.allowed"));
      product.forbiddenRanks().addAll(section.getStringList("ranks.forbidden"));
      product.requiredPermissions().addAll(section.getStringList("permissions.required"));
      product.forbiddenPermissions().addAll(section.getStringList("permissions.forbidden"));

      ConfigurationSection price = section.getConfigurationSection("price");
      if (price != null) {
         product.pricing().setType(PriceType.from(price.getString("type", "flat")));
         product.pricing().setBuy(price.getDouble("buy", ProductPricing.DISABLED));
         product.pricing().setSell(price.getDouble("sell", ProductPricing.DISABLED));
         double buyMin = price.getDouble("buy-min", price.getDouble("BUY.Min", ProductPricing.DISABLED));
         double sellMin = price.getDouble("sell-min", price.getDouble("SELL.Min", ProductPricing.DISABLED));
         if (buyMin < 0.0D && product.pricing().buy() >= 0.0D) {
            buyMin = product.pricing().buy();
         }
         if (sellMin < 0.0D && product.pricing().sell() >= 0.0D) {
            sellMin = product.pricing().sell();
         }
         double buyMax = price.getDouble("buy-max", price.getDouble("BUY.Max", buyMin));
         double sellMax = price.getDouble("sell-max", price.getDouble("SELL.Max", sellMin));
         product.pricing().setBuyMin(buyMin);
         product.pricing().setBuyMax(buyMax);
         product.pricing().setSellMin(sellMin);
         product.pricing().setSellMax(sellMax);
         product.pricing().setFloatRefresh(RefreshType.from(price.getString("refresh.type")));
         product.pricing().setFloatIntervalSeconds(price.getInt("refresh.interval-seconds", 3600));
         product.pricing().setRoundDecimals(price.getBoolean("round-decimals", false));
         product.pricing().setBuyStart(price.getDouble("buy-start", product.pricing().buy()));
         product.pricing().setSellStart(price.getDouble("sell-start", product.pricing().sell()));
         product.pricing().setBuyOffsetPercent(price.getDouble("buy-offset", 0.0D));
         product.pricing().setSellOffsetPercent(price.getDouble("sell-offset", 0.0D));
         product.pricing().setMinOffsetPercent(price.getDouble("min-offset", -50.0D));
         product.pricing().setMaxOffsetPercent(price.getDouble("max-offset", 100.0D));
         product.pricing().setStabilizeIntervalSeconds(price.getInt("stabilize-interval", 3600));
         product.pricing().setStabilizeAmountPercent(price.getDouble("stabilize-amount", 10.0D));
         product.pricing().setPlayersStart(price.getDouble("players-start", product.pricing().buy()));
         product.pricing().setPlayersOffsetPercent(price.getDouble("players-offset", 0.0D));
         product.pricing().setPlayersMinOffset(price.getDouble("players-min-offset", 0.0D));
         product.pricing().setPlayersMaxOffset(price.getDouble("players-max-offset", 50.0D));
         if (product.pricing().type() == PriceType.FLOAT) {
            if (!product.pricing().canBuy() && buyMin >= 0.0D) {
               product.pricing().setBuy(buyMin);
            }
            if (!product.pricing().canSell() && sellMin >= 0.0D) {
               product.pricing().setSell(sellMin);
            }
         } else if (product.pricing().type() == PriceType.DYNAMIC) {
            if (!product.pricing().canBuy() && product.pricing().buyStart() >= 0.0D) {
               product.pricing().setBuy(product.pricing().buyStart());
            }
            if (!product.pricing().canSell() && product.pricing().sellStart() >= 0.0D) {
               product.pricing().setSell(product.pricing().sellStart());
            }
         } else if (product.pricing().type() == PriceType.PLAYERS) {
            if (!product.pricing().canBuy() && product.pricing().playersStart() >= 0.0D) {
               product.pricing().setBuy(product.pricing().playersStart());
            }
            if (!product.pricing().canSell() && product.pricing().playersStart() >= 0.0D) {
               product.pricing().setSell(product.pricing().playersStart());
            }
         }
         ConfigurationSection days = price.getConfigurationSection("refresh.fixed");
         if (days != null) {
            for (String day : days.getKeys(false)) {
               try {
                  product.pricing().floatTimes().put(DayOfWeek.valueOf(day.toUpperCase(Locale.ROOT)), days.getStringList(day));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } else {
         product.pricing().setType(PriceType.FLAT);
         product.pricing().setBuy(section.getDouble("price", section.getDouble("buy", ProductPricing.DISABLED)));
         product.pricing().setSell(section.getDouble("sell", ProductPricing.DISABLED));
      }

      ConfigurationSection stock = section.getConfigurationSection("stock");
      if (stock != null) {
         product.stock().setEnabled(stock.getBoolean("enabled", false));
         product.stock().setCapacity(stock.getInt("capacity", -1));
         product.stock().setRestockMin(stock.getInt("restock-min", 0));
         product.stock().setRestockMax(stock.getInt("restock-max", 0));
         product.stock().setRestockSeconds(stock.getInt("restock-seconds", 0));
      }
      ConfigurationSection limits = section.getConfigurationSection("limits");
      if (limits != null) {
         product.limits().setEnabled(limits.getBoolean("enabled", false));
         product.limits().setBuyLimit(limits.getInt("buy", -1));
         product.limits().setSellLimit(limits.getInt("sell", -1));
         product.limits().setResetSeconds(limits.getInt("reset-seconds", 0));
      }
      return product;
   }

   private static void writeProduct(YamlConfiguration config, VirtualProduct product) {
      String path = "items." + product.key();
      config.set(path + ".uuid", product.uuid().toString());
      config.set(path + ".type", product.type().name().toLowerCase(Locale.ROOT));
      config.set(path + ".currency", product.currency().name().toLowerCase(Locale.ROOT));
      config.set(path + ".material", product.material());
      config.set(path + ".amount", product.amount());
      config.set(path + ".name", product.displayName());
      config.set(path + ".lore", product.lore());
      config.set(path + ".enchantments", product.enchantments());
      config.set(path + ".effects", product.effects());
      config.set(path + ".compare-nbt", product.compareNbt());
      config.set(path + ".commands", product.commands());
      config.set(path + ".slot", product.slot());
      config.set(path + ".page", product.page());
      config.set(path + ".rotating", product.rotating());
      if (product.storedItem() != null) {
         config.set(path + ".item", product.storedItem());
      }
      config.set(path + ".give-command", product.commands().isEmpty() ? null : product.commands().get(0));
      config.set(path + ".price.type", product.pricing().type().name().toLowerCase(Locale.ROOT));
      config.set(path + ".price.buy", product.pricing().buy());
      config.set(path + ".price.sell", product.pricing().sell());
      config.set(path + ".price.buy-min", product.pricing().buyMin());
      config.set(path + ".price.buy-max", product.pricing().buyMax());
      config.set(path + ".price.sell-min", product.pricing().sellMin());
      config.set(path + ".price.sell-max", product.pricing().sellMax());
      config.set(path + ".price.refresh.type", product.pricing().floatRefresh().name());
      config.set(path + ".price.refresh.interval-seconds", product.pricing().floatIntervalSeconds());
      config.set(path + ".price.round-decimals", product.pricing().roundDecimals());
      config.set(path + ".price.buy-start", product.pricing().buyStart());
      config.set(path + ".price.sell-start", product.pricing().sellStart());
      config.set(path + ".price.buy-offset", product.pricing().buyOffsetPercent());
      config.set(path + ".price.sell-offset", product.pricing().sellOffsetPercent());
      config.set(path + ".price.min-offset", product.pricing().minOffsetPercent());
      config.set(path + ".price.max-offset", product.pricing().maxOffsetPercent());
      config.set(path + ".price.stabilize-interval", product.pricing().stabilizeIntervalSeconds());
      config.set(path + ".price.stabilize-amount", product.pricing().stabilizeAmountPercent());
      config.set(path + ".price.players-start", product.pricing().playersStart());
      config.set(path + ".price.players-offset", product.pricing().playersOffsetPercent());
      config.set(path + ".price.players-min-offset", product.pricing().playersMinOffset());
      config.set(path + ".price.players-max-offset", product.pricing().playersMaxOffset());
      for (Map.Entry<DayOfWeek, List<String>> entry : product.pricing().floatTimes().entrySet()) {
         config.set(path + ".price.refresh.fixed." + entry.getKey().name(), entry.getValue());
      }
      config.set(path + ".ranks.allowed", new ArrayList<>(product.allowedRanks()));
      config.set(path + ".ranks.forbidden", new ArrayList<>(product.forbiddenRanks()));
      config.set(path + ".permissions.required", new ArrayList<>(product.requiredPermissions()));
      config.set(path + ".permissions.forbidden", new ArrayList<>(product.forbiddenPermissions()));
      config.set(path + ".stock.enabled", product.stock().enabled());
      config.set(path + ".stock.capacity", product.stock().capacity());
      config.set(path + ".stock.restock-min", product.stock().restockMin());
      config.set(path + ".stock.restock-max", product.stock().restockMax());
      config.set(path + ".stock.restock-seconds", product.stock().restockSeconds());
      config.set(path + ".limits.enabled", product.limits().enabled());
      config.set(path + ".limits.buy", product.limits().buyLimit());
      config.set(path + ".limits.sell", product.limits().sellLimit());
      config.set(path + ".limits.reset-seconds", product.limits().resetSeconds());
   }

   private static ShopRotation readRotation(String id, ConfigurationSection section) {
      ShopRotation rotation = new ShopRotation();
      rotation.setId(id);
      try {
         rotation.setUuid(UUID.fromString(section.getString("uuid", UUID.randomUUID().toString())));
      } catch (IllegalArgumentException ignored) {
         rotation.setUuid(UUID.randomUUID());
      }
      rotation.setNotify(section.getBoolean("notify", true));
      rotation.setIcon(matchMaterial(section.getString("icon"), Material.CLOCK));
      rotation.setRefreshType(RefreshType.from(section.getString("refresh.type")));
      rotation.setIntervalSeconds(section.getInt("refresh.interval-seconds", 86400));
      ConfigurationSection slots = section.getConfigurationSection("slots-by-page");
      if (slots != null) {
         for (String pageKey : slots.getKeys(false)) {
            try {
               rotation.slotsByPage().put(Integer.parseInt(pageKey), new ArrayList<>(slots.getIntegerList(pageKey)));
            } catch (NumberFormatException ignored) {
            }
         }
      }
      ConfigurationSection items = section.getConfigurationSection("items");
      if (items != null) {
         for (String productKey : items.getKeys(false)) {
            rotation.itemWeights().put(productKey, items.getDouble(productKey + ".weight", items.getDouble(productKey, 1.0D)));
         }
      }
      ConfigurationSection fixed = section.getConfigurationSection("refresh.fixed");
      if (fixed != null) {
         for (String day : fixed.getKeys(false)) {
            try {
               rotation.fixedTimes().put(DayOfWeek.valueOf(day.toUpperCase(Locale.ROOT)), fixed.getStringList(day));
            } catch (IllegalArgumentException ignored) {
            }
         }
      }
      return rotation;
   }

   private static void writeRotation(YamlConfiguration config, ShopRotation rotation) {
      String path = "rotations." + rotation.id();
      config.set(path + ".uuid", rotation.uuid().toString());
      config.set(path + ".notify", rotation.notifyPlayers());
      config.set(path + ".icon", rotation.icon().name());
      config.set(path + ".refresh.type", rotation.refreshType().name());
      config.set(path + ".refresh.interval-seconds", rotation.intervalSeconds());
      for (Map.Entry<Integer, List<Integer>> entry : rotation.slotsByPage().entrySet()) {
         config.set(path + ".slots-by-page." + entry.getKey(), entry.getValue());
      }
      for (Map.Entry<String, Double> entry : rotation.itemWeights().entrySet()) {
         config.set(path + ".items." + entry.getKey() + ".weight", entry.getValue());
      }
      for (Map.Entry<DayOfWeek, List<String>> entry : rotation.fixedTimes().entrySet()) {
         config.set(path + ".refresh.fixed." + entry.getKey().name(), entry.getValue());
      }
   }

   private static Material matchMaterial(String raw, Material fallback) {
      if (raw == null || raw.isBlank()) {
         return fallback;
      }
      Material material = Material.matchMaterial(raw);
      return material == null ? fallback : material;
   }

   public record CategoryRecord(
      String categoryId,
      String shopId,
      String material,
      int slot,
      String name,
      List<String> lore
   ) {
      public CategoryRecord {
         lore = lore == null ? List.of() : List.copyOf(lore);
      }
   }
}
