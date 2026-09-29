package gg.drak.opendonut.crossserver;

import skido.KKKoOoOoOK;
import skido.KKo0o0K;
import skido.Ko0o0o0K;
import skido.KoOKKoOoOK;
import skido.KoOo0KKoOK;
import skido.o0KoOo0o0K;
import skido.o0o0KoOoOK;
import skido.oOKoOoOK;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.SchemaMigrations;
import gg.drak.opendonut.database.SeasonConfig;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

/**
 * Cross-server inventory/stats sync override.
 *
 * <p>The upstream copy nested {@code deleteInventoryData()} (second pool checkout) inside an open
 * {@code SELECT} connection. With SQLite's single-connection pool that blocked until Hikari's
 * leak detector fired (~30s). This rewrite closes the load connection before any delete/apply work.
 */
public class CrossServerInventorySyncListener implements Listener {
   private static final long STALE_SNAPSHOT_MS = 300_000L;
   private static volatile CrossServerInventorySyncListener instance;

   private final DonutSMPCore plugin;
   private final boolean inventorySyncEnabled;
   private final boolean statsSyncEnabled;

   // No legacy org.mz.donutsmpcore.DonutSMPCore bridge overload here: shadowJar relocates
   // org.mz.donutsmpcore -> gg.drak.opendonut, which would collapse both constructors onto
   // one descriptor and produce a ClassFormatError ("duplicate method name <init>") at
   // classload. skido callsites are relocated identically, so they bind to this constructor.
   public CrossServerInventorySyncListener(DonutSMPCore plugin) {
      this.plugin = plugin;
      instance = this;
      this.inventorySyncEnabled = plugin.getConfig().getBoolean("cross-server.inventory-sync", false);
      this.statsSyncEnabled = plugin.getConfig().getBoolean("redis.enabled", false);

      if (inventorySyncEnabled) {
         createTable();
         plugin.getLogger().info("[CrossServer] Inventory sync enabled.");
      }
      if (statsSyncEnabled) {
         createStatsTable();
         plugin.getLogger().info("[CrossServer] Stats sync enabled (kills, deaths, playtime, mob kills).");
      }
   }

   /** Returns the live saver registered by OpenDonut, for integrations that need a read-only view. */
   public static CrossServerInventorySyncListener getInstance() {
      return instance;
   }

   /**
    * Reads a recent offline inventory snapshot without applying or deleting it.
    *
    * <p>The read uses OpenDonut's own async database executor and deliberately shares the same
    * stale-snapshot rule as join restoration. This is an integration API for stats exporters; it
    * does not change the normal one-time restore-on-join behavior.
    */
   public CompletableFuture<SavedInventory> getSavedInventory(UUID uuid) {
      CompletableFuture<SavedInventory> result = new CompletableFuture<>();
      if (!inventorySyncEnabled || uuid == null) {
         result.complete(null);
         return result;
      }

      try {
         oOKoOoOK.getInstance().runAsync(() -> {
            try {
               LoadedInventory loaded = loadInventoryRow(uuid.toString());
               if (loaded == null || System.currentTimeMillis() - loaded.savedAt > STALE_SNAPSHOT_MS) {
                  result.complete(null);
                  return;
               }
               result.complete(new SavedInventory(
                  deserializeItems(loaded.inventory),
                  deserializeItems(loaded.armor),
                  deserializeItems(loaded.offhand),
                  loaded.savedAt
               ));
            } catch (Exception exception) {
               result.completeExceptionally(exception);
            }
         });
      } catch (Exception exception) {
         result.completeExceptionally(exception);
      }
      return result;
   }

   private void createTable() {
      oOKoOoOK.getInstance().runAsync(() -> {
         String sql =
            "CREATE TABLE IF NOT EXISTS crossserver_inventory ("
               + "uuid VARCHAR(36) PRIMARY KEY,"
               + "inventory MEDIUMTEXT NOT NULL,"
               + "armor MEDIUMTEXT NOT NULL,"
               + "offhand MEDIUMTEXT,"
               + "xp_level INT NOT NULL DEFAULT 0,"
               + "xp_points FLOAT NOT NULL DEFAULT 0,"
               + "health DOUBLE NOT NULL DEFAULT 20,"
               + "food_level INT NOT NULL DEFAULT 20,"
               + "saturation FLOAT NOT NULL DEFAULT 5,"
               + "saved_at BIGINT NOT NULL"
               + ")";
         try (
            Connection connection = o0KoOo0o0K.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
         ) {
            statement.executeUpdate();
         } catch (SQLException exception) {
            plugin.getLogger().warning(
               "[CrossServer] Failed to create inventory sync table: " + exception.getMessage()
            );
         }
      });
   }

