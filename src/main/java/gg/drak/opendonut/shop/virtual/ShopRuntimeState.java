package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.DonutSMPCore;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public final class ShopRuntimeState {
   private final Map<UUID, ProductState> products = new LinkedHashMap<>();
   private final Map<UUID, Map<UUID, PlayerLimitState>> playerLimits = new LinkedHashMap<>();
   private final Map<UUID, RotationState> rotations = new LinkedHashMap<>();

   public ProductState product(UUID uuid) {
      return this.products.computeIfAbsent(uuid, ignored -> new ProductState());
   }

   public PlayerLimitState playerLimit(UUID playerId, UUID productId) {
      return this.playerLimits
         .computeIfAbsent(playerId, ignored -> new LinkedHashMap<>())
         .computeIfAbsent(productId, ignored -> new PlayerLimitState());
   }

   public RotationState rotation(UUID uuid) {
      return this.rotations.computeIfAbsent(uuid, ignored -> new RotationState());
   }

   public Map<UUID, ProductState> products() {
      return this.products;
   }

   public Map<UUID, RotationState> rotations() {
      return this.rotations;
   }

   public void load(File file) {
      this.products.clear();
      this.playerLimits.clear();
      this.rotations.clear();
      if (file == null || !file.exists()) {
         return;
      }
      YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
      ConfigurationSection productsSection = config.getConfigurationSection("products");
      if (productsSection != null) {
         for (String key : productsSection.getKeys(false)) {
            UUID uuid = parseUuid(key);
            if (uuid == null) {
               continue;
            }
            ConfigurationSection section = productsSection.getConfigurationSection(key);
            if (section == null) {
               continue;
            }
            ProductState state = new ProductState();
            state.setStock(section.getInt("stock", 0));
            state.setRestockAt(section.getLong("restock-at", 0L));
            state.setBuyOffset(section.getDouble("buy-offset", 0.0D));
            state.setSellOffset(section.getDouble("sell-offset", 0.0D));
            state.setBuyPrice(section.getDouble("buy-price", -1.0D));
            state.setSellPrice(section.getDouble("sell-price", -1.0D));
            state.setPriceExpireAt(section.getLong("price-expire-at", 0L));
            state.setStabilizeAt(section.getLong("stabilize-at", 0L));
            this.products.put(uuid, state);
         }
      }
      ConfigurationSection playersSection = config.getConfigurationSection("players");
      if (playersSection != null) {
         for (String playerKey : playersSection.getKeys(false)) {
            UUID playerId = parseUuid(playerKey);
            if (playerId == null) {
               continue;
            }
            ConfigurationSection productsForPlayer = playersSection.getConfigurationSection(playerKey);
            if (productsForPlayer == null) {
               continue;
            }
            LinkedHashMap<UUID, PlayerLimitState> map = new LinkedHashMap<>();
            for (String productKey : productsForPlayer.getKeys(false)) {
               UUID productId = parseUuid(productKey);
               ConfigurationSection section = productsForPlayer.getConfigurationSection(productKey);
               if (productId == null || section == null) {
                  continue;
               }
               PlayerLimitState state = new PlayerLimitState();
               state.setBuys(section.getInt("buys", 0));
               state.setSells(section.getInt("sells", 0));
               state.setResetAt(section.getLong("reset-at", 0L));
               map.put(productId, state);
            }
            this.playerLimits.put(playerId, map);
         }
      }
      ConfigurationSection rotationsSection = config.getConfigurationSection("rotations");
      if (rotationsSection != null) {
         for (String key : rotationsSection.getKeys(false)) {
            UUID uuid = parseUuid(key);
            ConfigurationSection section = rotationsSection.getConfigurationSection(key);
            if (uuid == null || section == null) {
               continue;
            }
            RotationState state = new RotationState();
            state.setNextAt(section.getLong("next-at", 0L));
            ConfigurationSection items = section.getConfigurationSection("items");
            if (items != null) {
               for (String pageKey : items.getKeys(false)) {
                  try {
                     state.itemsByPage().put(Integer.parseInt(pageKey), items.getStringList(pageKey));
                  } catch (NumberFormatException ignored) {
                  }
               }
            }
            this.rotations.put(uuid, state);
         }
      }
   }

   public void save(File file) throws IOException {
      YamlConfiguration config = new YamlConfiguration();
      for (Map.Entry<UUID, ProductState> entry : this.products.entrySet()) {
         String path = "products." + entry.getKey();
         ProductState state = entry.getValue();
         config.set(path + ".stock", state.stock());
         config.set(path + ".restock-at", state.restockAt());
         config.set(path + ".buy-offset", state.buyOffset());
         config.set(path + ".sell-offset", state.sellOffset());
         config.set(path + ".buy-price", state.buyPrice());
         config.set(path + ".sell-price", state.sellPrice());
         config.set(path + ".price-expire-at", state.priceExpireAt());
         config.set(path + ".stabilize-at", state.stabilizeAt());
      }
      for (Map.Entry<UUID, Map<UUID, PlayerLimitState>> playerEntry : this.playerLimits.entrySet()) {
         for (Map.Entry<UUID, PlayerLimitState> productEntry : playerEntry.getValue().entrySet()) {
            String path = "players." + playerEntry.getKey() + "." + productEntry.getKey();
            PlayerLimitState state = productEntry.getValue();
            config.set(path + ".buys", state.buys());
            config.set(path + ".sells", state.sells());
            config.set(path + ".reset-at", state.resetAt());
         }
      }
      for (Map.Entry<UUID, RotationState> entry : this.rotations.entrySet()) {
         String path = "rotations." + entry.getKey();
         RotationState state = entry.getValue();
         config.set(path + ".next-at", state.nextAt());
         for (Map.Entry<Integer, java.util.List<String>> page : state.itemsByPage().entrySet()) {
            config.set(path + ".items." + page.getKey(), page.getValue());
         }
      }
      File parent = file.getParentFile();
      if (parent != null && !parent.exists()) {
         parent.mkdirs();
      }
      config.save(file);
   }

   public static File stateFile() {
      return new File(DonutSMPCore.getInstance().getDataFolder(), "guis/shop/state.yml");
   }

   private static UUID parseUuid(String raw) {
      try {
         return UUID.fromString(raw);
      } catch (IllegalArgumentException ignored) {
         return null;
      }
   }

   public static final class ProductState {
      private int stock;
      private long restockAt;
      private double buyOffset;
      private double sellOffset;
      private double buyPrice = -1.0D;
      private double sellPrice = -1.0D;
      private long priceExpireAt;
      private long stabilizeAt;

      public int stock() {
         return this.stock;
      }

      public void setStock(int stock) {
         this.stock = stock;
      }

      public long restockAt() {
         return this.restockAt;
      }

      public void setRestockAt(long restockAt) {
         this.restockAt = restockAt;
      }

      public double buyOffset() {
         return this.buyOffset;
      }

      public void setBuyOffset(double buyOffset) {
         this.buyOffset = buyOffset;
      }

      public double sellOffset() {
         return this.sellOffset;
      }

      public void setSellOffset(double sellOffset) {
         this.sellOffset = sellOffset;
      }

      public double buyPrice() {
         return this.buyPrice;
      }

      public void setBuyPrice(double buyPrice) {
         this.buyPrice = buyPrice;
      }

      public double sellPrice() {
         return this.sellPrice;
      }

      public void setSellPrice(double sellPrice) {
         this.sellPrice = sellPrice;
      }

      public long priceExpireAt() {
         return this.priceExpireAt;
      }

      public void setPriceExpireAt(long priceExpireAt) {
         this.priceExpireAt = priceExpireAt;
      }

      public long stabilizeAt() {
         return this.stabilizeAt;
      }

      public void setStabilizeAt(long stabilizeAt) {
         this.stabilizeAt = stabilizeAt;
      }
   }

   public static final class PlayerLimitState {
      private int buys;
      private int sells;
      private long resetAt;

      public int buys() {
         return this.buys;
      }

      public void setBuys(int buys) {
         this.buys = buys;
      }

      public int sells() {
         return this.sells;
      }

      public void setSells(int sells) {
         this.sells = sells;
      }

      public long resetAt() {
         return this.resetAt;
      }

      public void setResetAt(long resetAt) {
         this.resetAt = resetAt;
      }
   }

   public static final class RotationState {
      private long nextAt;
      private final Map<Integer, java.util.List<String>> itemsByPage = new LinkedHashMap<>();

      public long nextAt() {
         return this.nextAt;
      }

      public void setNextAt(long nextAt) {
         this.nextAt = nextAt;
      }

      public Map<Integer, java.util.List<String>> itemsByPage() {
         return this.itemsByPage;
      }
   }
}
