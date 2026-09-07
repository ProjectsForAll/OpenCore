package gg.drak.opendonut.database;

/**
 * DDL and column metadata for season-scoped stats tables.
 */
public final class StatsSeasonTables {
   public static final SeasonTable PROGRESSION_PLAYERS = new SeasonTable(
      "donut_progression_players",
      "season_id INT NOT NULL,"
         + "uuid VARCHAR(36) NOT NULL,"
         + "name VARCHAR(16) NOT NULL,"
         + "stars BIGINT NOT NULL DEFAULT 0,"
         + "counted_exp DOUBLE NOT NULL DEFAULT 0,"
         + "last_star_level BIGINT NOT NULL DEFAULT 0,"
         + "PRIMARY KEY (season_id, uuid)",
      new String[] {"uuid", "name", "stars", "counted_exp"}
   );

   public static final SeasonTable PROGRESSION_STATS = new SeasonTable(
      "donut_progression_stats",
      "season_id INT NOT NULL,"
         + "uuid VARCHAR(36) NOT NULL,"
         + "type VARCHAR(64) NOT NULL,"
         + "value DOUBLE NOT NULL DEFAULT 0,"
         + "PRIMARY KEY (season_id, uuid, type)",
      new String[] {"uuid", "type", "value"}
   );

   public static final SeasonTable PROGRESSION_SKILLS = new SeasonTable(
      "donut_progression_skills",
      "season_id INT NOT NULL,"
         + "uuid VARCHAR(36) NOT NULL,"
         + "skill VARCHAR(64) NOT NULL,"
         + "xp DOUBLE NOT NULL DEFAULT 0,"
         + "PRIMARY KEY (season_id, uuid, skill)",
      new String[] {"uuid", "skill", "xp"}
   );

   public static final SeasonTable COLLECTIONS = new SeasonTable(
      "donut_collections",
      "season_id INT NOT NULL,"
         + "uuid VARCHAR(36) NOT NULL,"
         + "collection_id VARCHAR(64) NOT NULL,"
         + "amount BIGINT NOT NULL DEFAULT 0,"
         + "player_name VARCHAR(16),"
         + "PRIMARY KEY (season_id, uuid, collection_id)",
      new String[] {"uuid", "collection_id", "amount", "player_name"}
   );

   public static final SeasonTable COLLECTION_TIER_CLAIMS = new SeasonTable(
      "donut_collection_tier_claims",
      "season_id INT NOT NULL,"
         + "uuid VARCHAR(36) NOT NULL,"
         + "collection_id VARCHAR(64) NOT NULL,"
         + "tier INT NOT NULL,"
         + "claimed_at BIGINT NOT NULL,"
         + "karma_awarded BIGINT NOT NULL DEFAULT 0,"
         + "PRIMARY KEY (season_id, uuid, collection_id, tier)",
      new String[] {"uuid", "collection_id", "tier", "claimed_at", "karma_awarded"}
   );

   public static final SeasonTable LEADERBOARD_STATS = new SeasonTable(
      "donut_leaderboard_stats",
      "season_id INT NOT NULL,"
         + "leaderboard_id VARCHAR(64) NOT NULL,"
         + "uuid VARCHAR(36) NOT NULL,"
         + "player_name VARCHAR(16),"
         + "value DOUBLE NOT NULL DEFAULT 0,"
         + "updated_at BIGINT NOT NULL DEFAULT 0,"
         + "PRIMARY KEY (season_id, leaderboard_id, uuid)",
      new String[] {"leaderboard_id", "uuid", "player_name", "value", "updated_at"}
   );

   public static final SeasonTable PLAYER_STATS = new SeasonTable(
      "player_stats",
      "season_id INT NOT NULL,"
         + "uuid VARCHAR(36) NOT NULL,"
         + "player_kills INT NOT NULL DEFAULT 0,"
         + "deaths INT NOT NULL DEFAULT 0,"
         + "mob_kills INT NOT NULL DEFAULT 0,"
         + "playtime_ticks BIGINT NOT NULL DEFAULT 0,"
         + "blocks_broken BIGINT NOT NULL DEFAULT 0,"
         + "blocks_placed BIGINT NOT NULL DEFAULT 0,"
         + "gamemode VARCHAR(20) NOT NULL DEFAULT 'SURVIVAL',"
         + "updated_at BIGINT NOT NULL DEFAULT 0,"
         + "PRIMARY KEY (season_id, uuid)",
      new String[] {
         "uuid",
         "player_kills",
         "deaths",
         "mob_kills",
         "playtime_ticks",
         "blocks_broken",
         "blocks_placed",
         "gamemode",
         "updated_at"
      }
   );

   public static final SeasonTable[] ALL = {
      PROGRESSION_PLAYERS,
      PROGRESSION_STATS,
      PROGRESSION_SKILLS,
      COLLECTIONS,
      COLLECTION_TIER_CLAIMS,
      LEADERBOARD_STATS,
      PLAYER_STATS
   };

   private StatsSeasonTables() {
   }

   public record SeasonTable(String tableName, String columnDdl, String[] dataColumns) {
      public String createTableSql() {
         return "CREATE TABLE IF NOT EXISTS " + tableName + " (" + columnDdl + ")";
      }

      public String createTempTableSql(String tempName) {
         return "CREATE TABLE " + tempName + " (" + columnDdl + ")";
      }

      /** Columns including season_id first, then {@link #dataColumns}. */
      public String allColumnsCsv() {
         StringBuilder builder = new StringBuilder("season_id");
         for (String column : dataColumns) {
            builder.append(',').append(column);
         }
         return builder.toString();
      }

      public String dataColumnsCsv() {
         return String.join(",", dataColumns);
      }
   }
}
