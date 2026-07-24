package gg.drak.opendonut.afk;

import gg.drak.opendonut.DonutSMPCore;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

public final class AfkService {
   private static AfkService instance;

   private final DonutSMPCore plugin;
   private final AfkRepository repository;
   private final ConcurrentHashMap<UUID, Session> sessions = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<UUID, Long> afkTimeCache = new ConcurrentHashMap<>();

   private long timeToAfkMs = 300_000L;
   private BukkitTask tickTask;
   private int tickCounter;

   public AfkService(DonutSMPCore plugin, AfkRepository repository) {
      this.plugin = plugin;
      this.repository = repository;
      this.reloadConfig();
      this.startTicker();
      instance = this;
   }

   public static AfkService getInstance() {
      return instance;
   }

   public void reloadConfig() {
      FileConfiguration config = this.plugin.getConfig();
      this.timeToAfkMs = Math.max(1000L, config.getLong("afk-status.time-to-afk-ms", 300_000L));
   }

   public long getTimeToAfkMs() {
      return this.timeToAfkMs;
   }

   public boolean isFeatureEnabled() {
      return this.plugin.isFeatureEnabled("features.afk-enabled");
   }

   public void loadPlayer(Player player) {
      UUID uuid = player.getUniqueId();
      long stored = this.repository.loadAfkTimeMs(uuid);
      this.afkTimeCache.put(uuid, stored);
      this.sessions.putIfAbsent(uuid, new Session(System.currentTimeMillis()));
   }

   public void unloadPlayer(Player player) {
      UUID uuid = player.getUniqueId();
      Session session = this.sessions.remove(uuid);
      if (session != null && session.afk) {
         this.flushAfkSession(uuid, player.getName(), session, System.currentTimeMillis());
      } else {
         Long cached = this.afkTimeCache.get(uuid);
         if (cached != null) {
            this.repository.saveAfkTimeMs(uuid, player.getName(), cached);
         }
      }
      this.afkTimeCache.remove(uuid);
   }

   public boolean isAfk(UUID uuid) {
      Session session = this.sessions.get(uuid);
      return session != null && session.afk;
   }

   public boolean toggle(Player player) {
      if (!this.isFeatureEnabled()) {
         player.sendMessage(AfkMessages.get("disabled-feature", "#FF5555AFK is currently disabled."));
         return false;
      }
      Session session = this.sessions.computeIfAbsent(player.getUniqueId(), id -> new Session(System.currentTimeMillis()));
      if (session.afk) {
         this.setAfk(player, false, false);
      } else {
         this.setAfk(player, true, false);
      }
      return true;
   }

   public void setAfk(Player player, boolean afk, boolean automatic) {
      UUID uuid = player.getUniqueId();
      Session session = this.sessions.computeIfAbsent(uuid, id -> new Session(System.currentTimeMillis()));
      long now = System.currentTimeMillis();

      if (session.afk == afk) {
         if (!afk) {
            session.lastActivityMs = now;
         }
         return;
      }

      if (afk) {
         session.afk = true;
         session.afkSinceMs = now;
         session.lastActivityMs = now;
         player.sendMessage(
            automatic
               ? AfkMessages.get("auto-enabled", "#AAAAAAYou are now #FFE600AFK #AAAAAA(idle).")
               : AfkMessages.get("enabled", "#AAAAAAYou are now #FFE600AFK#AAAAAA.")
         );
         return;
      }

      this.flushAfkSession(uuid, player.getName(), session, now);
      session.afk = false;
      session.afkSinceMs = 0L;
      session.lastActivityMs = now;
      player.sendMessage(AfkMessages.get("disabled", "#AAAAAAYou are no longer #00FC88AFK#AAAAAA."));
   }

   /**
    * Genuine activity that clears AFK / resets the idle timer.
    * Auto-fishing and auto-clicking must NOT call this.
    */
   public void recordActivity(Player player) {
      if (!this.isFeatureEnabled()) {
         return;
      }
      UUID uuid = player.getUniqueId();
      Session session = this.sessions.computeIfAbsent(uuid, id -> new Session(System.currentTimeMillis()));
      long now = System.currentTimeMillis();
      if (session.afk) {
         this.setAfk(player, false, false);
         return;
      }
      session.lastActivityMs = now;
   }

   public long getAfkTimeMs(UUID uuid) {
      long stored = this.afkTimeCache.computeIfAbsent(uuid, this.repository::loadAfkTimeMs);
      Session session = this.sessions.get(uuid);
      if (session != null && session.afk && session.afkSinceMs > 0L) {
         return stored + Math.max(0L, System.currentTimeMillis() - session.afkSinceMs);
      }
      return stored;
   }

   public long getAfkTimeMs(OfflinePlayer player) {
      return this.getAfkTimeMs(player.getUniqueId());
   }

   public long getRealPlaytimeMs(OfflinePlayer player) {
      long totalMs = this.getTotalPlaytimeMs(player);
      long afkMs = this.getAfkTimeMs(player.getUniqueId());
      return Math.max(0L, totalMs - afkMs);
   }

   public long getTotalPlaytimeMs(OfflinePlayer player) {
      Player online = player.getPlayer();
      if (online != null) {
         return AfkFormat.ticksToMillis(online.getStatistic(Statistic.PLAY_ONE_MINUTE));
      }
      if (player.hasPlayedBefore() || player.isOnline()) {
         try {
            return AfkFormat.ticksToMillis(player.getStatistic(Statistic.PLAY_ONE_MINUTE));
         } catch (IllegalArgumentException ignored) {
            return 0L;
         }
      }
      return 0L;
   }

   private void flushAfkSession(UUID uuid, String playerName, Session session, long now) {
      if (!session.afk || session.afkSinceMs <= 0L) {
         return;
      }
      long gained = Math.max(0L, now - session.afkSinceMs);
      long updated = this.afkTimeCache.compute(uuid, (key, current) -> {
         long base = current == null ? this.repository.loadAfkTimeMs(uuid) : current;
         return base + gained;
      });
      session.afkSinceMs = now;
      this.repository.saveAfkTimeMs(uuid, playerName, updated);
   }

   private void startTicker() {
      if (this.tickTask != null) {
         this.tickTask.cancel();
      }
      this.tickTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 20L);
   }

   private void tick() {
      if (!this.isFeatureEnabled()) {
         return;
      }
      long now = System.currentTimeMillis();
      for (Player player : Bukkit.getOnlinePlayers()) {
         Session session = this.sessions.computeIfAbsent(player.getUniqueId(), id -> new Session(now));
         if (session.afk) {
            continue;
         }
         if (now - session.lastActivityMs >= this.timeToAfkMs) {
            this.setAfk(player, true, true);
         }
      }

      // Persist AFK accrual periodically for long sessions (~every 60s).
      this.tickCounter++;
      if (this.tickCounter >= 60) {
         this.tickCounter = 0;
         for (Map.Entry<UUID, Session> entry : this.sessions.entrySet()) {
            Session session = entry.getValue();
            if (!session.afk) {
               continue;
            }
            Player online = Bukkit.getPlayer(entry.getKey());
            if (online != null) {
               this.flushAfkSession(entry.getKey(), online.getName(), session, now);
            }
         }
      }
   }

   private static final class Session {
      private boolean afk;
      private long afkSinceMs;
      private long lastActivityMs;

      private Session(long now) {
         this.afk = false;
         this.afkSinceMs = 0L;
         this.lastActivityMs = now;
      }
   }
}
