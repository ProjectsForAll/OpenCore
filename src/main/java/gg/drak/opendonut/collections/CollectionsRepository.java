package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.SchemaMigrations;
import gg.drak.opendonut.database.SeasonConfig;
import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class CollectionsRepository {
   public CollectionsRepository() {
      this.createTable();
   }

   private void createTable() {
      SchemaMigrations.ensureStatsSeasonSchema();
   }

   /** Distinct collection owners for the active season (uuid → last known name). */
   public Map<UUID, String> listAllPlayers() {
      LinkedHashMap<UUID, String> players = new LinkedHashMap<>();
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, MAX(player_name) AS player_name FROM donut_collections WHERE season_id = ? GROUP BY uuid"
         )
      ) {
         statement.setInt(1, seasonId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  UUID uuid = UUID.fromString(result.getString("uuid"));
                  String name = result.getString("player_name");
                  players.put(uuid, name == null || name.isBlank() ? uuid.toString() : name);
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Failed to list players: " + exception.getMessage()
         );
      }
      return players;
   }

   public Map<UUID, Map<String, Long>> loadAllAmounts() {
      return this.loadAllData().amounts();
   }

   /** Loads collection amounts and names in one indexed table scan. */
   public CollectionLoadResult loadAllData() {
      HashMap<UUID, Map<String, Long>> all = new HashMap<>();
      LinkedHashMap<UUID, String> players = new LinkedHashMap<>();
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, player_name, collection_id, amount FROM donut_collections WHERE season_id = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  UUID uuid = UUID.fromString(result.getString("uuid"));
                  String name = result.getString("player_name");
                  if (!players.containsKey(uuid) && name != null && !name.isBlank()) {
                     players.put(uuid, name);
                  }
                  String id = result.getString("collection_id");
                  if (id == null) {
                     continue;
                  }
                  all.computeIfAbsent(uuid, ignored -> new HashMap<>()).put(id, result.getLong("amount"));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Failed to load all amounts: " + exception.getMessage()
         );
      }
      return new CollectionLoadResult(players, all);
   }

   public Map<UUID, Set<String>> loadAllClaims() {
      HashMap<UUID, Set<String>> all = new HashMap<>();
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, collection_id, tier FROM donut_collection_tier_claims WHERE season_id = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  UUID uuid = UUID.fromString(result.getString("uuid"));
                  all.computeIfAbsent(uuid, ignored -> new HashSet<>())
                     .add(claimKey(result.getString("collection_id"), result.getInt("tier")));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Failed to load all claims: " + exception.getMessage()
         );
      }
      return all;
   }

   public boolean saveAll(UUID uuid, String playerName, Map<String, Long> amounts) {
      if (uuid == null || amounts == null || amounts.isEmpty()) {
         return true;
      }
      int seasonId = SeasonConfig.current();
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_collections (season_id, uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE amount = VALUES(amount), player_name = VALUES(player_name)"
         : "INSERT INTO donut_collections (season_id, uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?, ?) "
            + "ON CONFLICT(season_id, uuid, collection_id) DO UPDATE SET amount = excluded.amount, player_name = excluded.player_name";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         String name = playerName == null ? "" : playerName;
         for (Map.Entry<String, Long> entry : amounts.entrySet()) {
            if (entry.getKey() == null) {
               continue;
            }
            statement.setInt(1, seasonId);
            statement.setString(2, uuid.toString());
            statement.setString(3, entry.getKey());
            statement.setLong(4, Math.max(0L, entry.getValue() == null ? 0L : entry.getValue()));
            statement.setString(5, name);
            statement.addBatch();
         }
         statement.executeBatch();
         return true;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Failed to save collection amounts: " + exception.getMessage()
         );
         return false;
      }
   }

   public Map<String, Long> loadAll(UUID uuid) {
      HashMap<String, Long> amounts = new HashMap<>();
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT collection_id, amount FROM donut_collections WHERE season_id = ? AND uuid = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               amounts.put(result.getString("collection_id"), result.getLong("amount"));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Collections] Failed to load collections: " + exception.getMessage());
      }
      return amounts;
   }

   public long getAmount(UUID uuid, String collectionId) {
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT amount FROM donut_collections WHERE season_id = ? AND uuid = ? AND collection_id = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, uuid.toString());
         statement.setString(3, collectionId);
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return result.getLong("amount");
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Collections] Failed to load amount: " + exception.getMessage());
      }
      return 0L;
   }

   public boolean setAmount(UUID uuid, String playerName, String collectionId, long amount) {
      long safeAmount = Math.max(0L, amount);
      int seasonId = SeasonConfig.current();
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_collections (season_id, uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE amount = VALUES(amount), player_name = VALUES(player_name)"
         : "INSERT INTO donut_collections (season_id, uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?, ?) "
            + "ON CONFLICT(season_id, uuid, collection_id) DO UPDATE SET amount = excluded.amount, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, uuid.toString());
         statement.setString(3, collectionId);
         statement.setLong(4, safeAmount);
         statement.setString(5, playerName);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Collections] Failed to set collection amount: " + exception.getMessage());
         return false;
      }
   }

   public boolean increment(UUID uuid, String playerName, String collectionId, long delta) {
      if (delta <= 0L) {
         return false;
      }

      int seasonId = SeasonConfig.current();
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_collections (season_id, uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE amount = amount + VALUES(amount), player_name = VALUES(player_name)"
         : "INSERT INTO donut_collections (season_id, uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?, ?) "
            + "ON CONFLICT(season_id, uuid, collection_id) DO UPDATE SET amount = amount + excluded.amount, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, uuid.toString());
         statement.setString(3, collectionId);
         statement.setLong(4, delta);
         statement.setString(5, playerName);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Collections] Failed to increment collection: " + exception.getMessage());
         return false;
      }
   }

   public List<CollectionsService.LeaderboardEntry> getLeaderboard(String collectionId, int limit) {
      if (limit <= 0) {
         return List.of();
      }

      int seasonId = SeasonConfig.current();
      ArrayList<CollectionsService.LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, player_name, amount FROM donut_collections "
               + "WHERE season_id = ? AND collection_id = ? ORDER BY amount DESC, player_name ASC LIMIT ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, collectionId);
         statement.setInt(3, limit);
         try (ResultSet result = statement.executeQuery()) {
            int rank = 1;
            while (result.next()) {
               entries.add(
                  new CollectionsService.LeaderboardEntry(
                     rank++,
                     UUID.fromString(result.getString("uuid")),
                     result.getString("player_name"),
                     result.getLong("amount")
                  )
               );
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Collections] Failed to load leaderboard: " + exception.getMessage());
      }
      return entries;
   }

   public List<LeaderboardEntry> getOverallLeaderboard(int limit) {
      if (limit <= 0) {
         return List.of();
      }

      int seasonId = SeasonConfig.current();
      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, MAX(player_name) AS player_name, SUM(amount) AS total "
               + "FROM donut_collections WHERE season_id = ? GROUP BY uuid ORDER BY total DESC, player_name ASC LIMIT ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setInt(2, limit);
         try (ResultSet result = statement.executeQuery()) {
            int rank = 1;
            while (result.next()) {
               entries.add(LeaderboardEntry.of(
                  rank++,
                  UUID.fromString(result.getString("uuid")),
                  result.getString("player_name"),
                  result.getLong("total")
               ));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Failed to load overall leaderboard: " + exception.getMessage()
         );
      }
      return entries;
   }

   public List<LeaderboardEntry> getIdsLeaderboard(Collection<String> collectionIds, int limit) {
      if (limit <= 0 || collectionIds == null || collectionIds.isEmpty()) {
         return List.of();
      }

      StringBuilder placeholders = new StringBuilder();
      for (int i = 0; i < collectionIds.size(); i++) {
         if (i > 0) {
            placeholders.append(',');
         }
         placeholders.append('?');
      }

      String sql = "SELECT uuid, MAX(player_name) AS player_name, SUM(amount) AS total "
         + "FROM donut_collections WHERE season_id = ? AND collection_id IN (" + placeholders + ") "
         + "GROUP BY uuid ORDER BY total DESC, player_name ASC LIMIT ?";

      int seasonId = SeasonConfig.current();
      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         int index = 1;
         statement.setInt(index++, seasonId);
         for (String id : collectionIds) {
            statement.setString(index++, id);
         }
         statement.setInt(index, limit);
         try (ResultSet result = statement.executeQuery()) {
            int rank = 1;
            while (result.next()) {
               entries.add(LeaderboardEntry.of(
                  rank++,
                  UUID.fromString(result.getString("uuid")),
                  result.getString("player_name"),
                  result.getLong("total")
               ));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Failed to load category/ids leaderboard: " + exception.getMessage()
         );
      }
      return entries;
   }

   public List<LeaderboardEntry> getCollectionLeaderboardEntries(String collectionId, int limit) {
      List<CollectionsService.LeaderboardEntry> legacy = this.getLeaderboard(collectionId, limit);
      ArrayList<LeaderboardEntry> entries = new ArrayList<>(legacy.size());
      for (CollectionsService.LeaderboardEntry entry : legacy) {
         entries.add(LeaderboardEntry.of(entry.rank(), entry.uuid(), entry.playerName(), entry.amount()));
      }
      return entries;
   }

   /** Claim keys are stored as {@code collectionId:tier}. */
   public Set<String> loadClaims(UUID uuid) {
      HashSet<String> claims = new HashSet<>();
      if (uuid == null) {
         return claims;
      }
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT collection_id, tier FROM donut_collection_tier_claims WHERE season_id = ? AND uuid = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               claims.add(claimKey(result.getString("collection_id"), result.getInt("tier")));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Failed to load tier claims: " + exception.getMessage()
         );
      }
      return claims;
   }

   /**
    * Atomically records a claim. Returns {@code true} only when a new claim row was inserted.
    */
   public boolean tryClaimTier(UUID uuid, String collectionId, int tier, long karmaAwarded) {
      if (uuid == null || collectionId == null || tier < 1) {
         return false;
      }
      int seasonId = SeasonConfig.current();
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT IGNORE INTO donut_collection_tier_claims (season_id, uuid, collection_id, tier, claimed_at, karma_awarded) "
            + "VALUES (?, ?, ?, ?, ?, ?)"
         : "INSERT OR IGNORE INTO donut_collection_tier_claims (season_id, uuid, collection_id, tier, claimed_at, karma_awarded) "
            + "VALUES (?, ?, ?, ?, ?, ?)";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, uuid.toString());
         statement.setString(3, collectionId);
         statement.setInt(4, tier);
         statement.setLong(5, System.currentTimeMillis());
         statement.setLong(6, Math.max(0L, karmaAwarded));
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Failed to claim tier reward: " + exception.getMessage()
         );
         return false;
      }
   }

   public static String claimKey(String collectionId, int tier) {
      return collectionId + ":" + tier;
   }

   public record CollectionLoadResult(Map<UUID, String> players, Map<UUID, Map<String, Long>> amounts) {
   }
}
