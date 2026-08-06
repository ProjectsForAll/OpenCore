package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import gg.drak.opendonut.stats.PlayerStatsMiddleware;
import gg.drak.opendonut.stats.StarsFormula;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ProgressionService {
   private static ProgressionService instance;

   private final ProgressionRepository repository;
   private final ConcurrentHashMap<UUID, ProgressionPlayerData> cache = new ConcurrentHashMap<>();

   public ProgressionService(JavaPlugin plugin, ProgressionRepository repository) {
      this.repository = repository;
      instance = this;

      Bukkit.getScheduler().runTaskTimer(plugin, this::tickOnlinePlayers, 20L, 20L);
   }

   public static ProgressionService getInstance() {
      return instance;
   }

   public Map<UUID, String> listAllPlayers() {
      return this.repository.listAllPlayers();
   }

   public ProgressionPlayerData get(UUID uuid) {
      return this.cache.get(uuid);
   }

   public ProgressionPlayerData load(UUID uuid, String name) {
      ProgressionPlayerData cached = this.cache.get(uuid);
      if (cached != null) {
         if (name != null && !name.isBlank()) {
            cached.setName(name);
         }
         return cached;
      }

      ProgressionPlayerData loaded = this.repository.load(uuid);
      if (loaded == null) {
         loaded = new ProgressionPlayerData(uuid, name == null ? "" : name);
         loaded.markDirty();
      } else if (name != null && !name.isBlank()) {
         loaded.setName(name);
      }

      this.cache.put(uuid, loaded);
      return loaded;
   }

   public void unload(UUID uuid) {
      ProgressionPlayerData data = this.cache.remove(uuid);
      if (data != null && data.isDirty() && !PlayerStatsMiddleware.get().useVanillaProgression()) {
         this.repository.save(data);
      } else if (data != null && data.isDirty()) {
         // Vanilla mode: persist skills/name only, never progression counters.
         this.repository.saveSkillsAndName(data);
      }
   }

   public void saveDirtyPlayers() {
      boolean vanilla = PlayerStatsMiddleware.get().useVanillaProgression();
      for (ProgressionPlayerData data : this.cache.values()) {
         if (!data.isDirty()) {
            continue;
         }
         if (vanilla) {
            this.repository.saveSkillsAndName(data);
         } else {
            this.repository.save(data);
         }
      }
   }

   // ── Public API (routes counters/stars through middleware) ─────────────────

   public void addStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      PlayerStatsMiddleware.get().addProgressionStat(uuid, name, type, amount);
      PlayerStatsMiddleware.get().notifyStarUpsIfNeeded(uuid);
   }

   public void setStat(UUID uuid, String name, ProgressionStatType type, double value) {
      PlayerStatsMiddleware.get().setProgressionStat(uuid, name, type, value);
      PlayerStatsMiddleware.get().notifyStarUpsIfNeeded(uuid);
   }

   public void removeStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      PlayerStatsMiddleware.get().removeProgressionStat(uuid, name, type, amount);
      PlayerStatsMiddleware.get().notifyStarUpsIfNeeded(uuid);
   }

   public double getStat(UUID uuid, ProgressionStatType type) {
      return PlayerStatsMiddleware.get().getProgressionStat(uuid, type);
   }

   public int getStars(UUID uuid) {
      return (int) Math.min(Integer.MAX_VALUE, PlayerStatsMiddleware.get().getStars(uuid));
   }

   public double getTotalExperience(UUID uuid) {
      return PlayerStatsMiddleware.get().getTotalWeightedXp(uuid);
   }

   public double getTotalExperience(ProgressionPlayerData data) {
      if (data == null) {
         return 0.0D;
      }
      return this.getTotalExperience(data.getUuid());
   }

   public double getCurrentLevelExperience(UUID uuid) {
      return PlayerStatsMiddleware.get().getXpIntoCurrentStar(uuid);
   }

   public double getCurrentLevelExperience(ProgressionPlayerData data) {
      return data == null ? 0.0D : this.getCurrentLevelExperience(data.getUuid());
   }

   public double getNeededExperience(long stars) {
      return StarsFormula.costForNextStar(stars);
   }

   public double getLevelProgress(UUID uuid) {
      return PlayerStatsMiddleware.get().getStarProgress(uuid);
   }

   public double getLevelProgress(ProgressionPlayerData data) {
      return data == null ? 0.0D : this.getLevelProgress(data.getUuid());
   }

   /**
    * Stars are derived from total XP and cannot be stored.
    * Kept for API compatibility — no-ops with a log for admins using old flow.
    */
   public void setStars(UUID uuid, String name, long stars) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core != null) {
         core.getLogger().info(
            "[Progression] Ignoring setStars for " + name + " — stars are derived from total XP."
         );
      }
   }

   public void addStars(UUID uuid, String name, long amount) {
      this.setStars(uuid, name, amount);
   }

   public void removeStars(UUID uuid, String name, long amount) {
      this.setStars(uuid, name, amount);
   }

   public void addSkillXp(UUID uuid, String name, SkillType skill, double amount) {
      if (amount == 0.0D || skill == null) {
         return;
      }
      ProgressionPlayerData data = this.load(uuid, name);
      data.addSkillXp(skill, amount);
   }

   public int getSkillLevel(UUID uuid, SkillType skill) {
      if (skill == null) {
         return 0;
      }

      double xpPerLevel = DonutSMPCore.getInstance().getConfig().getDouble("progression.skill-xp-per-level", 1000.0D);
      if (xpPerLevel <= 0.0D) {
         return 0;
      }

      return (int) (this.getSkillXp(uuid, skill) / xpPerLevel);
   }

   public double getSkillXp(UUID uuid, SkillType skill) {
      ProgressionPlayerData data = this.cache.get(uuid);
      if (data != null) {
         return data.getSkillXp(skill);
      }

      ProgressionPlayerData loaded = this.repository.load(uuid);
      return loaded == null ? 0.0D : loaded.getSkillXp(skill);
   }

   public List<LeaderboardEntry> getStarsLeaderboard(int limit) {
      List<LeaderboardEntry> weighted = this.getWeightedExperienceLeaderboard(limit);
      ArrayList<LeaderboardEntry> stars = new ArrayList<>(weighted.size());
      for (LeaderboardEntry entry : weighted) {
         long starCount = StarsFormula.starsFromTotalXp(entry.score());
         stars.add(new LeaderboardEntry(
            entry.rank(),
            entry.uuid(),
            entry.playerName(),
            starCount,
            String.valueOf(starCount)
         ));
      }
      return stars;
   }

   public List<LeaderboardEntry> getStatLeaderboard(ProgressionStatType type, int limit) {
      // Always-tracked stats (chat/joins/leaves) live in SQL even when vanilla read-through is on.
      if (PlayerStatsMiddleware.get().useVanillaProgression() && type != null && !type.isAlwaysTracked()) {
         return this.buildVanillaLeaderboard(limit, uuid -> PlayerStatsMiddleware.get().getProgressionStat(uuid, type));
      }
      this.saveDirtyPlayers();
      return this.repository.getStatLeaderboard(type, limit);
   }

   public List<LeaderboardEntry> getWeightedExperienceLeaderboard(int limit) {
      if (PlayerStatsMiddleware.get().useVanillaProgression()) {
         return this.buildVanillaLeaderboard(limit, PlayerStatsMiddleware.get()::getTotalWeightedXp);
      }
      this.saveDirtyPlayers();
      return this.repository.getWeightedExperienceLeaderboard(limit);
   }

   /**
    * Vanilla mode never writes progression counters to the DB, so /progboard must rank from
    * live Bukkit statistics for known + online players instead of stale SQL rows.
    */
   private List<LeaderboardEntry> buildVanillaLeaderboard(int limit, java.util.function.ToDoubleFunction<UUID> scoreOf) {
      if (limit <= 0) {
         return List.of();
      }

      LinkedHashMap<UUID, String> candidates = new LinkedHashMap<>(this.repository.listAllPlayers());
      for (Player online : Bukkit.getOnlinePlayers()) {
         candidates.put(online.getUniqueId(), online.getName());
      }

      ArrayList<LeaderboardEntry> scored = new ArrayList<>(candidates.size());
      for (Map.Entry<UUID, String> entry : candidates.entrySet()) {
         double score = scoreOf.applyAsDouble(entry.getKey());
         if (score <= 0.0D) {
            continue;
         }
         scored.add(LeaderboardEntry.of(0, entry.getKey(), entry.getValue(), score));
      }

      scored.sort((left, right) -> {
         int byScore = Double.compare(right.score(), left.score());
         if (byScore != 0) {
            return byScore;
         }
         return left.playerName().compareToIgnoreCase(right.playerName());
      });

      int size = Math.min(limit, scored.size());
      ArrayList<LeaderboardEntry> ranked = new ArrayList<>(size);
      for (int index = 0; index < size; index++) {
         LeaderboardEntry entry = scored.get(index);
         ranked.add(new LeaderboardEntry(
            index + 1,
            entry.uuid(),
            entry.playerName(),
            entry.score(),
            entry.scoreLabel()
         ));
      }
      return ranked;
   }

   // ── DB backend used only by PlayerStatsMiddleware ─────────────────────────

   public double dbGetStat(UUID uuid, ProgressionStatType type) {
      if (type == null) {
         return 0.0D;
      }
      ProgressionPlayerData data = this.cache.get(uuid);
      if (data != null) {
         return data.getStat(type);
      }
      ProgressionPlayerData loaded = this.repository.load(uuid);
      return loaded == null ? 0.0D : loaded.getStat(type);
   }

   public void dbAddStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      if (amount == 0.0D || type == null) {
         return;
      }
      this.load(uuid, name).addStat(type, amount);
   }

   public void dbSetStat(UUID uuid, String name, ProgressionStatType type, double value) {
      if (type == null) {
         return;
      }
      this.load(uuid, name).setStat(type, value);
   }

   /** Force a full DB write of counters + skills, ignoring vanilla read-through save policy. */
   public void forcePersist(UUID uuid) {
      if (uuid == null) {
         return;
      }
      ProgressionPlayerData data = this.cache.get(uuid);
      if (data == null) {
         return;
      }
      this.repository.save(data);
   }

   public void dbRemoveStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      if (type == null || amount == 0.0D) {
         return;
      }
      ProgressionPlayerData data = this.load(uuid, name);
      data.setStat(type, Math.max(0.0D, data.getStat(type) - amount));
   }

   public void playStarUpEffects(Player player, long stars) {
      if (player == null || !player.isOnline()) {
         return;
      }
      player.sendMessage(LegacyColors.color(
         "#FFFFFF&lLEVEL UP#AAAAAA! #AAAAAA&oYou are now #FFD700★ #00FC88"
            + stars
            + " #AAAAAA&o!"
      ));
      player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
   }

   private void tickOnlinePlayers() {
      PlayerStatsMiddleware middleware = PlayerStatsMiddleware.get();
      for (Player player : Bukkit.getOnlinePlayers()) {
         if (this.cache.containsKey(player.getUniqueId())) {
            middleware.notifyStarUpsIfNeeded(player.getUniqueId());
         }
      }
   }
}
