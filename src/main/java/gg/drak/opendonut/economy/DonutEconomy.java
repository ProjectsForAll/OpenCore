package gg.drak.opendonut.economy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import skido.o0KoOo0o0K;
import skido.oOKoOoOK;

public class DonutEconomy implements Economy {
   private final String currencyName;
   private final String currencyNamePlural;
   private final double startingBalance;
   private final Map<UUID, DonutEconomy.CachedBalance> balanceCache = new ConcurrentHashMap<>();
   private static final long CACHE_DURATION_MS = 5000L;
   private volatile List<DonutEconomy.LeaderboardEntry> leaderboardCache = Collections.emptyList();
   private volatile long lastLeaderboardRefresh = 0L;
   private static final long LEADERBOARD_REFRESH_INTERVAL_MS = 30000L;

   public DonutEconomy() {
      this.currencyName = gg.drak.opendonut.DonutSMPCore.getInstance().getConfig().getString("economy.currency-name", "Dollar");
      this.currencyNamePlural = gg.drak.opendonut.DonutSMPCore.getInstance().getConfig().getString("economy.currency-name-plural", "Dollars");
      this.startingBalance = gg.drak.opendonut.DonutSMPCore.getInstance().getConfig().getDouble("economy.starting-balance", 0.0);
      this.createTable();
      this.migrateTable();
   }

