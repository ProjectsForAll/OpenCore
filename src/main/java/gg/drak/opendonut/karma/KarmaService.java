package gg.drak.opendonut.karma;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.karma.KarmaRepository.KarmaRow;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class KarmaService {
   private static KarmaService instance;

   private final DonutSMPCore plugin;
   private final KarmaRepository repository;
   private final NumberFormat formatter = NumberFormat.getIntegerInstance(Locale.US);

   private final ConcurrentHashMap<UUID, KarmaRow> cache = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<UUID, Long> welcomeBackCooldownUntil = new ConcurrentHashMap<>();
   private final List<PendingJoin> pendingJoins = new ArrayList<>();
   private final List<PendingDeath> pendingDeaths = new ArrayList<>();

   private Pattern welcomeBackPattern;
   private Pattern welcomePattern;
   private Pattern ggPattern;
   private long welcomeBackAmount;
   private long welcomeAmount;
   private long ggAmount;
   private long joinWindowMs;
   private long deathWindowMs;
   private long welcomeBackCooldownMs;

   public KarmaService(DonutSMPCore plugin, KarmaRepository repository) {
      this.plugin = plugin;
      this.repository = repository;
      this.reloadConfig();
      instance = this;
   }

   public static KarmaService getInstance() {
      return instance;
   }

   public void reloadConfig() {
      FileConfiguration config = this.plugin.getConfig();
      this.welcomeBackAmount = config.getLong("karma.welcome-back-amount", 5L);
      this.welcomeAmount = config.getLong("karma.welcome-amount", 100L);
      this.ggAmount = config.getLong("karma.gg-amount", 1L);
      this.joinWindowMs = config.getLong("karma.join-window-seconds", 60L) * 1000L;
      this.deathWindowMs = config.getLong("karma.death-window-seconds", 60L) * 1000L;
      this.welcomeBackCooldownMs = config.getLong("karma.welcome-back-cooldown-seconds", 600L) * 1000L;

      this.welcomeBackPattern = compile(
         config.getString(
            "karma.patterns.welcome-back",
            "(?i)^\\s*(w+e*l*c*o*m*e*\\s*b+a+c+k+|wb|weba|w\\.?b\\.?)[!?.]*\\s*$"
         )
      );
      this.welcomePattern = compile(
         config.getString(
            "karma.patterns.welcome",
            "(?i)^\\s*(welcome|welc|welome|welcom)[!?.]*\\s*$"
         )
      );
      this.ggPattern = compile(
         config.getString(
            "karma.patterns.gg",
            "(?i)^\\s*g+\\s*g+[!?.]*\\s*$"
         )
      );
   }

   private static Pattern compile(String regex) {
      try {
         return Pattern.compile(regex);
      } catch (Exception exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Karma] Invalid regex, using fallback: " + exception.getMessage());
         return Pattern.compile("(?!)");
      }
   }

   public void loadPlayer(UUID uuid) {
      // Never block the server thread waiting on Hikari/SQLite.
      this.runDb(() -> {
         KarmaRow loaded = this.repository.load(uuid);
         if (Bukkit.getPlayer(uuid) == null && !this.cache.containsKey(uuid)) {
            return;
         }
         this.cache.compute(uuid, (key, existing) -> {
            if (existing == null) {
               return loaded;
            }
            // Keep in-memory toggles/awards that won the race against this load.
            return new KarmaRow(
               Math.max(existing.karma(), loaded.karma()),
               existing.autoWb(),
               existing.autoGg()
            );
         });
      });
   }

   public void unloadPlayer(UUID uuid) {
      this.cache.remove(uuid);
   }

   public long getKarma(UUID uuid) {
      KarmaRow row = this.cache.get(uuid);
      return row == null ? 0L : row.karma();
   }

   public long getKarma(OfflinePlayer player) {
      return this.getKarma(player.getUniqueId());
   }

   public String format(long amount) {
      return this.formatter.format(amount);
   }

   public boolean isAutoWb(UUID uuid) {
      KarmaRow row = this.cache.get(uuid);
      return row == null || row.autoWb();
   }

   public boolean isAutoGg(UUID uuid) {
      KarmaRow row = this.cache.get(uuid);
      return row == null || row.autoGg();
   }

   public boolean setAutoWb(UUID uuid, String playerName, boolean enabled) {
      KarmaRow current = this.cache.getOrDefault(uuid, new KarmaRow(0L, true, true));
      this.cache.put(uuid, new KarmaRow(current.karma(), enabled, current.autoGg()));
      this.runDb(() -> {
         if (!this.repository.setAutoWb(uuid, playerName, enabled)) {
            this.plugin.getLogger().warning("[Karma] Failed to persist auto WB for " + playerName);
         }
      });
      return true;
   }

   public boolean setAutoGg(UUID uuid, String playerName, boolean enabled) {
      KarmaRow current = this.cache.getOrDefault(uuid, new KarmaRow(0L, true, true));
      this.cache.put(uuid, new KarmaRow(current.karma(), current.autoWb(), enabled));
      this.runDb(() -> {
         if (!this.repository.setAutoGg(uuid, playerName, enabled)) {
            this.plugin.getLogger().warning("[Karma] Failed to persist auto GG for " + playerName);
         }
      });
      return true;
   }

   public boolean addKarma(UUID uuid, String playerName, long amount) {
      if (amount == 0L) {
         return true;
      }
      // Optimistic cache update; repository upsert creates the row if needed.
      this.cache.compute(uuid, (key, current) -> {
         KarmaRow row = current == null ? new KarmaRow(0L, true, true) : current;
         return new KarmaRow(Math.max(0L, row.karma() + amount), row.autoWb(), row.autoGg());
      });
      this.runDb(() -> {
         if (!this.repository.addKarma(uuid, playerName, amount)) {
            this.plugin.getLogger().warning("[Karma] Failed to persist +" + amount + " karma for " + playerName);
         }
      });
      return true;
   }

   private void runDb(Runnable task) {
      if (Bukkit.isPrimaryThread()) {
         Bukkit.getScheduler().runTaskAsynchronously(this.plugin, task);
      } else {
         task.run();
      }
   }

   public void handleJoin(Player joiner, boolean firstJoin) {
      long now = System.currentTimeMillis();
      this.purgeExpired(now);

      if (!firstJoin && this.isWelcomeBackOnCooldown(joiner.getUniqueId(), now)) {
         return;
      }

      PendingJoin pending = new PendingJoin(joiner.getUniqueId(), firstJoin, now + this.joinWindowMs);
      synchronized (this.pendingJoins) {
         this.pendingJoins.add(pending);
      }

      this.scheduleAutoWelcome(joiner, firstJoin, pending);
   }

   public void handleDeath(Player victim) {
      long now = System.currentTimeMillis();
      this.purgeExpired(now);
      PendingDeath pending = new PendingDeath(victim.getUniqueId(), now + this.deathWindowMs);
      synchronized (this.pendingDeaths) {
         this.pendingDeaths.add(pending);
      }
      this.scheduleAutoGg(victim, pending);
   }

   public AwardResult tryAwardFromChat(Player speaker, String message) {
      if (message == null || message.isBlank()) {
         return AwardResult.none();
      }

      String trimmed = message.trim();
      long now = System.currentTimeMillis();
      this.purgeExpired(now);

      if (this.welcomeBackPattern.matcher(trimmed).matches()) {
         return this.claimWelcomeBack(speaker, now);
      }
      if (this.welcomePattern.matcher(trimmed).matches()) {
         return this.claimWelcome(speaker, now);
      }
      if (this.ggPattern.matcher(trimmed).matches()) {
         return this.claimGg(speaker, now);
      }
      return AwardResult.none();
   }

   private AwardResult claimWelcomeBack(Player speaker, long now) {
      PendingJoin claimed;
      synchronized (this.pendingJoins) {
         claimed = this.claimJoin(speaker.getUniqueId(), false, now);
      }
      if (claimed == null) {
         return AwardResult.none();
      }
      if (!this.addKarma(speaker.getUniqueId(), speaker.getName(), this.welcomeBackAmount)) {
         return AwardResult.none();
      }
      this.welcomeBackCooldownUntil.put(claimed.joinerId(), now + this.welcomeBackCooldownMs);
      return new AwardResult(AwardType.WELCOME_BACK, this.welcomeBackAmount, claimed.joinerId());
   }

   private AwardResult claimWelcome(Player speaker, long now) {
      PendingJoin claimed;
      synchronized (this.pendingJoins) {
         claimed = this.claimJoin(speaker.getUniqueId(), true, now);
      }
      if (claimed == null) {
         return AwardResult.none();
      }
      if (!this.addKarma(speaker.getUniqueId(), speaker.getName(), this.welcomeAmount)) {
         return AwardResult.none();
      }
      return new AwardResult(AwardType.WELCOME, this.welcomeAmount, claimed.joinerId());
   }

   private AwardResult claimGg(Player speaker, long now) {
      PendingDeath claimed;
      synchronized (this.pendingDeaths) {
         claimed = this.claimDeath(speaker.getUniqueId(), now);
      }
      if (claimed == null) {
         return AwardResult.none();
      }
      if (!this.addKarma(speaker.getUniqueId(), speaker.getName(), this.ggAmount)) {
         return AwardResult.none();
      }
      return new AwardResult(AwardType.GG, this.ggAmount, claimed.victimId());
   }

   private PendingJoin claimJoin(UUID speakerId, boolean firstJoinOnly, long now) {
      for (PendingJoin pending : this.pendingJoins) {
         if (pending.claimed || pending.expiresAtMs < now) {
            continue;
         }
         if (pending.joinerId.equals(speakerId)) {
            continue;
         }
         if (pending.firstJoin != firstJoinOnly) {
            continue;
         }
         if (!firstJoinOnly && this.isWelcomeBackOnCooldown(pending.joinerId, now)) {
            continue;
         }
         pending.claimed = true;
         return pending;
      }
      return null;
   }

   private PendingDeath claimDeath(UUID speakerId, long now) {
      for (PendingDeath pending : this.pendingDeaths) {
         if (pending.claimed || pending.expiresAtMs < now) {
            continue;
         }
         if (pending.victimId.equals(speakerId)) {
            continue;
         }
         pending.claimed = true;
         return pending;
      }
      return null;
   }

   private void scheduleAutoWelcome(Player joiner, boolean firstJoin, PendingJoin pending) {
      long delayTicks = 10L + ThreadLocalRandom.current().nextLong(0L, 30L);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (pending.claimed || pending.expiresAtMs < System.currentTimeMillis()) {
            return;
         }
         Player pick = this.pickAutoPlayer(joiner.getUniqueId(), true);
         if (pick == null) {
            return;
         }
         String message = firstJoin ? "welcome!" : "wb";
         AwardResult result = firstJoin
            ? this.claimWelcome(pick, System.currentTimeMillis())
            : this.claimWelcomeBack(pick, System.currentTimeMillis());
         if (!result.awarded()) {
            return;
         }
         KarmaChatDisplay.broadcastFakeChat(pick, message);
      }, delayTicks);
   }

   private void scheduleAutoGg(Player victim, PendingDeath pending) {
      long delayTicks = 5L + ThreadLocalRandom.current().nextLong(0L, 20L);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (pending.claimed || pending.expiresAtMs < System.currentTimeMillis()) {
            return;
         }
         Player pick = this.pickAutoPlayer(victim.getUniqueId(), false);
         if (pick == null) {
            return;
         }
         AwardResult result = this.claimGg(pick, System.currentTimeMillis());
         if (!result.awarded()) {
            return;
         }
         KarmaChatDisplay.broadcastFakeChat(pick, "gg");
      }, delayTicks);
   }

   private Player pickAutoPlayer(UUID exclude, boolean welcomeBackToggle) {
      List<Player> candidates = new ArrayList<>();
      for (Player online : Bukkit.getOnlinePlayers()) {
         if (online.getUniqueId().equals(exclude)) {
            continue;
         }
         // Only pick players already loaded into cache — never hit the DB on the server thread.
         KarmaRow row = this.cache.get(online.getUniqueId());
         if (row == null) {
            continue;
         }
         if (welcomeBackToggle ? row.autoWb() : row.autoGg()) {
            candidates.add(online);
         }
      }
      if (candidates.isEmpty()) {
         return null;
      }
      return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
   }

   private boolean isWelcomeBackOnCooldown(UUID joinerId, long now) {
      Long until = this.welcomeBackCooldownUntil.get(joinerId);
      return until != null && until > now;
   }

   private void purgeExpired(long now) {
      synchronized (this.pendingJoins) {
         this.pendingJoins.removeIf(pending -> pending.claimed || pending.expiresAtMs < now);
      }
      synchronized (this.pendingDeaths) {
         this.pendingDeaths.removeIf(pending -> pending.claimed || pending.expiresAtMs < now);
      }
      Iterator<Map.Entry<UUID, Long>> iterator = this.welcomeBackCooldownUntil.entrySet().iterator();
      while (iterator.hasNext()) {
         if (iterator.next().getValue() <= now) {
            iterator.remove();
         }
      }
   }

   public enum AwardType {
      WELCOME_BACK,
      WELCOME,
      GG
   }

   public record AwardResult(AwardType type, long amount, UUID relatedPlayer) {
      public static AwardResult none() {
         return new AwardResult(null, 0L, null);
      }

      public boolean awarded() {
         return this.type != null && this.amount > 0L;
      }
   }

   private static final class PendingJoin {
      private final UUID joinerId;
      private final boolean firstJoin;
      private final long expiresAtMs;
      private boolean claimed;

      private PendingJoin(UUID joinerId, boolean firstJoin, long expiresAtMs) {
         this.joinerId = joinerId;
         this.firstJoin = firstJoin;
         this.expiresAtMs = expiresAtMs;
      }

      private UUID joinerId() {
         return this.joinerId;
      }
   }

   private static final class PendingDeath {
      private final UUID victimId;
      private final long expiresAtMs;
      private boolean claimed;

      private PendingDeath(UUID victimId, long expiresAtMs) {
         this.victimId = victimId;
         this.expiresAtMs = expiresAtMs;
      }

      private UUID victimId() {
         return this.victimId;
      }
   }
}
