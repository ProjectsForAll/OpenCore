package gg.drak.opendonut.shop.virtual;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;

public final class VirtualShop {
   public static final int PRODUCT_SLOTS = 45;

   private String shopId;
   private String categoryId;
   private String name;
   private List<String> description = new ArrayList<>();
   private Material icon = Material.CHEST;
   private final Set<String> aliases = new LinkedHashSet<>();
   private boolean permissionRequired;
   private boolean buying = true;
   private boolean selling;
   private int pages = 1;
   private final List<Integer> menuSlots = new ArrayList<>();
   private boolean layoutPaginated;
   private final Map<Integer, String> layoutByPage = new LinkedHashMap<>();
   private ShopEnums.ShopCurrency defaultCurrency = ShopEnums.ShopCurrency.MONEY;
   private final Map<String, VirtualProduct> products = new LinkedHashMap<>();
   private final Map<String, ShopRotation> rotations = new LinkedHashMap<>();

   public String shopId() {
      return this.shopId;
   }

   public void setShopId(String shopId) {
      this.shopId = shopId;
   }

   public String categoryId() {
      return this.categoryId == null || this.categoryId.isBlank() ? this.shopId : this.categoryId;
   }

   public void setCategoryId(String categoryId) {
      this.categoryId = categoryId;
   }

   public String name() {
      return this.name == null || this.name.isBlank() ? this.shopId : this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public List<String> description() {
      return this.description;
   }

   public void setDescription(List<String> description) {
      this.description = description == null ? new ArrayList<>() : new ArrayList<>(description);
   }

   public Material icon() {
      return this.icon == null ? Material.CHEST : this.icon;
   }

   public void setIcon(Material icon) {
      this.icon = icon == null ? Material.CHEST : icon;
   }

   public Set<String> aliases() {
      return this.aliases;
   }

   public boolean permissionRequired() {
      return this.permissionRequired;
   }

   public void setPermissionRequired(boolean permissionRequired) {
      this.permissionRequired = permissionRequired;
   }

   public String permissionNode() {
      return "opendonut.virtual.shop." + this.shopId;
   }

   public boolean buying() {
      return this.buying;
   }

   public void setBuying(boolean buying) {
      this.buying = buying;
   }

   public boolean selling() {
      return this.selling;
   }

   public void setSelling(boolean selling) {
      this.selling = selling;
   }

   public int pages() {
      return this.pages;
   }

   public void setPages(int pages) {
      this.pages = Math.max(1, Math.min(100, pages));
   }

   public List<Integer> menuSlots() {
      return this.menuSlots;
   }

   public boolean layoutPaginated() {
      return this.layoutPaginated;
   }

   public void setLayoutPaginated(boolean layoutPaginated) {
      this.layoutPaginated = layoutPaginated;
   }

   public Map<Integer, String> layoutByPage() {
      return this.layoutByPage;
   }

   public String layoutForPage(int page) {
      if (this.layoutPaginated) {
         String named = this.layoutByPage.get(page);
         if (named != null && !named.isBlank()) {
            return named;
         }
      }
      String global = this.layoutByPage.get(1);
      return global == null || global.isBlank() ? "default" : global;
   }

   public ShopEnums.ShopCurrency defaultCurrency() {
      return this.defaultCurrency;
   }

   public void setDefaultCurrency(ShopEnums.ShopCurrency defaultCurrency) {
      this.defaultCurrency = defaultCurrency == null ? ShopEnums.ShopCurrency.MONEY : defaultCurrency;
   }

   public Map<String, VirtualProduct> products() {
      return this.products;
   }

   public VirtualProduct product(String key) {
      return key == null ? null : this.products.get(key);
   }

   public VirtualProduct productAt(int page, int slot) {
      for (VirtualProduct product : this.products.values()) {
         if (!product.rotating() && product.page() == page && product.slot() == slot) {
            return product;
         }
      }
      return null;
   }

   public List<VirtualProduct> normalProducts() {
      ArrayList<VirtualProduct> list = new ArrayList<>();
      for (VirtualProduct product : this.products.values()) {
         if (!product.rotating()) {
            list.add(product);
         }
      }
      return list;
   }

   public List<VirtualProduct> rotatingProducts() {
      ArrayList<VirtualProduct> list = new ArrayList<>();
      for (VirtualProduct product : this.products.values()) {
         if (product.rotating()) {
            list.add(product);
         }
      }
      return list;
   }

   public Map<String, ShopRotation> rotations() {
      return this.rotations;
   }

   public ShopRotation rotation(String id) {
      return id == null ? null : this.rotations.get(id);
   }

   public void putProduct(VirtualProduct product) {
      this.products.put(product.key(), product);
   }

   public void removeProduct(String key) {
      this.products.remove(key);
      for (ShopRotation rotation : this.rotations.values()) {
         rotation.itemWeights().remove(key);
      }
   }
}
