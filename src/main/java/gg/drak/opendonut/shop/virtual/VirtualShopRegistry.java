package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.shop.ShopYamlStore;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;

public final class VirtualShopRegistry {
   private static VirtualShopRegistry instance;

   private final Map<String, VirtualShop> shops = new LinkedHashMap<>();
   private final Map<String, ShopLayoutConfig> layouts = new LinkedHashMap<>();
   private final ShopRuntimeState state = new ShopRuntimeState();

   private VirtualShopRegistry() {
   }

   public static VirtualShopRegistry get() {
      if (instance == null) {
         instance = new VirtualShopRegistry();
      }
      return instance;
   }

   public void load() {
      this.shops.clear();
      this.layouts.clear();
      VirtualShopStore.ensureDefaults();
      VirtualShopStore.pruneRemovedShops();
      try {
         VirtualShopStore.saveDefaultLayoutIfMissing();
      } catch (IOException ignored) {
      }
      Map<String, VirtualShopStore.CategoryRecord> categories = VirtualShopStore.loadCategories();
      for (String shopId : VirtualShopStore.listShopFiles()) {
         if (VirtualShopStore.isRemovedShop(shopId)) {
            continue;
         }
         VirtualShop shop = VirtualShopStore.loadShop(shopId);
         VirtualShopStore.CategoryRecord category = categories.get(shopId);
         if (category != null) {
            applyCategory(shop, category);
         } else {
            shop.setCategoryId(shopId.replace("shop", ""));
         }
         this.shops.put(shop.shopId().toLowerCase(Locale.ROOT), shop);
      }
      for (VirtualShopStore.CategoryRecord category : categories.values()) {
         if (this.shops.containsKey(category.shopId().toLowerCase(Locale.ROOT))) {
            continue;
         }
         VirtualShop shop = VirtualShopStore.loadShop(category.shopId());
         applyCategory(shop, category);
         this.shops.put(shop.shopId().toLowerCase(Locale.ROOT), shop);
      }
      for (String layoutId : VirtualShopStore.listLayoutIds()) {
         this.layouts.put(layoutId.toLowerCase(Locale.ROOT), VirtualShopStore.loadLayout(layoutId));
      }
      this.state.load(ShopRuntimeState.stateFile());
      ShopAliasCommands.get().syncAll(this.shops.values());
   }

   public void save(VirtualShop shop) throws IOException {
      int slot = shop.menuSlots().isEmpty() ? VirtualShopStore.findNextMenuSlot() : shop.menuSlots().get(0);
      VirtualShopStore.upsertCategory(
         shop.categoryId(),
         shop.shopId(),
         shop.icon().name(),
         slot,
         shop.name(),
         shop.description()
      );
      VirtualShopStore.saveShop(shop);
      this.shops.put(shop.shopId().toLowerCase(Locale.ROOT), shop);
      ShopAliasCommands.get().syncShop(shop);
   }

   public void saveState() {
      try {
         this.state.save(ShopRuntimeState.stateFile());
      } catch (IOException exception) {
         DonutSMPCore plugin = DonutSMPCore.getInstance();
         if (plugin != null) {
            plugin.getLogger().warning("[OpenDonut] Failed to save shop state: " + exception.getMessage());
         }
      }
   }

   public VirtualShop shop(String shopId) {
      if (shopId == null) {
         return null;
      }
      String key = shopId.toLowerCase(Locale.ROOT).replace(".yml", "");
      VirtualShop shop = this.shops.get(key);
      if (shop != null) {
         return shop;
      }
      for (VirtualShop candidate : this.shops.values()) {
         if (candidate.categoryId().equalsIgnoreCase(key) || candidate.shopId().equalsIgnoreCase(key + "shop")) {
            return candidate;
         }
      }
      return null;
   }

   public Collection<VirtualShop> shops() {
      return this.shops.values();
   }

   public List<VirtualShop> listedShops() {
      return new ArrayList<>(this.shops.values());
   }

