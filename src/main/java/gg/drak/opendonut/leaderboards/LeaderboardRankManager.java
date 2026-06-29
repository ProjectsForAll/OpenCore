package gg.drak.opendonut.leaderboards;

import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import me.clip.placeholderapi.PlaceholderAPI;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.leaderboards.LeaderboardRankConfig.LeaderboardDefinition;
import gg.drak.opendonut.leaderboards.LeaderboardStatRepository.LeaderboardPlayerValue;
import skido.oOKoOoOK;

/**
 * Polls PlaceholderAPI values for online players, stores them in the database,
 * and assigns configured LuckPerms groups to top leaderboard spots.
 * <p>
 * Rank removals and grants are batched after every configured leaderboard has
 * been processed so a player is not stripped of a group they still qualify for
 * on another leaderboard.
 */
public final class LeaderboardRankManager {
   private final DonutSMPCore plugin;
   private final LeaderboardRankConfig config;
   private final LeaderboardStatRepository repository;
   private final AtomicBoolean tickInProgress = new AtomicBoolean(false);
   private final Map<UUID, Set<String>> lastAppliedRanks = new ConcurrentHashMap<>();
   private LuckPerms luckPerms;

   public LeaderboardRankManager(DonutSMPCore plugin) {
      this.plugin = plugin;
      this.config = new LeaderboardRankConfig();
      this.repository = new LeaderboardStatRepository();
      this.hookLuckPerms();
   }

   public void start() {
      if (this.config.isEmpty()) {
         this.plugin.getLogger().info("[LeaderboardRanks] No leaderboards configured in leaderboards.yml.");
         return;
      }

      if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
         this.plugin.getLogger().warning("[LeaderboardRanks] PlaceholderAPI is required but not installed.");
         return;
      }

      if (this.luckPerms == null) {
         this.plugin.getLogger().warning("[LeaderboardRanks] LuckPerms is required but not installed.");
         return;
      }

