package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import gg.drak.opendonut.stats.PlayerStatsMiddleware;
import gg.drak.opendonut.stats.StarsFormula;
import gg.drak.opendonut.stats.StatsContainer;
import gg.drak.opendonut.stats.StatsGuiRefresh;
import gg.drak.opendonut.stats.StatsRegistry;
import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ProgressionService {
   private static ProgressionService instance;

   private final ProgressionRepository repository;

   public ProgressionService(JavaPlugin plugin, ProgressionRepository repository) {
      this.repository = repository;
      instance = this;

      Bukkit.getScheduler().runTaskTimer(plugin, this::tickOnlinePlayers, 20L, 20L);
   }

   public static ProgressionService getInstance() {
      return instance;
   }

   public Map<UUID, String> listAllPlayers() {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? this.repository.listAllPlayers() : registry.listPlayers();
   }

   public ProgressionPlayerData get(UUID uuid) {
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.get(uuid);
      return container == null ? null : new ProgressionPlayerData(container);
   }

   public ProgressionPlayerData load(UUID uuid, String name) {
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null
         ? new StatsContainer(uuid, name)
         : registry.getOrCreate(uuid, name);
      if (name != null && !name.isBlank()) {
         container.setName(name);
      }
      return new ProgressionPlayerData(container);
   }

   /** Hydrate a player first, then initialize and persist the star notification baseline. */
   public void initializeStarLevel(Player player) {
      this.initializeStarLevel(player, null);
   }

   /** Hydrate a player, initialize stars, and run an optional post-hydration action. */
   public void initializeStarLevel(Player player, Runnable afterReady) {
      if (player == null) {
         return;
      }
      StatsRegistry registry = StatsRegistry.get();
      if (registry == null) {
         this.load(player.getUniqueId(), player.getName());
         PlayerStatsMiddleware.get().notifyStarUpsIfNeeded(player.getUniqueId());
         if (afterReady != null) {
            afterReady.run();
         }
         return;
      }

      registry.ensureLoadedAsync(player.getUniqueId(), player.getName(), () ->
         StatsGuiRefresh.runOnPlayer(player, () -> {
            if (player.isOnline()) {
               PlayerStatsMiddleware.get().notifyStarUpsIfNeeded(player.getUniqueId());
            }
            if (afterReady != null) {
               afterReady.run();
            }
         })
      );
   }

   public void unload(UUID uuid) {
      StatsRegistry registry = StatsRegistry.get();
      if (registry != null) {
         registry.saveOne(uuid);
      }
   }

   public void saveDirtyPlayers() {
      StatsRegistry registry = StatsRegistry.get();
      if (registry != null) {
         registry.saveDirty();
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
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.get(uuid);
      return container == null ? 0.0D : container.getSkillXp(skill);
   }

   public List<LeaderboardEntry> getStarsLeaderboard(int limit) {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? List.of() : registry.starsLeaderboard(limit);
   }

   public List<LeaderboardEntry> getStatLeaderboard(ProgressionStatType type, int limit) {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? List.of() : registry.statLeaderboard(type, limit);
   }

   public List<LeaderboardEntry> getWeightedExperienceLeaderboard(int limit) {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? List.of() : registry.weightedLeaderboard(limit);
   }

   // ── DB backend used only by PlayerStatsMiddleware ─────────────────────────

   public double dbGetStat(UUID uuid, ProgressionStatType type) {
      if (type == null) {
         return 0.0D;
      }
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.get(uuid);
      return container == null ? 0.0D : container.getProgression(type);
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
      StatsRegistry registry = StatsRegistry.get();
      if (registry != null) {
         StatsContainer container = registry.get(uuid);
         if (container != null) {
            container.markDirty();
         }
         registry.saveOne(uuid, true, false);
      }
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
      StatsRegistry registry = StatsRegistry.get();
      for (Player player : Bukkit.getOnlinePlayers()) {
         if (registry != null && registry.get(player.getUniqueId()) != null) {
            middleware.notifyStarUpsIfNeeded(player.getUniqueId());
         }
      }
   }
}
