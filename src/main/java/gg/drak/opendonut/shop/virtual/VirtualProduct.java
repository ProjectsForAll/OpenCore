package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.shop.ShopItemMetadata;
import gg.drak.opendonut.shop.virtual.ShopEnums.ProductType;
import gg.drak.opendonut.shop.virtual.ShopEnums.ShopCurrency;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public final class VirtualProduct {
   private String key;
   private UUID uuid = UUID.randomUUID();
   private ProductType type = ProductType.ITEM;
   private ShopCurrency currency = ShopCurrency.MONEY;
   private ItemStack item;
   private String material = "STONE";
   private int amount = 1;
   private String displayName;
   private List<String> lore = new ArrayList<>();
   private List<String> enchantments = new ArrayList<>();
   private List<String> effects = new ArrayList<>();
   private boolean compareNbt = true;
   private List<String> commands = new ArrayList<>();
   private final ProductPricing pricing = new ProductPricing();
   private int slot = -1;
   private int page = 1;
   private boolean rotating;
   private final Set<String> allowedRanks = new LinkedHashSet<>();
   private final Set<String> forbiddenRanks = new LinkedHashSet<>();
   private final Set<String> requiredPermissions = new LinkedHashSet<>();
   private final Set<String> forbiddenPermissions = new LinkedHashSet<>();
   private final StockOptions stock = new StockOptions();
   private final LimitOptions limits = new LimitOptions();

   public String key() {
      return this.key;
   }

   public void setKey(String key) {
      this.key = key;
   }

   public UUID uuid() {
      return this.uuid;
   }

   public void setUuid(UUID uuid) {
      this.uuid = uuid == null ? UUID.randomUUID() : uuid;
   }

   public ProductType type() {
      return this.type;
   }

   public void setType(ProductType type) {
      this.type = type == null ? ProductType.ITEM : type;
   }

   public ShopCurrency currency() {
      return this.currency;
   }

   public void setCurrency(ShopCurrency currency) {
      this.currency = currency == null ? ShopCurrency.MONEY : currency;
   }

   public ItemStack storedItem() {
      return this.item == null ? null : this.item.clone();
   }

   public void setItem(ItemStack item) {
      this.item = item == null ? null : item.clone();
      if (this.item != null) {
         this.material = this.item.getType().name();
         this.amount = Math.max(1, this.item.getAmount());
         this.displayName = ShopItemMetadata.displayNameOf(this.item);
         this.lore = new ArrayList<>(ShopItemMetadata.playerLoreOf(this.item));
         this.enchantments = ShopItemMetadata.encodeEnchantments(this.item);
         this.effects = ShopItemMetadata.encodeEffects(this.item);
      }
   }

   public String material() {
      return this.material;
   }

   public void setMaterial(String material) {
      this.material = material == null || material.isBlank() ? "STONE" : material;
   }

   public int amount() {
      return this.amount;
   }

   public void setAmount(int amount) {
      this.amount = Math.max(1, amount);
   }

   public String displayName() {
      return this.displayName;
   }

   public void setDisplayName(String displayName) {
      this.displayName = displayName;
   }

   public List<String> lore() {
      return this.lore;
   }

   public void setLore(List<String> lore) {
      this.lore = lore == null ? new ArrayList<>() : new ArrayList<>(lore);
   }

   public List<String> enchantments() {
      return this.enchantments;
   }

   public void setEnchantments(List<String> enchantments) {
      this.enchantments = enchantments == null ? new ArrayList<>() : new ArrayList<>(enchantments);
   }

   public List<String> effects() {
      return this.effects;
   }

   public void setEffects(List<String> effects) {
      this.effects = effects == null ? new ArrayList<>() : new ArrayList<>(effects);
   }

   public boolean compareNbt() {
      return this.compareNbt;
   }

   public void setCompareNbt(boolean compareNbt) {
      this.compareNbt = compareNbt;
   }

   public List<String> commands() {
      return this.commands;
   }

   public void setCommands(List<String> commands) {
      this.commands = commands == null ? new ArrayList<>() : new ArrayList<>(commands);
   }

   public ProductPricing pricing() {
      return this.pricing;
   }

   public int slot() {
      return this.slot;
   }

   public void setSlot(int slot) {
      this.slot = slot;
   }

   public int page() {
      return this.page;
   }

   public void setPage(int page) {
      this.page = Math.max(1, page);
   }

   public boolean rotating() {
      return this.rotating;
   }

   public void setRotating(boolean rotating) {
      this.rotating = rotating;
   }

   public Set<String> allowedRanks() {
      return this.allowedRanks;
   }

   public Set<String> forbiddenRanks() {
      return this.forbiddenRanks;
   }

   public Set<String> requiredPermissions() {
      return this.requiredPermissions;
   }

   public Set<String> forbiddenPermissions() {
      return this.forbiddenPermissions;
   }

   public StockOptions stock() {
      return this.stock;
   }

   public LimitOptions limits() {
      return this.limits;
   }

   public ItemStack createGiveItem() {
      if (this.item != null) {
         ItemStack clone = this.item.clone();
         clone.setAmount(Math.max(1, Math.min(this.amount, clone.getMaxStackSize())));
         return clone;
      }
      Material matched = Material.matchMaterial(this.material);
      ItemStack built = ShopItemMetadata.buildPurchaseTemplate(
         matched == null ? Material.STONE : matched,
         this.displayName,
         this.lore,
         this.enchantments,
         this.effects
      );
      built.setAmount(Math.max(1, Math.min(this.amount, built.getMaxStackSize())));
      return built;
   }

   public ItemStack createIcon() {
      return this.createGiveItem();
   }

   public VirtualProduct copy() {
      VirtualProduct copy = new VirtualProduct();
      copy.key = this.key;
      copy.uuid = this.uuid;
      copy.type = this.type;
      copy.currency = this.currency;
      copy.item = this.item == null ? null : this.item.clone();
      copy.material = this.material;
      copy.amount = this.amount;
      copy.displayName = this.displayName;
      copy.lore = new ArrayList<>(this.lore);
      copy.enchantments = new ArrayList<>(this.enchantments);
      copy.effects = new ArrayList<>(this.effects);
      copy.compareNbt = this.compareNbt;
      copy.commands = new ArrayList<>(this.commands);
      ProductPricing pricingCopy = this.pricing.copy();
      copy.pricing.setType(pricingCopy.type());
      copy.pricing.setBuy(pricingCopy.buy());
      copy.pricing.setSell(pricingCopy.sell());
      copy.pricing.setBuyMin(pricingCopy.buyMin());
      copy.pricing.setBuyMax(pricingCopy.buyMax());
      copy.pricing.setSellMin(pricingCopy.sellMin());
      copy.pricing.setSellMax(pricingCopy.sellMax());
      copy.pricing.setFloatRefresh(pricingCopy.floatRefresh());
      copy.pricing.setFloatIntervalSeconds(pricingCopy.floatIntervalSeconds());
      copy.pricing.floatTimes().putAll(pricingCopy.floatTimes());
      copy.pricing.setRoundDecimals(pricingCopy.roundDecimals());
      copy.pricing.setBuyStart(pricingCopy.buyStart());
      copy.pricing.setBuyOffsetPercent(pricingCopy.buyOffsetPercent());
      copy.pricing.setSellStart(pricingCopy.sellStart());
      copy.pricing.setSellOffsetPercent(pricingCopy.sellOffsetPercent());
      copy.pricing.setMinOffsetPercent(pricingCopy.minOffsetPercent());
      copy.pricing.setMaxOffsetPercent(pricingCopy.maxOffsetPercent());
      copy.pricing.setStabilizeIntervalSeconds(pricingCopy.stabilizeIntervalSeconds());
      copy.pricing.setStabilizeAmountPercent(pricingCopy.stabilizeAmountPercent());
      copy.pricing.setPlayersStart(pricingCopy.playersStart());
      copy.pricing.setPlayersOffsetPercent(pricingCopy.playersOffsetPercent());
      copy.pricing.setPlayersMinOffset(pricingCopy.playersMinOffset());
      copy.pricing.setPlayersMaxOffset(pricingCopy.playersMaxOffset());
      copy.slot = this.slot;
      copy.page = this.page;
      copy.rotating = this.rotating;
      copy.allowedRanks.addAll(this.allowedRanks);
      copy.forbiddenRanks.addAll(this.forbiddenRanks);
      copy.requiredPermissions.addAll(this.requiredPermissions);
      copy.forbiddenPermissions.addAll(this.forbiddenPermissions);
      StockOptions stockCopy = this.stock.copy();
      copy.stock.setEnabled(stockCopy.enabled());
      copy.stock.setCapacity(stockCopy.capacity());
      copy.stock.setRestockMin(stockCopy.restockMin());
      copy.stock.setRestockMax(stockCopy.restockMax());
      copy.stock.setRestockSeconds(stockCopy.restockSeconds());
      LimitOptions limitCopy = this.limits.copy();
      copy.limits.setEnabled(limitCopy.enabled());
      copy.limits.setBuyLimit(limitCopy.buyLimit());
      copy.limits.setSellLimit(limitCopy.sellLimit());
      copy.limits.setResetSeconds(limitCopy.resetSeconds());
      return copy;
   }
}
