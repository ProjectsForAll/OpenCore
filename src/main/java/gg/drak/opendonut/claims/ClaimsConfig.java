package gg.drak.opendonut.claims;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

public final class ClaimsConfig {
   private static final String ROOT = "claims.";

   private final int maxChunksBase;
   private final int maxMembersBase;
   private final double claimCost;
   private final Material selectionTool;
   private final List<LevelEntry> levels;
   private final double upkeepPerChunk;
   private final long upkeepIntervalMinutes;
   private final boolean unclaimOnFailedUpkeep;
   private final double taxPerMember;

   private ClaimsConfig(
      int maxChunksBase,
      int maxMembersBase,
      double claimCost,
      Material selectionTool,
      List<LevelEntry> levels,
      double upkeepPerChunk,
      long upkeepIntervalMinutes,
      boolean unclaimOnFailedUpkeep,
      double taxPerMember
   ) {
      this.maxChunksBase = maxChunksBase;
      this.maxMembersBase = maxMembersBase;
      this.claimCost = claimCost;
      this.selectionTool = selectionTool;
      this.levels = levels;
      this.upkeepPerChunk = upkeepPerChunk;
      this.upkeepIntervalMinutes = upkeepIntervalMinutes;
      this.unclaimOnFailedUpkeep = unclaimOnFailedUpkeep;
      this.taxPerMember = taxPerMember;
   }

   public static ClaimsConfig load(JavaPlugin plugin) {
      ensureDefaults(plugin);
      ConfigurationSection root = plugin.getConfig().getConfigurationSection("claims");
      int maxChunksBase = root.getInt("max-chunks-base", 4);
      int maxMembersBase = root.getInt("max-members-base", 10);
      double claimCost = root.getDouble("claim-cost", 0.0);
      Material tool = Material.matchMaterial(root.getString("selection-tool", "GOLDEN_HOE"));
      if (tool == null) {
         tool = Material.GOLDEN_HOE;
      }

      List<LevelEntry> levels = new ArrayList<>();
      List<?> rawLevels = root.getMapList("levels");
      for (Object raw : rawLevels) {
         if (!(raw instanceof java.util.Map<?, ?> map)) {
            continue;
         }
         int level = toInt(map.get("level"), 1);
         long score = toLong(map.get("score"), 0L);
         int maxChunks = toInt(map.get("max-chunks"), maxChunksBase);
         int maxMembers = toInt(map.get("max-members"), maxMembersBase);
         levels.add(new LevelEntry(level, score, maxChunks, maxMembers));
      }
      levels.sort((a, b) -> Integer.compare(a.level(), b.level()));
      if (levels.isEmpty()) {
         levels.add(new LevelEntry(1, 0L, maxChunksBase, maxMembersBase));
      }
      return new ClaimsConfig(
         maxChunksBase,
         maxMembersBase,
         claimCost,
         tool,
         List.copyOf(levels),
         root.getDouble("upkeep-per-chunk", 0.0),
         root.getLong("upkeep-interval-minutes", 60L),
         root.getBoolean("unclaim-on-failed-upkeep", false),
         root.getDouble("tax-per-member", 0.0)
      );
   }

   public static void ensureDefaults(JavaPlugin plugin) {
      if (!plugin.getConfig().isConfigurationSection("claims")) {
         plugin.getConfig().createSection("claims");
      }
      ConfigurationSection root = plugin.getConfig().getConfigurationSection("claims");
      if (!root.contains("max-chunks-base")) {
         root.set("max-chunks-base", 4);
      }
      if (!root.contains("max-members-base")) {
         root.set("max-members-base", 10);
      }
      if (!root.contains("claim-cost")) {
         root.set("claim-cost", 0);
      }
      if (!root.contains("selection-tool")) {
         root.set("selection-tool", "GOLDEN_HOE");
      }
      if (!root.contains("upkeep-per-chunk")) {
         root.set("upkeep-per-chunk", 0.0);
      }
      if (!root.contains("upkeep-interval-minutes")) {
         root.set("upkeep-interval-minutes", 60);
      }
      if (!root.contains("unclaim-on-failed-upkeep")) {
         root.set("unclaim-on-failed-upkeep", false);
      }
      if (!root.contains("tax-per-member")) {
         root.set("tax-per-member", 0.0);
      }
      if (!root.contains("web-map.enabled")) {
         root.set("web-map.enabled", true);
      }
      if (!root.isList("levels") || root.getMapList("levels").isEmpty()) {
         List<java.util.Map<String, Object>> defaults = new ArrayList<>();
         defaults.add(levelMap(1, 0, 4, 10));
         defaults.add(levelMap(2, 1000, 8, 15));
         defaults.add(levelMap(3, 5000, 16, 25));
         defaults.add(levelMap(4, 15000, 32, 40));
         defaults.add(levelMap(5, 50000, 64, 50));
         root.set("levels", defaults);
      }
      plugin.saveConfig();
   }

   private static java.util.Map<String, Object> levelMap(int level, long score, int maxChunks, int maxMembers) {
      java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
      map.put("level", level);
      map.put("score", score);
      map.put("max-chunks", maxChunks);
      map.put("max-members", maxMembers);
      return map;
   }

   private static int toInt(Object value, int fallback) {
      if (value instanceof Number number) {
         return number.intValue();
      }
      if (value instanceof String string) {
         try {
            return Integer.parseInt(string.trim());
         } catch (NumberFormatException ignored) {
            return fallback;
         }
      }
      return fallback;
   }

   private static long toLong(Object value, long fallback) {
      if (value instanceof Number number) {
         return number.longValue();
      }
      if (value instanceof String string) {
         try {
            return Long.parseLong(string.trim());
         } catch (NumberFormatException ignored) {
            return fallback;
         }
      }
      return fallback;
   }

   public int getMaxChunksBase() {
      return this.maxChunksBase;
   }

   public int getMaxMembersBase() {
      return this.maxMembersBase;
   }

   public double getClaimCost() {
      return this.claimCost;
   }

   public Material getSelectionTool() {
      return this.selectionTool;
   }

   public List<LevelEntry> getLevels() {
      return this.levels;
   }

   public double upkeepPerChunk() {
      return this.upkeepPerChunk;
   }

   public long upkeepIntervalMinutes() {
      return this.upkeepIntervalMinutes;
   }

   public boolean unclaimOnFailedUpkeep() {
      return this.unclaimOnFailedUpkeep;
   }

   public double taxPerMember() {
      return this.taxPerMember;
   }

   public LevelEntry resolveLevel(long score) {
      LevelEntry current = this.levels.getFirst();
      for (LevelEntry entry : this.levels) {
         if (score >= entry.score()) {
            current = entry;
         } else {
            break;
         }
      }
      return current;
   }

   public record LevelEntry(int level, long score, int maxChunks, int maxMembers) {
   }
}
