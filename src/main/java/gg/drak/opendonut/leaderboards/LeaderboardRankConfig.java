package gg.drak.opendonut.leaderboards;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import gg.drak.opendonut.DonutSMPCore;

/**
 * Loads {@code leaderboards.yml} and exposes parsed leaderboard definitions.
 */
public final class LeaderboardRankConfig {
   private final File file;
   private FileConfiguration config;
   private int pollIntervalSeconds = 5;
   private Map<String, LeaderboardDefinition> leaderboards = Collections.emptyMap();
   private Set<String> allRankNames = Collections.emptySet();

   public LeaderboardRankConfig() {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      this.file = new File(plugin.getDataFolder(), "leaderboards.yml");
      if (!this.file.exists()) {
         plugin.saveResource("leaderboards.yml", false);
      }

      this.reload();
   }

   public void reload() {
      this.config = YamlConfiguration.loadConfiguration(this.file);
      this.pollIntervalSeconds = Math.max(1, this.config.getInt("poll-interval-seconds", 5));
      this.leaderboards = this.parseLeaderboards();
      this.allRankNames = this.collectRankNames(this.leaderboards);
   }

   public int getPollIntervalSeconds() {
      return this.pollIntervalSeconds;
   }

   public long getPollIntervalTicks() {
      return this.pollIntervalSeconds * 20L;
   }

   public Map<String, LeaderboardDefinition> getLeaderboards() {
      return this.leaderboards;
   }

   public Set<String> getAllRankNames() {
      return this.allRankNames;
   }

   public boolean isEmpty() {
      return this.leaderboards.isEmpty();
   }

   private Map<String, LeaderboardDefinition> parseLeaderboards() {
      ConfigurationSection section = this.config.getConfigurationSection("leaderboards");
      if (section == null || section.getKeys(false).isEmpty()) {
         return Collections.emptyMap();
      }

      Map<String, LeaderboardDefinition> parsed = new LinkedHashMap<>();

      for (String id : section.getKeys(false)) {
         ConfigurationSection entry = section.getConfigurationSection(id);
         if (entry == null) {
            continue;
         }

         String placeholder = entry.getString("placeholder");
         if (placeholder == null || placeholder.isBlank()) {
            DonutSMPCore.getInstance().getLogger().warning("[LeaderboardRanks] Skipping '" + id + "': missing placeholder.");
            continue;
         }

         ConfigurationSection ranksSection = entry.getConfigurationSection("ranks");
         if (ranksSection == null || ranksSection.getKeys(false).isEmpty()) {
            DonutSMPCore.getInstance().getLogger().warning("[LeaderboardRanks] Skipping '" + id + "': missing ranks.");
            continue;
         }

         TreeMap<Integer, String> ranks = new TreeMap<>();
         for (String rankKey : ranksSection.getKeys(false)) {
            try {
               int position = Integer.parseInt(rankKey);
               if (position < 1) {
                  continue;
               }

               String group = ranksSection.getString(rankKey);
               if (group != null && !group.isBlank()) {
                  ranks.put(position, group.trim());
               }
            } catch (NumberFormatException ignored) {
               DonutSMPCore.getInstance().getLogger().warning("[LeaderboardRanks] Invalid rank position '" + rankKey + "' in '" + id + "'.");
            }
         }

         if (ranks.isEmpty()) {
            DonutSMPCore.getInstance().getLogger().warning("[LeaderboardRanks] Skipping '" + id + "': no valid rank positions.");
            continue;
         }

         parsed.put(id, new LeaderboardDefinition(id, placeholder.trim(), ranks));
      }

      return Collections.unmodifiableMap(parsed);
   }

   private Set<String> collectRankNames(Map<String, LeaderboardDefinition> definitions) {
      Set<String> names = new HashSet<>();
      for (LeaderboardDefinition definition : definitions.values()) {
         names.addAll(definition.rankGroups().values());
      }
      return Collections.unmodifiableSet(names);
   }

   public void save() {
      try {
         this.config.save(this.file);
      } catch (IOException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[LeaderboardRanks] Failed to save leaderboards.yml: " + exception.getMessage());
      }
   }

   public record LeaderboardDefinition(String id, String placeholder, TreeMap<Integer, String> rankGroups) {
      public LeaderboardDefinition {
         rankGroups = new TreeMap<>(rankGroups);
      }

      public int maxRankPosition() {
         return this.rankGroups.isEmpty() ? 0 : this.rankGroups.lastKey();
      }

      public Map<Integer, String> ranksByPosition() {
         return Collections.unmodifiableMap(this.rankGroups);
      }
   }
}