   private void createStatsTable() {
      oOKoOoOK.getInstance().runAsync(() -> {
         try {
            SchemaMigrations.ensureStatsSeasonSchema();
         } catch (Exception exception) {
            plugin.getLogger().warning(
               "[CrossServer] Failed to create stats sync table: " + exception.getMessage()
            );
         }
      });
   }

   @EventHandler(priority = EventPriority.LOW)
   public void onJoin(PlayerJoinEvent event) {
      Player player = event.getPlayer();

      try {
         KoOKKoOoOK.getInstance().loadPlayer(player.getUniqueId());
      } catch (Exception ignored) {
      }
      try {
         KKo0o0K.getInstance().loadPlayer(player);
      } catch (Exception ignored) {
      }
      try {
         KoOo0KKoOK.getInstance().loadPlayer(player);
      } catch (Exception ignored) {
      }

      oOKoOoOK.getInstance().runAsync(() -> {
         try {
            KKKoOoOoOK.getInstance().loadAllTeams();
         } catch (Exception ignored) {
         }
         try {
            o0o0KoOoOK.getInstance().refreshFromDatabase();
         } catch (Exception ignored) {
         }
         try {
            Ko0o0o0K.getInstance().reload();
         } catch (Exception ignored) {
         }
      });

      if (inventorySyncEnabled) {
         oOKoOoOK.getInstance().runAtEntityLater(player, () -> restoreInventory(player), 5L);
      }
      if (statsSyncEnabled) {
         oOKoOoOK.getInstance().runAtEntityLater(player, () -> loadAndApplyStats(player), 10L);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      Player player = event.getPlayer();

      if (statsSyncEnabled) {
         savePlayerStats(player);
      }
      if (!inventorySyncEnabled) {
         return;
      }

      String uuid = player.getUniqueId().toString();
      PlayerInventory inventory = player.getInventory();
      String contents = serializeItems(inventory.getContents());
      String armor = serializeItems(inventory.getArmorContents());
      String offhand = serializeItems(new ItemStack[]{inventory.getItemInOffHand()});
      int level = player.getLevel();
      float exp = player.getExp();
      double health = player.getHealth();
      int food = player.getFoodLevel();
      float saturation = player.getSaturation();

      oOKoOoOK.getInstance().runAsync(() -> saveInventory(
         uuid, contents, armor, offhand, level, exp, health, food, saturation
      ));
   }

   private void restoreInventory(Player player) {
      String uuid = player.getUniqueId().toString();
      oOKoOoOK.getInstance().runAsync(() -> {
         LoadedInventory loaded;
         try {
            loaded = loadInventoryRow(uuid);
         } catch (SQLException exception) {
            plugin.getLogger().warning(
               "[CrossServer] Failed to load inventory for " + uuid + ": " + exception.getMessage()
            );
            return;
         }

         if (loaded == null) {
            return;
         }

         if (System.currentTimeMillis() - loaded.savedAt > STALE_SNAPSHOT_MS) {
            deleteInventoryData(uuid);
            return;
         }

         ItemStack[] contents = deserializeItems(loaded.inventory);
         ItemStack[] armor = deserializeItems(loaded.armor);
         ItemStack[] offhand = deserializeItems(loaded.offhand);

         // Connection from the SELECT is already closed before delete / entity apply.
         oOKoOoOK.getInstance().runAtEntity(player, () -> applyInventory(
            player,
            contents,
            armor,
            offhand,
            loaded.xpLevel,
            loaded.xpPoints,
            loaded.health,
            loaded.foodLevel,
            loaded.saturation
         ));
         deleteInventoryData(uuid);
      });
   }

   private LoadedInventory loadInventoryRow(String uuid) throws SQLException {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT inventory, armor, offhand, xp_level, xp_points, health, food_level, saturation, saved_at "
               + "FROM crossserver_inventory WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid);
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
               return null;
            }
            return new LoadedInventory(
               result.getString("inventory"),
               result.getString("armor"),
               result.getString("offhand"),
               result.getInt("xp_level"),
               result.getFloat("xp_points"),
               result.getDouble("health"),
               result.getInt("food_level"),
               result.getFloat("saturation"),
               result.getLong("saved_at")
            );
         }
      }
   }

   private void deleteInventoryData(String uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "DELETE FROM crossserver_inventory WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid);
         statement.executeUpdate();
      } catch (SQLException exception) {
         plugin.getLogger().warning(
            "[CrossServer] Failed to delete inventory for " + uuid + ": " + exception.getMessage()
         );
      }
   }

   private void saveInventory(
      String uuid,
      String inventory,
      String armor,
      String offhand,
      int xpLevel,
      float xpPoints,
      double health,
      int foodLevel,
      float saturation
   ) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO crossserver_inventory (uuid, inventory, armor, offhand, xp_level, xp_points, "
            + "health, food_level, saturation, saved_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE inventory=VALUES(inventory), armor=VALUES(armor), "
            + "offhand=VALUES(offhand), xp_level=VALUES(xp_level), xp_points=VALUES(xp_points), "
            + "health=VALUES(health), food_level=VALUES(food_level), saturation=VALUES(saturation), "
            + "saved_at=VALUES(saved_at)"
         : "INSERT OR REPLACE INTO crossserver_inventory (uuid, inventory, armor, offhand, xp_level, "
            + "xp_points, health, food_level, saturation, saved_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid);
         statement.setString(2, inventory);
         statement.setString(3, armor);
         statement.setString(4, offhand);
         statement.setInt(5, xpLevel);
         statement.setFloat(6, xpPoints);
         statement.setDouble(7, health);
         statement.setInt(8, foodLevel);
         statement.setFloat(9, saturation);
         statement.setLong(10, System.currentTimeMillis());
         statement.executeUpdate();
      } catch (SQLException exception) {
         plugin.getLogger().warning(
            "[CrossServer] Failed to save inventory for " + uuid + ": " + exception.getMessage()
         );
      }
   }

   private static void applyInventory(
      Player player,
      ItemStack[] contents,
      ItemStack[] armor,
      ItemStack[] offhand,
      int xpLevel,
      float xpPoints,
      double health,
      int foodLevel,
      float saturation
   ) {
      if (!player.isOnline()) {
         return;
      }

      PlayerInventory inventory = player.getInventory();
      inventory.setContents(contents);
      inventory.setArmorContents(armor);
      if (offhand != null && offhand.length > 0 && offhand[0] != null) {
         inventory.setItemInOffHand(offhand[0]);
      }

      player.setLevel(xpLevel);
      player.setExp(xpPoints);
      player.setHealth(Math.min(health, player.getMaxHealth()));
      player.setFoodLevel(foodLevel);
      player.setSaturation(saturation);
   }

   private void loadAndApplyStats(Player player) {
      String uuid = player.getUniqueId().toString();
      oOKoOoOK.getInstance().runAsync(() -> {
         int kills;
         int deaths;
         int mobKills;
         long playtime;
         String gamemode;
         int seasonId = SeasonConfig.current();
         try (
            Connection connection = o0KoOo0o0K.getConnection();
            PreparedStatement statement = connection.prepareStatement(
               "SELECT player_kills, deaths, mob_kills, playtime_ticks, gamemode "
                  + "FROM player_stats WHERE season_id = ? AND uuid = ?"
            )
         ) {
            statement.setInt(1, seasonId);
            statement.setString(2, uuid);
            try (ResultSet result = statement.executeQuery()) {
               if (!result.next()) {
                  return;
               }
               kills = result.getInt("player_kills");
               deaths = result.getInt("deaths");
               mobKills = result.getInt("mob_kills");
               playtime = result.getLong("playtime_ticks");
               gamemode = result.getString("gamemode");
            }
         } catch (SQLException exception) {
            plugin.getLogger().warning(
               "[CrossServer] Failed to read stats for " + uuid + ": " + exception.getMessage()
            );
            return;
         }

         final int killsF = kills;
         final int deathsF = deaths;
         final int mobKillsF = mobKills;
         final long playtimeF = playtime;
         final String gamemodeF = gamemode;
         oOKoOoOK.getInstance().runAtEntity(player, () -> applyStats(
            player, killsF, deathsF, mobKillsF, playtimeF, gamemodeF
         ));
      });
   }

   private static void applyStats(
      Player player,
      int kills,
      int deaths,
      int mobKills,
      long playtime,
      String gamemodeName
   ) {
      if (!player.isOnline()) {
         return;
      }
      try {
         player.setStatistic(Statistic.PLAYER_KILLS, kills);
         player.setStatistic(Statistic.DEATHS, deaths);
         player.setStatistic(Statistic.MOB_KILLS, mobKills);
         player.setStatistic(Statistic.PLAY_ONE_MINUTE, (int) Math.min(playtime, Integer.MAX_VALUE));
         if (gamemodeName != null && !gamemodeName.isEmpty()) {
            player.setGameMode(GameMode.valueOf(gamemodeName));
         }
      } catch (Exception exception) {
         Bukkit.getLogger().warning(
            "[CrossServer] Failed to apply stats for " + player.getName() + ": " + exception.getMessage()
         );
      }
   }

   private void savePlayerStats(Player player) {
      String uuid = player.getUniqueId().toString();
      int kills = player.getStatistic(Statistic.PLAYER_KILLS);
      int deaths = player.getStatistic(Statistic.DEATHS);
      int mobKills = player.getStatistic(Statistic.MOB_KILLS);
      long playtime = player.getStatistic(Statistic.PLAY_ONE_MINUTE);
      String gamemode = player.getGameMode().name();

      oOKoOoOK.getInstance().runAsync(() -> {
         int seasonId = SeasonConfig.current();
         String sql = o0KoOo0o0K.isMySql()
            ? "INSERT INTO player_stats (season_id, uuid, player_kills, deaths, mob_kills, playtime_ticks, gamemode, updated_at) "
               + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE "
               + "player_kills=VALUES(player_kills), deaths=VALUES(deaths), mob_kills=VALUES(mob_kills), "
               + "playtime_ticks=VALUES(playtime_ticks), gamemode=VALUES(gamemode), updated_at=VALUES(updated_at)"
            : "INSERT INTO player_stats (season_id, uuid, player_kills, deaths, mob_kills, playtime_ticks, "
               + "gamemode, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
               + "ON CONFLICT(season_id, uuid) DO UPDATE SET "
               + "player_kills=excluded.player_kills, deaths=excluded.deaths, mob_kills=excluded.mob_kills, "
               + "playtime_ticks=excluded.playtime_ticks, gamemode=excluded.gamemode, updated_at=excluded.updated_at";

         try (
            Connection connection = o0KoOo0o0K.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
         ) {
            statement.setInt(1, seasonId);
            statement.setString(2, uuid);
            statement.setInt(3, kills);
            statement.setInt(4, deaths);
            statement.setInt(5, mobKills);
            statement.setLong(6, playtime);
            statement.setString(7, gamemode);
            statement.setLong(8, System.currentTimeMillis());
            statement.executeUpdate();
         } catch (SQLException exception) {
            plugin.getLogger().warning(
               "[CrossServer] Failed to save stats for " + uuid + ": " + exception.getMessage()
            );
         }
      });
   }

   private static String serializeItems(ItemStack[] items) {
      if (items == null) {
         return "";
      }
      try {
         ByteArrayOutputStream bytes = new ByteArrayOutputStream();
         BukkitObjectOutputStream output = new BukkitObjectOutputStream(bytes);
         output.writeInt(items.length);
         for (ItemStack item : items) {
            output.writeObject(item);
         }
         output.close();
         return Base64.getEncoder().encodeToString(bytes.toByteArray());
      } catch (Exception exception) {
         Logger logger = Bukkit.getLogger();
         logger.warning("[CrossServer] Failed to serialize items: " + exception.getMessage());
         return "";
      }
   }

   private static ItemStack[] deserializeItems(String encoded) {
      if (encoded == null || encoded.isEmpty()) {
         return new ItemStack[0];
      }
      try {
         byte[] raw = Base64.getDecoder().decode(encoded);
         BukkitObjectInputStream input = new BukkitObjectInputStream(new ByteArrayInputStream(raw));
         int size = input.readInt();
         ItemStack[] items = new ItemStack[size];
         for (int i = 0; i < size; i++) {
            items[i] = (ItemStack) input.readObject();
         }
         input.close();
         return items;
      } catch (Exception exception) {
         Bukkit.getLogger().warning(
            "[CrossServer] Failed to deserialize items: " + exception.getMessage()
         );
         return new ItemStack[0];
      }
   }

   private record LoadedInventory(
      String inventory,
      String armor,
      String offhand,
      int xpLevel,
      float xpPoints,
      double health,
      int foodLevel,
      float saturation,
      long savedAt
   ) {
   }

   /** Immutable, deserialized view of an inventory saved by OpenDonut's cross-server saver. */
   public record SavedInventory(
      ItemStack[] contents,
      ItemStack[] armor,
      ItemStack[] offhand,
      long savedAt
   ) {
   }
}