      long interval = this.config.getPollIntervalTicks();
      oOKoOoOK.getInstance().runTimerAsync(this::runUpdateCycle, interval, interval);
      this.plugin.getLogger().info(
         "[LeaderboardRanks] Started with "
            + this.config.getLeaderboards().size()
            + " leaderboard(s), polling every "
            + this.config.getPollIntervalSeconds()
            + "s."
      );
   }

   public void reload() {
      this.config.reload();
      this.hookLuckPerms();
   }

   private void hookLuckPerms() {
      try {
         if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            this.luckPerms = LuckPermsProvider.get();
         } else {
            this.luckPerms = null;
         }
      } catch (IllegalStateException exception) {
         this.luckPerms = null;
      }
   }

   private void runUpdateCycle() {
      if (this.config.isEmpty() || this.luckPerms == null) {
         return;
      }

      if (!this.tickInProgress.compareAndSet(false, true)) {
         return;
      }

      oOKoOoOK.getInstance().runGlobal(() -> {
         Map<String, Map<UUID, LeaderboardPlayerValue>> polledValues = this.pollOnlinePlayers();
         oOKoOoOK.getInstance().runAsync(() -> {
            Map<String, List<LeaderboardPlayerValue>> topPlayersByLeaderboard;
            try {
               topPlayersByLeaderboard = this.repository.persistPolledValuesAndLoadTops(
                  polledValues,
                  this.config.getLeaderboards()
               );
            } catch (SQLException exception) {
               this.plugin.getLogger().warning("[LeaderboardRanks] Failed to persist stats: " + exception.getMessage());
               this.tickInProgress.set(false);
               return;
            }

            oOKoOoOK.getInstance().runGlobal(() -> {
               try {
                  this.applyRankUpdates(topPlayersByLeaderboard);
               } finally {
                  this.tickInProgress.set(false);
               }
            });
         });
      });
   }

   private Map<String, Map<UUID, LeaderboardPlayerValue>> pollOnlinePlayers() {
      Map<String, Map<UUID, LeaderboardPlayerValue>> valuesByLeaderboard = new HashMap<>();

      for (LeaderboardDefinition leaderboard : this.config.getLeaderboards().values()) {
         valuesByLeaderboard.put(leaderboard.id(), new HashMap<>());
      }

      for (Player player : Bukkit.getOnlinePlayers()) {
         for (LeaderboardDefinition leaderboard : this.config.getLeaderboards().values()) {
            double value = this.resolvePlaceholderValue(player, leaderboard.placeholder());
            valuesByLeaderboard.get(leaderboard.id()).put(player.getUniqueId(), new LeaderboardPlayerValue(player.getUniqueId(), player.getName(), value));
         }
      }

      return valuesByLeaderboard;
   }

   private double resolvePlaceholderValue(Player player, String placeholder) {
      try {
         String resolved = PlaceholderAPI.setPlaceholders(player, placeholder);
         return parseNumericValue(resolved);
      } catch (Throwable throwable) {
         this.plugin.getLogger().fine("[LeaderboardRanks] Failed to resolve placeholder for " + player.getName() + ": " + throwable.getMessage());
         return 0.0D;
      }
   }

   static double parseNumericValue(String raw) {
      if (raw == null) {
         return 0.0D;
      }

      String cleaned = raw.trim().replace(",", "");
      if (cleaned.isEmpty()) {
         return 0.0D;
      }

      try {
         return Double.parseDouble(cleaned);
      } catch (NumberFormatException ignored) {
         StringBuilder digits = new StringBuilder();
         boolean decimalSeen = false;

         for (int index = 0; index < cleaned.length(); index++) {
            char character = cleaned.charAt(index);
            if (Character.isDigit(character)) {
               digits.append(character);
            } else if (character == '.' && !decimalSeen) {
               digits.append(character);
               decimalSeen = true;
            }
         }

         if (digits.isEmpty()) {
            return 0.0D;
         }

         try {
            return Double.parseDouble(digits.toString());
         } catch (NumberFormatException ignoredAgain) {
            return 0.0D;
         }
      }
   }

   private void applyRankUpdates(Map<String, List<LeaderboardPlayerValue>> topPlayersByLeaderboard) {
      Map<UUID, Set<String>> desiredRanksByPlayer = new HashMap<>();

      for (LeaderboardDefinition leaderboard : this.config.getLeaderboards().values()) {
         List<LeaderboardPlayerValue> topPlayers = topPlayersByLeaderboard.getOrDefault(leaderboard.id(), List.of());

         for (Map.Entry<Integer, String> rankEntry : leaderboard.ranksByPosition().entrySet()) {
            int position = rankEntry.getKey();
            String rankGroup = rankEntry.getValue();
            if (position <= 0 || position > topPlayers.size()) {
               continue;
            }

            UUID holder = topPlayers.get(position - 1).uuid();
            desiredRanksByPlayer.computeIfAbsent(holder, ignored -> new HashSet<>()).add(rankGroup);
         }
      }

      Set<String> managedRanks = this.config.getAllRankNames();
      Set<UUID> affectedPlayers = new HashSet<>(desiredRanksByPlayer.keySet());
      affectedPlayers.addAll(this.lastAppliedRanks.keySet());

      for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
         Set<String> managedHeld = this.getManagedRanksHeld(onlinePlayer.getUniqueId(), managedRanks);
         if (!managedHeld.isEmpty()) {
            affectedPlayers.add(onlinePlayer.getUniqueId());
         }
      }

      Map<UUID, Set<String>> nextAppliedRanks = new HashMap<>();

      for (UUID playerId : affectedPlayers) {
         Set<String> desiredRanks = desiredRanksByPlayer.getOrDefault(playerId, Collections.emptySet());
         Set<String> currentRanks = this.getManagedRanksHeld(playerId, managedRanks);

         for (String rank : currentRanks) {
            if (!desiredRanks.contains(rank)) {
               this.removeRank(playerId, rank);
            }
         }

         for (String rank : desiredRanks) {
            if (!currentRanks.contains(rank)) {
               this.addRank(playerId, rank);
            }
         }

         if (!desiredRanks.isEmpty()) {
            nextAppliedRanks.put(playerId, Set.copyOf(desiredRanks));
         }
      }

      this.lastAppliedRanks.clear();
      this.lastAppliedRanks.putAll(nextAppliedRanks);
   }

   private Set<String> getManagedRanksHeld(UUID playerId, Set<String> managedRanks) {
      User user = this.loadUser(playerId);
      if (user == null) {
         return Collections.emptySet();
      }

      Set<String> held = new HashSet<>();
      for (InheritanceNode node : user.getNodes(NodeType.INHERITANCE)) {
         String groupName = node.getGroupName();
         for (String managedRank : managedRanks) {
            if (managedRank.equalsIgnoreCase(groupName)) {
               held.add(managedRank);
               break;
            }
         }
      }

      return held;
   }

   private User loadUser(UUID playerId) {
      User cached = this.luckPerms.getUserManager().getUser(playerId);
      if (cached != null) {
         return cached;
      }

      try {
         return this.luckPerms.getUserManager().loadUser(playerId).join();
      } catch (Exception exception) {
         this.plugin.getLogger().warning("[LeaderboardRanks] Failed to load LuckPerms user " + playerId + ": " + exception.getMessage());
         return null;
      }
   }

   private void addRank(UUID playerId, String rankGroup) {
      User user = this.loadUser(playerId);
      if (user == null) {
         return;
      }

      if (this.hasRank(user, rankGroup)) {
         return;
      }

      user.data().add(InheritanceNode.builder(rankGroup).build());
      this.luckPerms.getUserManager().saveUser(user);
      this.plugin.getLogger().info("[LeaderboardRanks] Granted rank '" + rankGroup + "' to " + playerId);
   }

   private void removeRank(UUID playerId, String rankGroup) {
      User user = this.loadUser(playerId);
      if (user == null) {
         return;
      }

      if (!this.hasRank(user, rankGroup)) {
         return;
      }

      user.data().remove(InheritanceNode.builder(rankGroup).build());
      this.luckPerms.getUserManager().saveUser(user);
      this.plugin.getLogger().info("[LeaderboardRanks] Removed rank '" + rankGroup + "' from " + playerId);
   }

   private boolean hasRank(User user, String rankGroup) {
      for (InheritanceNode node : user.getNodes(NodeType.INHERITANCE)) {
         if (rankGroup.equalsIgnoreCase(node.getGroupName())) {
            return true;
         }
      }

      return false;
   }
}
