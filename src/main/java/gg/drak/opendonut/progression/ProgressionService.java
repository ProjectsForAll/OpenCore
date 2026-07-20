package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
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
      if (data != null && data.isDirty()) {
         this.repository.save(data);
      }
   }

   public void saveDirtyPlayers() {
      for (ProgressionPlayerData data : this.cache.values()) {
         if (data.isDirty()) {
            this.repository.save(data);
         }
      }
   }

   public void addStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      if (amount == 0.0D) {
         return;
      }

      ProgressionPlayerData data = this.load(uuid, name);
      data.addStat(type, amount);
      this.checkLevelUp(data);
   }

   public void addSkillXp(UUID uuid, String name, SkillType skill, double amount) {
      if (amount == 0.0D || skill == null) {
         return;
      }

      ProgressionPlayerData data = this.load(uuid, name);
      data.addSkillXp(skill, amount);
   }

   public double getTotalExperience(ProgressionPlayerData data) {
      double total = 0.0D;
      for (ProgressionStatType type : ProgressionStatType.values()) {
         total += data.getStat(type) * type.getWeight();
      }
      return total;
   }

   public double getCurrentLevelExperience(ProgressionPlayerData data) {
      return this.getTotalExperience(data) - data.getCountedExperience();
   }

   public double getNeededExperience(long stars) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      double multiplier = core.getConfig().getDouble("progression.formula-multiplier", 250.0D);
      double base = core.getConfig().getDouble("progression.formula-base", 500.0D);
      double maxNeeded = core.getConfig().getDouble("progression.max-needed", 5000.0D);
      return Math.min(maxNeeded, stars * multiplier + base);
   }

   public double getLevelProgress(ProgressionPlayerData data) {
      double needed = this.getNeededExperience(data.getStars());
      if (needed <= 0.0D) {
         return 0.0D;
      }
      double raw = this.getCurrentLevelExperience(data) / needed;
      raw = Math.max(0.0D, Math.min(1.0D, raw));
      return Math.round(raw * 100.0D) / 100.0D;
   }

   public void checkLevelUp(ProgressionPlayerData data) {
      int safety = 0;
      while (safety < 100) {
         double needed = this.getNeededExperience(data.getStars());
         if (needed <= 0.0D || this.getCurrentLevelExperience(data) < needed) {
            break;
         }

         data.setCountedExperience(data.getCountedExperience() + needed);
         data.setStars(data.getStars() + 1L);
         this.playLevelUpEffects(data);
         safety++;
      }
   }

   public int getStars(UUID uuid) {
      ProgressionPlayerData data = this.cache.get(uuid);
      if (data != null) {
         return (int) Math.min(Integer.MAX_VALUE, data.getStars());
      }

      ProgressionPlayerData loaded = this.repository.load(uuid);
      if (loaded == null) {
         return 0;
      }
      return (int) Math.min(Integer.MAX_VALUE, loaded.getStars());
   }

   public int getSkillLevel(UUID uuid, SkillType skill) {
      if (skill == null) {
         return 0;
      }

      double xpPerLevel = DonutSMPCore.getInstance().getConfig().getDouble("progression.skill-xp-per-level", 1000.0D);
      if (xpPerLevel <= 0.0D) {
         return 0;
      }

      ProgressionPlayerData data = this.cache.get(uuid);
      double xp = data == null ? 0.0D : data.getSkillXp(skill);
      if (data == null) {
         ProgressionPlayerData loaded = this.repository.load(uuid);
         if (loaded != null) {
            xp = loaded.getSkillXp(skill);
         }
      }
      return (int) (xp / xpPerLevel);
   }

   public double getSkillXp(UUID uuid, SkillType skill) {
      ProgressionPlayerData data = this.cache.get(uuid);
      if (data != null) {
         return data.getSkillXp(skill);
      }

      ProgressionPlayerData loaded = this.repository.load(uuid);
      return loaded == null ? 0.0D : loaded.getSkillXp(skill);
   }

   public void setStars(UUID uuid, String name, long stars) {
      ProgressionPlayerData data = this.load(uuid, name);
      data.setStars(stars);
   }

   public void addStars(UUID uuid, String name, long amount) {
      ProgressionPlayerData data = this.load(uuid, name);
      data.setStars(data.getStars() + amount);
   }

   public void removeStars(UUID uuid, String name, long amount) {
      ProgressionPlayerData data = this.load(uuid, name);
      data.setStars(Math.max(0L, data.getStars() - amount));
   }

   public double getStat(UUID uuid, ProgressionStatType type) {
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

   public void setStat(UUID uuid, String name, ProgressionStatType type, double value) {
      if (type == null) {
         return;
      }
      ProgressionPlayerData data = this.load(uuid, name);
      data.setStat(type, value);
      this.checkLevelUp(data);
   }

   public void removeStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      if (type == null || amount == 0.0D) {
         return;
      }
      ProgressionPlayerData data = this.load(uuid, name);
      data.setStat(type, Math.max(0.0D, data.getStat(type) - amount));
      this.checkLevelUp(data);
   }

   public List<LeaderboardEntry> getStarsLeaderboard(int limit) {
      this.saveDirtyPlayers();
      return this.repository.getStarsLeaderboard(limit);
   }

   public List<LeaderboardEntry> getStatLeaderboard(ProgressionStatType type, int limit) {
      this.saveDirtyPlayers();
      return this.repository.getStatLeaderboard(type, limit);
   }

   public List<LeaderboardEntry> getWeightedExperienceLeaderboard(int limit) {
      this.saveDirtyPlayers();
      return this.repository.getWeightedExperienceLeaderboard(limit);
   }

   private void tickOnlinePlayers() {
      for (Player player : Bukkit.getOnlinePlayers()) {
         ProgressionPlayerData data = this.cache.get(player.getUniqueId());
         if (data != null) {
            this.checkLevelUp(data);
         }
      }
   }

   private void playLevelUpEffects(ProgressionPlayerData data) {
      Player player = Bukkit.getPlayer(data.getUuid());
      if (player == null || !player.isOnline()) {
         return;
      }

      player.sendMessage(LegacyColors.color(
         "#FFFFFF&lLEVEL UP#AAAAAA! #AAAAAA&oYou are now #FFD700★ #00FC88"
            + data.getStars()
            + " #AAAAAA&o!"
      ));
      player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
   }
}
