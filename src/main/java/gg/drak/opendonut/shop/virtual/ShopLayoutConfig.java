package gg.drak.opendonut.shop.virtual;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;

public final class ShopLayoutConfig {
   private String id = "default";
   private String title = "&8Shop → %shop_name% (%page%/%pages%)";
   private int size = 54;
   private Material previousPage = Material.ARROW;
   private int previousSlot = 45;
   private Material nextPage = Material.ARROW;
   private int nextSlot = 53;
   private Material back = Material.ENDER_EYE;
   private int backSlot = 49;
   private Material balance = Material.PLAYER_HEAD;
   private int balanceSlot = 47;
   private Material sellAll = Material.GOLD_INGOT;
   private int sellAllSlot = 51;

   public String id() {
      return this.id;
   }

   public void setId(String id) {
      this.id = id;
   }

   public String title() {
      return this.title;
   }

   public void setTitle(String title) {
      this.title = title;
   }

   public int size() {
      return this.size;
   }

   public void setSize(int size) {
      this.size = size;
   }

   public Material previousPage() {
      return this.previousPage;
   }

   public int previousSlot() {
      return this.previousSlot;
   }

   public Material nextPage() {
      return this.nextPage;
   }

   public int nextSlot() {
      return this.nextSlot;
   }

   public Material back() {
      return this.back;
   }

   public int backSlot() {
      return this.backSlot;
   }

   public Material balance() {
      return this.balance;
   }

   public int balanceSlot() {
      return this.balanceSlot;
   }

   public Material sellAll() {
      return this.sellAll;
   }

   public int sellAllSlot() {
      return this.sellAllSlot;
   }

   public void setPreviousPage(Material previousPage) {
      this.previousPage = previousPage;
   }

   public void setPreviousSlot(int previousSlot) {
      this.previousSlot = previousSlot;
   }

   public void setNextPage(Material nextPage) {
      this.nextPage = nextPage;
   }

   public void setNextSlot(int nextSlot) {
      this.nextSlot = nextSlot;
   }

   public void setBack(Material back) {
      this.back = back;
   }

   public void setBackSlot(int backSlot) {
      this.backSlot = backSlot;
   }

   public void setBalance(Material balance) {
      this.balance = balance;
   }

   public void setBalanceSlot(int balanceSlot) {
      this.balanceSlot = balanceSlot;
   }

   public void setSellAll(Material sellAll) {
      this.sellAll = sellAll;
   }

   public void setSellAllSlot(int sellAllSlot) {
      this.sellAllSlot = sellAllSlot;
   }

   public static ShopLayoutConfig defaultLayout() {
      return new ShopLayoutConfig();
   }

   public static List<Integer> productSlots() {
      ArrayList<Integer> slots = new ArrayList<>();
      for (int slot = 0; slot < VirtualShop.PRODUCT_SLOTS; slot++) {
         slots.add(slot);
      }
      return slots;
   }

   public Map<String, Object> toMap() {
      LinkedHashMap<String, Object> map = new LinkedHashMap<>();
      map.put("settings.title", this.title);
      map.put("settings.size", this.size);
      map.put("buttons.previous-page.material", this.previousPage.name());
      map.put("buttons.previous-page.slot", this.previousSlot);
      map.put("buttons.next-page.material", this.nextPage.name());
      map.put("buttons.next-page.slot", this.nextSlot);
      map.put("buttons.back.material", this.back.name());
      map.put("buttons.back.slot", this.backSlot);
      map.put("buttons.balance.material", this.balance.name());
      map.put("buttons.balance.slot", this.balanceSlot);
      map.put("buttons.sell-all.material", this.sellAll.name());
      map.put("buttons.sell-all.slot", this.sellAllSlot);
      return map;
   }
}