   private void createTable() {
      try (
         Connection var1 = o0KoOo0o0K.getConnection();
         PreparedStatement var2 = var1.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_economy (uuid VARCHAR(36) PRIMARY KEY, balance DOUBLE NOT NULL DEFAULT 0.0, player_name VARCHAR(16))"
         );
      ) {
         var2.executeUpdate();
      } catch (SQLException var9) {
         gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().severe("Failed to create economy table: " + var9.getMessage());
      }
   }

   private void migrateTable() {
      try (Connection var1 = o0KoOo0o0K.getConnection()) {
         try (PreparedStatement var2 = var1.prepareStatement("ALTER TABLE donut_economy ADD COLUMN player_name VARCHAR(16)")) {
            var2.executeUpdate();
            gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().info("[Economy] Added player_name column to donut_economy");
         } catch (SQLException var15) {
         }

         if (o0KoOo0o0K.isMySql()) {
            try (PreparedStatement var20 = var1.prepareStatement(
                  "SELECT COUNT(*) FROM information_schema.statistics WHERE table_name = 'donut_economy' AND index_name = 'idx_economy_balance'"
               )) {
               ResultSet var3 = var20.executeQuery();
               if (var3.next() && var3.getInt(1) == 0) {
                  try (PreparedStatement var4 = var1.prepareStatement("CREATE INDEX idx_economy_balance ON donut_economy(balance DESC)")) {
                     var4.executeUpdate();
                     gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().info("[Economy] Created balance index on donut_economy");
                  }
               }
            }
         } else {
            try (PreparedStatement var19 = var1.prepareStatement("CREATE INDEX IF NOT EXISTS idx_economy_balance ON donut_economy(balance DESC)")) {
               var19.executeUpdate();
            }
         }
      } catch (SQLException var18) {
         gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().warning("[Economy] Migration warning: " + var18.getMessage());
      }
   }

   public void startLeaderboardUpdates() {
      this.refreshLeaderboardAsync();
      oOKoOoOK.getInstance().runTimerAsync(() -> this.refreshLeaderboardSync(), 600L, 600L);
      gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().info("[Economy] Leaderboard cache started (30s refresh interval)");
   }

   public void refreshLeaderboardAsync() {
      oOKoOoOK.getInstance().runAsync(this::refreshLeaderboardSync);
   }

   private void refreshLeaderboardSync() {
      try {
         ArrayList var1 = new ArrayList();
         long var2 = System.currentTimeMillis();

         try (
            Connection var4 = o0KoOo0o0K.getConnection();
            PreparedStatement var5 = var4.prepareStatement("SELECT uuid, player_name, balance FROM donut_economy WHERE balance > 0 ORDER BY balance DESC");
            ResultSet var6 = var5.executeQuery();
         ) {
            while (var6.next()) {
               UUID var7 = UUID.fromString(var6.getString("uuid"));
               String var8 = var6.getString("player_name");
               double var9 = var6.getDouble("balance");
               var1.add(new DonutEconomy.LeaderboardEntry(var7, var8, var9));
               this.putIfNewer(var7, var9, var2);
            }
         }

         this.leaderboardCache = var1;
         this.lastLeaderboardRefresh = System.currentTimeMillis();
      } catch (SQLException var17) {
         gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().warning("[Economy] Failed to refresh leaderboard cache: " + var17.getMessage());
      }
   }

   public void forceLeaderboardRefresh() {
      this.lastLeaderboardRefresh = 0L;
      this.refreshLeaderboardAsync();
   }

   public List<DonutEconomy.LeaderboardEntry> getLeaderboardCache() {
      return this.leaderboardCache;
   }

   public List<DonutEconomy.LeaderboardEntry> getLeaderboardPage(int var1, int var2) {
      List var3 = this.leaderboardCache;
      int var4 = var1 * var2;
      if (var4 >= var3.size()) {
         return Collections.emptyList();
      } else {
         int var5 = Math.min(var4 + var2, var3.size());
         return var3.subList(var4, var5);
      }
   }

   public int getLeaderboardSize() {
      return this.leaderboardCache.size();
   }

   public boolean isLeaderboardReady() {
      return this.lastLeaderboardRefresh > 0L;
   }

   public int getCachedPlayerRank(UUID var1) {
      List var2 = this.leaderboardCache;

      for (int var3 = 0; var3 < var2.size(); var3++) {
         if (((DonutEconomy.LeaderboardEntry)var2.get(var3)).uuid.equals(var1)) {
            return var3 + 1;
         }
      }

      return -1;
   }

   public DonutEconomy.LeaderboardEntry getCachedPlayerEntry(UUID var1) {
      for (DonutEconomy.LeaderboardEntry var4 : this.leaderboardCache) {
         if (var4.uuid.equals(var1)) {
            return var4;
         }
      }

      return null;
   }

   public int searchLeaderboardByName(String var1) {
      if (var1 != null && !var1.isEmpty()) {
         String var2 = var1.toLowerCase();
         List var3 = this.leaderboardCache;

         for (int var4 = 0; var4 < var3.size(); var4++) {
            DonutEconomy.LeaderboardEntry var5 = (DonutEconomy.LeaderboardEntry)var3.get(var4);
            if (var5.playerName != null && var5.playerName.toLowerCase().contains(var2)) {
               return var4;
            }
         }

         return -1;
      } else {
         return -1;
      }
   }

   public void updatePlayerName(UUID var1, String var2) {
      oOKoOoOK.getInstance().runAsync(() -> {
         try (
            Connection var2x = o0KoOo0o0K.getConnection();
            PreparedStatement var3 = var2x.prepareStatement("UPDATE donut_economy SET player_name = ? WHERE uuid = ?");
         ) {
            var3.setString(1, var2);
            var3.setString(2, var1.toString());
            var3.executeUpdate();
         } catch (SQLException var10) {
         }
      });
   }

   public boolean isEnabled() {
      return true;
   }

   public String getName() {
      return "DonutEconomy";
   }

   public boolean hasBankSupport() {
      return false;
   }

   public int fractionalDigits() {
      return 2;
   }

   public String format(double var1) {
      return String.format("$%,.2f", var1);
   }

   public String currencyNamePlural() {
      return this.currencyNamePlural;
   }

   public String currencyNameSingular() {
      return this.currencyName;
   }

   public boolean hasAccount(String var1) {
      OfflinePlayer var2 = Bukkit.getOfflinePlayer(var1);
      return this.hasAccount(var2);
   }

   public boolean hasAccount(OfflinePlayer var1) {
      return this.hasAccount(var1.getUniqueId());
   }

   public boolean hasAccount(String var1, String var2) {
      return this.hasAccount(var1);
   }

   public boolean hasAccount(OfflinePlayer var1, String var2) {
      return this.hasAccount(var1);
   }

   private boolean hasAccount(UUID var1) {
      DonutEconomy.CachedBalance var2 = this.balanceCache.get(var1);
      if (var2 != null) {
         return true;
      } else {
         this.refreshBalanceAsync(var1);
         return true;
      }
   }

   public double getBalance(String var1) {
      OfflinePlayer var2 = Bukkit.getOfflinePlayer(var1);
      return this.getBalance(var2);
   }

   public double getBalance(OfflinePlayer var1) {
      return this.getBalance(var1.getUniqueId());
   }

   public double getBalance(String var1, String var2) {
      return this.getBalance(var1);
   }

   public double getBalance(OfflinePlayer var1, String var2) {
      return this.getBalance(var1);
   }

   private double getBalance(UUID var1) {
      DonutEconomy.CachedBalance var2 = this.balanceCache.get(var1);
      if (var2 != null && !var2.isExpired()) {
         return var2.balance;
      } else if (var2 != null) {
         this.refreshBalanceAsync(var1);
         return var2.balance;
      } else {
         this.refreshBalanceAsync(var1);
         return this.startingBalance;
      }
   }

   private void refreshBalanceAsync(UUID var1) {
      long var2 = System.currentTimeMillis();
      oOKoOoOK.getInstance().runAsync(() -> {
         try (
            Connection var4 = o0KoOo0o0K.getConnection();
            PreparedStatement var5 = var4.prepareStatement("SELECT balance FROM donut_economy WHERE uuid = ?");
         ) {
            var5.setString(1, var1.toString());

            try (ResultSet var6 = var5.executeQuery()) {
               double var7 = var6.next() ? var6.getDouble("balance") : 0.0;
               this.putIfNewer(var1, var7, var2);
            }
         } catch (SQLException var15) {
         }
      });
   }

   public Double getCachedBalance(UUID var1) {
      DonutEconomy.CachedBalance var2 = this.balanceCache.get(var1);
      return var2 != null ? var2.balance : null;
   }

   public void preloadBalance(UUID var1) {
      // Join runs on the server thread — never borrow Hikari here. Inventory sync (and other
      // async DB work) can hold the only available SQLite connection for a long time; waiting
      // on the pool from PlayerJoinEvent freezes the whole server.
      long startedAt = System.currentTimeMillis();
      this.balanceCache.putIfAbsent(var1, new DonutEconomy.CachedBalance(this.startingBalance, startedAt));

      String playerName = "Unknown";
      OfflinePlayer offline = Bukkit.getOfflinePlayer(var1);
      if (offline.getName() != null) {
         playerName = offline.getName();
      }
      String resolvedName = playerName;

      oOKoOoOK.getInstance().runAsync(() -> this.preloadBalanceSync(var1, resolvedName, startedAt));
   }

   private void preloadBalanceSync(UUID uuid, String playerName, long startedAt) {
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         String insertSql = o0KoOo0o0K.isMySql()
            ? "INSERT IGNORE INTO donut_economy (uuid, balance, player_name) VALUES (?, ?, ?)"
            : "INSERT OR IGNORE INTO donut_economy (uuid, balance, player_name) VALUES (?, ?, ?)";

         try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
            insert.setString(1, uuid.toString());
            insert.setDouble(2, this.startingBalance);
            insert.setString(3, playerName);
            insert.executeUpdate();
         }

         try (PreparedStatement select = connection.prepareStatement("SELECT balance FROM donut_economy WHERE uuid = ?")) {
            select.setString(1, uuid.toString());
            try (ResultSet result = select.executeQuery()) {
               double balance = result.next() ? result.getDouble("balance") : this.startingBalance;
               this.putIfNewer(uuid, balance, startedAt);
            }
         }
      } catch (SQLException exception) {
         gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().warning(
            "[Economy] Failed to preload balance for " + uuid + ": " + exception.getMessage()
         );
      }
   }

   private void putIfNewer(UUID var1, double var2, long var4) {
      this.balanceCache
         .compute(
            var1, (var4x, var5) -> (DonutEconomy.CachedBalance)(var5 != null && var5.timestamp > var4 ? var5 : new DonutEconomy.CachedBalance(var2, var4))
         );
   }

   public void invalidateCache(UUID var1) {
      this.balanceCache.remove(var1);
   }

   public void clearCache() {
      this.balanceCache.clear();
   }

   public boolean has(String var1, double var2) {
      return this.getBalance(var1) >= var2;
   }

   public boolean has(OfflinePlayer var1, double var2) {
      return this.getBalance(var1) >= var2;
   }

   public boolean has(String var1, String var2, double var3) {
      return this.has(var1, var3);
   }

   public boolean has(OfflinePlayer var1, String var2, double var3) {
      return this.has(var1, var3);
   }

   public EconomyResponse withdrawPlayer(String var1, double var2) {
      OfflinePlayer var4 = Bukkit.getOfflinePlayer(var1);
      return this.withdrawPlayer(var4, var2);
   }

   public EconomyResponse withdrawPlayer(OfflinePlayer var1, double var2) {
      if (var2 < 0.0) {
         return new EconomyResponse(0.0, this.getBalance(var1), ResponseType.FAILURE, "Cannot withdraw negative amounts");
      } else {
         if (!this.hasAccount(var1)) {
            this.createPlayerAccount(var1);
         }

         double var4 = this.atomicSubtractBalance(var1.getUniqueId(), var2);
         if (var4 == -1.0) {
            return new EconomyResponse(0.0, this.getBalance(var1), ResponseType.FAILURE, "Insufficient funds");
         } else {
            return var4 == -2.0
               ? new EconomyResponse(0.0, this.getBalance(var1), ResponseType.FAILURE, "Database error during withdrawal")
               : new EconomyResponse(var2, var4, ResponseType.SUCCESS, null);
         }
      }
   }

   public EconomyResponse withdrawPlayer(String var1, String var2, double var3) {
      return this.withdrawPlayer(var1, var3);
   }

   public EconomyResponse withdrawPlayer(OfflinePlayer var1, String var2, double var3) {
      return this.withdrawPlayer(var1, var3);
   }

   public EconomyResponse depositPlayer(String var1, double var2) {
      OfflinePlayer var4 = Bukkit.getOfflinePlayer(var1);
      return this.depositPlayer(var4, var2);
   }

   public EconomyResponse depositPlayer(OfflinePlayer var1, double var2) {
      if (var2 < 0.0) {
         return new EconomyResponse(0.0, this.getBalance(var1), ResponseType.FAILURE, "Cannot deposit negative amounts");
      } else {
         if (!this.hasAccount(var1)) {
            this.createPlayerAccount(var1);
         }

         double var4 = this.atomicAddBalance(var1.getUniqueId(), var2);
         return var4 < 0.0
            ? new EconomyResponse(0.0, this.getBalance(var1), ResponseType.FAILURE, "Database error during deposit")
            : new EconomyResponse(var2, var4, ResponseType.SUCCESS, null);
      }
   }

   public EconomyResponse depositPlayer(String var1, String var2, double var3) {
      return this.depositPlayer(var1, var3);
   }

   public EconomyResponse depositPlayer(OfflinePlayer var1, String var2, double var3) {
      return this.depositPlayer(var1, var3);
   }

   private void setBalance(UUID var1, double var2) {
      try (
         Connection var4 = o0KoOo0o0K.getConnection();
         PreparedStatement var5 = var4.prepareStatement("UPDATE donut_economy SET balance = ? WHERE uuid = ?");
      ) {
         var5.setDouble(1, var2);
         var5.setString(2, var1.toString());
         var5.executeUpdate();
         this.balanceCache.put(var1, new DonutEconomy.CachedBalance(var2));
      } catch (SQLException var12) {
         var12.printStackTrace();
      }
   }

   private double atomicAddBalance(UUID var1, double var2) {
      try {
         double var22;
         try (Connection var4 = o0KoOo0o0K.getConnection()) {
            String var5;
            if (o0KoOo0o0K.isMySql()) {
               var5 = "INSERT INTO donut_economy (uuid, balance, player_name) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE balance = balance + VALUES(balance)";
            } else {
               var5 = "INSERT INTO donut_economy (uuid, balance, player_name) VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET balance = balance + excluded.balance";
            }

            try (PreparedStatement var6 = var4.prepareStatement(var5)) {
               var6.setString(1, var1.toString());
               var6.setDouble(2, var2);
               String var7 = "Unknown";
               OfflinePlayer var8 = Bukkit.getOfflinePlayer(var1);
               if (var8.getName() != null) {
                  var7 = var8.getName();
               }

               var6.setString(3, var7);
               var6.executeUpdate();
            }

            try (PreparedStatement var21 = var4.prepareStatement("SELECT balance FROM donut_economy WHERE uuid = ?")) {
               var21.setString(1, var1.toString());

               try (ResultSet var23 = var21.executeQuery()) {
                  if (var23.next()) {
                     double var24 = var23.getDouble("balance");
                     this.balanceCache.put(var1, new DonutEconomy.CachedBalance(var24));
                     return var24;
                  }
               }
            }

            var22 = -1.0;
         }

         return var22;
      } catch (SQLException var20) {
         var20.printStackTrace();
         return -1.0;
      }
   }

   private double atomicSubtractBalance(UUID var1, double var2) {
      try {
         double var21;
         try (Connection var4 = o0KoOo0o0K.getConnection()) {
            try (PreparedStatement var5 = var4.prepareStatement("UPDATE donut_economy SET balance = balance - ? WHERE uuid = ? AND balance >= ?")) {
               var5.setDouble(1, var2);
               var5.setString(2, var1.toString());
               var5.setDouble(3, var2);
               int var6 = var5.executeUpdate();
               if (var6 == 0) {
                  return -1.0;
               }
            }

            try (PreparedStatement var20 = var4.prepareStatement("SELECT balance FROM donut_economy WHERE uuid = ?")) {
               var20.setString(1, var1.toString());

               try (ResultSet var22 = var20.executeQuery()) {
                  if (var22.next()) {
                     double var23 = var22.getDouble("balance");
                     this.balanceCache.put(var1, new DonutEconomy.CachedBalance(var23));
                     return var23;
                  }
               }
            }

            var21 = -2.0;
         }

         return var21;
      } catch (SQLException var19) {
         var19.printStackTrace();
         return -2.0;
      }
   }

   public boolean createPlayerAccount(String var1) {
      OfflinePlayer var2 = Bukkit.getOfflinePlayer(var1);
      return this.createPlayerAccount(var2);
   }

   public boolean createPlayerAccount(OfflinePlayer var1) {
      UUID uuid = var1.getUniqueId();
      if (this.balanceCache.containsKey(uuid)) {
         return false;
      }

      long startedAt = System.currentTimeMillis();
      DonutEconomy.CachedBalance previous = this.balanceCache.putIfAbsent(
         uuid,
         new DonutEconomy.CachedBalance(this.startingBalance, startedAt)
      );
      if (previous != null) {
         return false;
      }

      String playerName = var1.getName() != null ? var1.getName() : "Unknown";
      // Persist off-thread so Vault account creation during join cannot stall the server.
      oOKoOoOK.getInstance().runAsync(() -> this.preloadBalanceSync(uuid, playerName, startedAt));
      return true;
   }

   public boolean createPlayerAccount(String var1, String var2) {
      return this.createPlayerAccount(var1);
   }

   public boolean createPlayerAccount(OfflinePlayer var1, String var2) {
      return this.createPlayerAccount(var1);
   }

   public EconomyResponse createBank(String var1, String var2) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse createBank(String var1, OfflinePlayer var2) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse deleteBank(String var1) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse bankBalance(String var1) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse bankHas(String var1, double var2) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse bankWithdraw(String var1, double var2) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse bankDeposit(String var1, double var2) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse isBankOwner(String var1, String var2) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse isBankOwner(String var1, OfflinePlayer var2) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse isBankMember(String var1, String var2) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public EconomyResponse isBankMember(String var1, OfflinePlayer var2) {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks not supported");
   }

   public List<String> getBanks() {
      return new ArrayList<>();
   }

   public void setPlayerBalance(OfflinePlayer var1, double var2) {
      if (!this.hasAccount(var1)) {
         this.createPlayerAccount(var1);
      }

      this.setBalance(var1.getUniqueId(), var2);
   }

   @Deprecated
   public List<DonutEconomy.BalanceEntry> getTopBalances(int var1) {
      ArrayList var2 = new ArrayList();
      long var3 = System.currentTimeMillis();

      try (
         Connection var5 = o0KoOo0o0K.getConnection();
         PreparedStatement var6 = var5.prepareStatement("SELECT uuid, balance FROM donut_economy ORDER BY balance DESC LIMIT ?");
      ) {
         var6.setInt(1, var1);

         try (ResultSet var7 = var6.executeQuery()) {
            while (var7.next()) {
               UUID var8 = UUID.fromString(var7.getString("uuid"));
               double var9 = var7.getDouble("balance");
               var2.add(new DonutEconomy.BalanceEntry(var8, var9));
               this.putIfNewer(var8, var9, var3);
            }
         }
      } catch (SQLException var17) {
         var17.printStackTrace();
      }

      return var2;
   }

   @Deprecated
   public List<DonutEconomy.BalanceEntry> getBalancesAbove(double var1) {
      ArrayList var3 = new ArrayList();
      long var4 = System.currentTimeMillis();

      try (
         Connection var6 = o0KoOo0o0K.getConnection();
         PreparedStatement var7 = var6.prepareStatement("SELECT uuid, balance FROM donut_economy WHERE balance > ? ORDER BY balance DESC");
      ) {
         var7.setDouble(1, var1);

         try (ResultSet var8 = var7.executeQuery()) {
            while (var8.next()) {
               UUID var9 = UUID.fromString(var8.getString("uuid"));
               double var10 = var8.getDouble("balance");
               var3.add(new DonutEconomy.BalanceEntry(var9, var10));
               this.putIfNewer(var9, var10, var4);
            }
         }
      } catch (SQLException var18) {
         var18.printStackTrace();
      }

      return var3;
   }

   @Deprecated
   public int getPlayerRank(UUID var1) {
      try (
         Connection var2 = o0KoOo0o0K.getConnection();
         PreparedStatement var3 = var2.prepareStatement(
            "SELECT COUNT(*) + 1 as rank FROM donut_economy WHERE balance > (SELECT COALESCE(balance, 0) FROM donut_economy WHERE uuid = ?)"
         );
      ) {
         var3.setString(1, var1.toString());

         try (ResultSet var4 = var3.executeQuery()) {
            return var4.next() ? var4.getInt("rank") : 0;
         }
      } catch (SQLException var13) {
         var13.printStackTrace();
         return 0;
      }
   }

   @Deprecated
   public static class BalanceEntry {
      public final UUID uuid;
      public final double balance;

      public BalanceEntry(UUID var1, double var2) {
         this.uuid = var1;
         this.balance = var2;
      }
   }

   private static class CachedBalance {
      final double balance;
      final long timestamp;

      CachedBalance(double var1) {
         this.balance = var1;
         this.timestamp = System.currentTimeMillis();
      }

      CachedBalance(double var1, long var3) {
         this.balance = var1;
         this.timestamp = var3;
      }

      boolean isExpired() {
         return System.currentTimeMillis() - this.timestamp > 5000L;
      }
   }

   public static class LeaderboardEntry {
      public final UUID uuid;
      public final String playerName;
      public final double balance;

      public LeaderboardEntry(UUID var1, String var2, double var3) {
         this.uuid = var1;
         this.playerName = var2 != null ? var2 : "Unknown";
         this.balance = var3;
      }
   }
}
