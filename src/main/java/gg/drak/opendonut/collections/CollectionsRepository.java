package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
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
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_collections ("
               + "uuid VARCHAR(36) NOT NULL,"
               + "collection_id VARCHAR(64) NOT NULL,"
               + "amount BIGINT NOT NULL DEFAULT 0,"
               + "player_name VARCHAR(16),"
               + "PRIMARY KEY (uuid, collection_id)"
               + ")"
         )
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe("[Collections] Failed to create table: " + exception.getMessage());
      }

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_collection_tier_claims ("
               + "uuid VARCHAR(36) NOT NULL,"
               + "collection_id VARCHAR(64) NOT NULL,"
               + "tier INT NOT NULL,"
               + "claimed_at BIGINT NOT NULL,"
               + "karma_awarded BIGINT NOT NULL DEFAULT 0,"
               + "PRIMARY KEY (uuid, collection_id, tier)"
               + ")"
         )
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe(
            "[Collections] Failed to create tier claims table: " + exception.getMessage()
         );
      }

      this.createIndexIfNeeded();
   }

   private void createIndexIfNeeded() {
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         if (o0KoOo0o0K.isMySql()) {
            try (
               PreparedStatement check = connection.prepareStatement(
                  "SELECT COUNT(*) FROM information_schema.statistics WHERE table_name = 'donut_collections' AND index_name = 'idx_collections_leaderboard'"
               );
               ResultSet result = check.executeQuery()
            ) {
               if (result.next() && result.getInt(1) == 0) {
                  try (PreparedStatement create = connection.prepareStatement(
                     "CREATE INDEX idx_collections_leaderboard ON donut_collections(collection_id, amount DESC)"
                  )) {
                     create.executeUpdate();
                  }
               }
            }
         } else {
            try (PreparedStatement create = connection.prepareStatement(
               "CREATE INDEX IF NOT EXISTS idx_collections_leaderboard ON donut_collections(collection_id, amount DESC)"
            )) {
               create.executeUpdate();
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Collections] Index migration warning: " + exception.getMessage());
      }
   }

   /** Distinct collection owners (uuid → last known name). */
   public Map<UUID, String> listAllPlayers() {
      LinkedHashMap<UUID, String> players = new LinkedHashMap<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, MAX(player_name) AS player_name FROM donut_collections GROUP BY uuid"
         );
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            try {
               UUID uuid = UUID.fromString(result.getString("uuid"));
               String name = result.getString("player_name");
               players.put(uuid, name == null || name.isBlank() ? uuid.toString() : name);
            } catch (IllegalArgumentException ignored) {
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Failed to list players: " + exception.getMessage()
         );
      }
      return players;
   }

   public Map<String, Long> loadAll(UUID uuid) {
      HashMap<String, Long> amounts = new HashMap<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT collection_id, amount FROM donut_collections WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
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
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT amount FROM donut_collections WHERE uuid = ? AND collection_id = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, collectionId);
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
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_collections (uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE amount = VALUES(amount), player_name = VALUES(player_name)"
         : "INSERT INTO donut_collections (uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?) "
            + "ON CONFLICT(uuid, collection_id) DO UPDATE SET amount = excluded.amount, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, collectionId);
         statement.setLong(3, safeAmount);
         statement.setString(4, playerName);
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

      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_collections (uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE amount = amount + VALUES(amount), player_name = VALUES(player_name)"
         : "INSERT INTO donut_collections (uuid, collection_id, amount, player_name) VALUES (?, ?, ?, ?) "
            + "ON CONFLICT(uuid, collection_id) DO UPDATE SET amount = amount + excluded.amount, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, collectionId);
         statement.setLong(3, delta);
         statement.setString(4, playerName);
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

      ArrayList<CollectionsService.LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, player_name, amount FROM donut_collections WHERE collection_id = ? ORDER BY amount DESC, player_name ASC LIMIT ?"
         )
      ) {
         statement.setString(1, collectionId);
         statement.setInt(2, limit);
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

      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, MAX(player_name) AS player_name, SUM(amount) AS total "
               + "FROM donut_collections GROUP BY uuid ORDER BY total DESC, player_name ASC LIMIT ?"
         )
      ) {
         statement.setInt(1, limit);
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
         + "FROM donut_collections WHERE collection_id IN (" + placeholders + ") "
         + "GROUP BY uuid ORDER BY total DESC, player_name ASC LIMIT ?";

      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         int index = 1;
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
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT collection_id, tier FROM donut_collection_tier_claims WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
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
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT IGNORE INTO donut_collection_tier_claims (uuid, collection_id, tier, claimed_at, karma_awarded) "
            + "VALUES (?, ?, ?, ?, ?)"
         : "INSERT OR IGNORE INTO donut_collection_tier_claims (uuid, collection_id, tier, claimed_at, karma_awarded) "
            + "VALUES (?, ?, ?, ?, ?)";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, collectionId);
         statement.setInt(3, tier);
         statement.setLong(4, System.currentTimeMillis());
         statement.setLong(5, Math.max(0L, karmaAwarded));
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
}