   public ShopLayoutConfig layout(String id) {
      ShopLayoutConfig layout = this.layouts.get((id == null ? "default" : id).toLowerCase(Locale.ROOT));
      return layout == null ? ShopLayoutConfig.defaultLayout() : layout;
   }

   public List<String> layoutIds() {
      return new ArrayList<>(this.layouts.keySet());
   }

   public ShopRuntimeState state() {
      return this.state;
   }

   public VirtualShop createShop(String rawId) throws IOException {
      String id = ShopYamlStore.normalizeShopId(rawId);
      if (id == null || "shopgui".equals(id)) {
         throw new IllegalArgumentException("bad_name");
      }
      String shopId = id.endsWith("shop") ? id : id + "shop";
      boolean recreating = VirtualShopStore.isRemovedShop(shopId) || VirtualShopStore.isRemovedShop(id);
      if (!recreating && (this.shop(shopId) != null || this.shop(id) != null || VirtualShopStore.getShopFile(shopId).exists())) {
         throw new IllegalArgumentException("exists");
      }

      String display = ShopYamlStore.capitalizeUnderscored(id);
      VirtualShop shop = new VirtualShop();
      shop.setShopId(shopId);
      shop.setCategoryId(id);
      shop.setName("#00FC88" + display);
      shop.setDescription(List.of("#FFFFFFClick to view the " + id + " shop"));
      shop.setIcon(Material.CHEST);
      shop.setBuying(true);
      shop.setSelling(true);
      shop.setPages(1);
      int slot = VirtualShopStore.findNextMenuSlot();
      shop.menuSlots().add(slot);
      shop.layoutByPage().put(1, "default");
      VirtualShopStore.saveShop(shop);
      VirtualShopStore.upsertCategory(id, shopId, "CHEST", slot, shop.name(), shop.description());
      VirtualShopStore.unmarkRemovedShop(id);
      VirtualShopStore.unmarkRemovedShop(shopId);
      this.shops.put(shopId.toLowerCase(Locale.ROOT), shop);
      ShopAliasCommands.get().syncShop(shop);
      return shop;
   }

   public void deleteShop(String shopId) throws IOException {
      if (shopId == null || "shopgui".equalsIgnoreCase(shopId.replace(".yml", ""))) {
         throw new IllegalArgumentException("protected");
      }
      VirtualShop shop = this.shop(shopId);
      String resolved = shop != null ? shop.shopId() : shopId.replace(".yml", "");
      VirtualShopStore.removeCategoryForShop(resolved);
      java.io.File file = VirtualShopStore.getShopFile(resolved);
      boolean fileGone = !file.exists();
      if (file.exists()) {
         VirtualShopStore.deleteShopFile(file);
         fileGone = !file.exists();
      }
      this.shops.remove(resolved.toLowerCase(Locale.ROOT));
      VirtualShopStore.markRemovedShop(resolved);
      if (shop != null) {
         VirtualShopStore.markRemovedShop(shop.categoryId());
         ShopAliasCommands.get().unregisterShop(shop);
      }
      if (!fileGone && shop == null) {
         throw new IOException("Shop not found: " + resolved);
      }
   }

   public VirtualShop shopByAlias(String alias) {
      if (alias == null) {
         return null;
      }
      String key = alias.toLowerCase(Locale.ROOT);
      for (VirtualShop shop : this.shops.values()) {
         for (String shopAlias : shop.aliases()) {
            if (shopAlias.equalsIgnoreCase(key)) {
               return shop;
            }
         }
      }
      return null;
   }

   private static void applyCategory(VirtualShop shop, VirtualShopStore.CategoryRecord category) {
      shop.setCategoryId(category.categoryId());
      if (shop.name() == null || shop.name().equals(shop.shopId())) {
         shop.setName(category.name());
      }
      if (shop.description().isEmpty()) {
         shop.setDescription(category.lore());
      }
      Material icon = Material.matchMaterial(category.material());
      if (icon != null) {
         shop.setIcon(icon);
      }
      if (shop.menuSlots().isEmpty() && category.slot() >= 0) {
         shop.menuSlots().add(category.slot());
      }
   }
}
