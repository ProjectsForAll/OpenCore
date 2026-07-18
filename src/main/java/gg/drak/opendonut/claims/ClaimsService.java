package gg.drak.opendonut.claims;

import gg.drak.opendonut.api.team.ITeam;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class ClaimsService {
   private static ClaimsService instance;

   private final ClaimsRepository repository;
   private final ClaimsConfig config;
   private final ConcurrentHashMap<String, ClaimChunk> claimCache = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<String, Map<String, ClaimRole>> roleCache = new ConcurrentHashMap<>();

   public ClaimsService(ClaimsRepository repository, ClaimsConfig config) {
      this.repository = repository;
      this.config = config;
      this.claimCache.putAll(repository.loadAllClaims());
      instance = this;
   }

   public static ClaimsService getInstance() {
      return instance;
   }

   public ClaimsConfig getConfig() {
      return this.config;
   }

   public Optional<ClaimChunk> getClaim(String world, int chunkX, int chunkZ) {
      return Optional.ofNullable(this.claimCache.get(ClaimChunk.key(world, chunkX, chunkZ)));
   }

   public Optional<ClaimChunk> getClaim(Location location) {
      if (location == null || location.getWorld() == null) {
         return Optional.empty();
      }
      Chunk chunk = location.getChunk();
      return this.getClaim(chunk.getWorld().getName(), chunk.getX(), chunk.getZ());
   }

   public Collection<ClaimChunk> getAllClaims() {
      return this.claimCache.values();
   }

   public int countTeamClaims(String teamName) {
      int count = 0;
      for (ClaimChunk chunk : this.claimCache.values()) {
         if (chunk.getTeamName().equalsIgnoreCase(teamName)) {
            count++;
         }
      }
      return count;
   }

   public int countClaims(String teamName) {
      return this.countTeamClaims(teamName);
   }

   public Set<String> allClaimedTeamNames() {
      Set<String> names = ConcurrentHashMap.newKeySet();
      for (ClaimChunk chunk : this.claimCache.values()) {
         names.add(chunk.getTeamName());
      }
      return names;
   }

   public void unclaimAll(String teamName) {
      List<ClaimChunk> toRemove = this.claimCache.values().stream()
         .filter(chunk -> chunk.getTeamName().equalsIgnoreCase(teamName))
         .toList();
      for (ClaimChunk chunk : toRemove) {
         this.repository.deleteClaim(chunk.getWorld(), chunk.getX(), chunk.getZ());
         this.claimCache.remove(chunk.key());
      }
   }

   public ClaimResult claim(Player player) {
      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null) {
         return ClaimResult.fail("You must be in a team to claim land.");
      }

      this.ensureDefaultRoles(team.getName());

      if (!this.hasFlag(player, team.getName(), ClaimFlag.CLAIM)) {
         return ClaimResult.fail("You don't have permission to claim for your team.");
      }

      Location location = player.getLocation();
      Chunk chunk = location.getChunk();
      String world = chunk.getWorld().getName();
      int chunkX = chunk.getX();
      int chunkZ = chunk.getZ();

      if (this.getClaim(world, chunkX, chunkZ).isPresent()) {
         return ClaimResult.fail("This chunk is already claimed.");
      }

      ClaimsConfig.LevelEntry level = this.getTeamLevelEntry(team);
      if (this.countTeamClaims(team.getName()) >= level.maxChunks()) {
         return ClaimResult.fail("Your team has reached the maximum claim limit (" + level.maxChunks() + ").");
      }

      ClaimChunk claim = new ClaimChunk(world, chunkX, chunkZ, team.getName());
      if (!this.repository.insertClaim(claim)) {
         return ClaimResult.fail("Failed to save claim.");
      }
      this.claimCache.put(claim.key(), claim);
      this.refreshTeamLevel(team);
      return ClaimResult.ok("Chunk claimed for team #38C1FC" + team.getName() + "#00FC88.");
   }

   public ClaimResult unclaim(Player player) {
      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null) {
         return ClaimResult.fail("You must be in a team to unclaim land.");
      }

      if (!this.hasFlag(player, team.getName(), ClaimFlag.UNCLAIM)) {
         return ClaimResult.fail("You don't have permission to unclaim for your team.");
      }

      Location location = player.getLocation();
      Chunk chunk = location.getChunk();
      Optional<ClaimChunk> existing = this.getClaim(chunk.getWorld().getName(), chunk.getX(), chunk.getZ());
      if (existing.isEmpty()) {
         return ClaimResult.fail("This chunk is not claimed.");
      }

      ClaimChunk claim = existing.get();
      if (!claim.getTeamName().equalsIgnoreCase(team.getName())) {
         return ClaimResult.fail("Your team does not own this chunk.");
      }

      if (!this.repository.deleteClaim(claim.getWorld(), claim.getX(), claim.getZ())) {
         return ClaimResult.fail("Failed to remove claim.");
      }
      this.claimCache.remove(claim.key());
      return ClaimResult.ok("Chunk unclaimed.");
   }

   public boolean hasFlag(Player player, String teamName, ClaimFlag flag) {
      if (player.hasPermission("donutsmpcore.claims.admin")) {
         return true;
      }
      ClaimRole role = this.resolveRole(player.getUniqueId(), teamName);
      return role != null && role.hasFlag(flag);
   }

   public boolean hasFlagInClaim(Player player, Location location, ClaimFlag flag) {
      Optional<ClaimChunk> claim = this.getClaim(location);
      if (claim.isEmpty()) {
         return true;
      }
      if (player.hasPermission("donutsmpcore.claims.admin")) {
         return true;
      }

      ITeam playerTeam = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (playerTeam != null && playerTeam.getName().equalsIgnoreCase(claim.get().getTeamName())) {
         return this.hasFlag(player, claim.get().getTeamName(), flag);
      }

      return this.hasFlag(player, claim.get().getTeamName(), flag);
   }

   public ClaimRole resolveRole(UUID playerUuid, String teamName) {
      ITeam team = LandScoreHelper.resolveTeam(playerUuid);
      if (team == null || !team.getName().equalsIgnoreCase(teamName)) {
         return this.getRole(teamName, ClaimRole.VISITOR_ID);
      }
      if (team.isLeader(playerUuid)) {
         return this.getRole(teamName, ClaimRole.OWNER_ID);
      }

      Optional<String> assigned = this.repository.getMemberRoleId(teamName, playerUuid);
      String roleId = assigned.orElse(ClaimRole.MEMBER_ID);
      return this.getRole(teamName, roleId);
   }

   public ClaimRole getRole(String teamName, String roleId) {
      Map<String, ClaimRole> roles = this.roleCache.computeIfAbsent(teamName.toLowerCase(), key -> {
         Map<String, ClaimRole> loaded = this.repository.loadTeamRoles(teamName);
         if (loaded.isEmpty()) {
            loaded = this.buildDefaultRoles(teamName);
            for (ClaimRole role : loaded.values()) {
               this.repository.saveRole(role);
            }
         }
         return loaded;
      });
      return roles.get(roleId);
   }

   public List<ClaimRole> listRoles(String teamName) {
      Map<String, ClaimRole> roles = this.roleCache.computeIfAbsent(teamName.toLowerCase(), key -> this.repository.loadTeamRoles(teamName));
      if (roles.isEmpty()) {
         roles = this.buildDefaultRoles(teamName);
         this.roleCache.put(teamName.toLowerCase(), roles);
      }
      return roles.values().stream().sorted((a, b) -> Integer.compare(b.getWeight(), a.getWeight())).toList();
   }

   public void ensureDefaultRoles(String teamName) {
      Map<String, ClaimRole> roles = this.roleCache.computeIfAbsent(teamName.toLowerCase(), key -> this.repository.loadTeamRoles(teamName));
      if (roles.isEmpty()) {
         roles = this.buildDefaultRoles(teamName);
         for (ClaimRole role : roles.values()) {
            this.repository.saveRole(role);
         }
         this.roleCache.put(teamName.toLowerCase(), roles);
      }
   }

   private Map<String, ClaimRole> buildDefaultRoles(String teamName) {
      Map<String, ClaimRole> roles = new HashMap<>();
      roles.put(ClaimRole.OWNER_ID, ClaimRole.owner(teamName));
      roles.put(ClaimRole.ADMIN_ID, ClaimRole.admin(teamName));
      roles.put(ClaimRole.MEMBER_ID, ClaimRole.member(teamName));
      roles.put(ClaimRole.VISITOR_ID, ClaimRole.visitor(teamName));
      return roles;
   }

   public boolean createCustomRole(String teamName, String roleId, String displayName, int weight, Set<ClaimFlag> flags) {
      if (ClaimRole.OWNER_ID.equalsIgnoreCase(roleId)) {
         return false;
      }
      ClaimRole role = new ClaimRole(roleId.toLowerCase(), teamName, displayName, weight, flags);
      this.repository.saveRole(role);
      this.roleCache.computeIfAbsent(teamName.toLowerCase(), ignored -> new HashMap<>()).put(role.getId(), role);
      return true;
   }

   public boolean deleteCustomRole(String teamName, String roleId) {
      if (ClaimRole.OWNER_ID.equalsIgnoreCase(roleId)
         || ClaimRole.ADMIN_ID.equalsIgnoreCase(roleId)
         || ClaimRole.MEMBER_ID.equalsIgnoreCase(roleId)
         || ClaimRole.VISITOR_ID.equalsIgnoreCase(roleId)) {
         return false;
      }
      this.repository.deleteRole(teamName, roleId);
      Map<String, ClaimRole> roles = this.roleCache.get(teamName.toLowerCase());
      if (roles != null) {
         roles.remove(roleId.toLowerCase());
      }
      return true;
   }

   public boolean setMemberRole(String teamName, UUID target, String roleId) {
      if (this.getRole(teamName, roleId) == null) {
         return false;
      }
      this.repository.setMemberRole(teamName, target, roleId.toLowerCase());
      return true;
   }

   public boolean promoteMember(String teamName, UUID target) {
      ClaimRole current = this.resolveRole(target, teamName);
      if (current == null) {
         return false;
      }
      Optional<ClaimRole> next = this.listRoles(teamName).stream()
         .filter(role -> role.getWeight() > current.getWeight())
         .reduce((first, second) -> second);
      if (next.isEmpty()) {
         return false;
      }
      return this.setMemberRole(teamName, target, next.get().getId());
   }

   public boolean demoteMember(String teamName, UUID target) {
      ClaimRole current = this.resolveRole(target, teamName);
      if (current == null || ClaimRole.OWNER_ID.equals(current.getId())) {
         return false;
      }
      Optional<ClaimRole> previous = this.listRoles(teamName).stream()
         .filter(role -> role.getWeight() < current.getWeight())
         .findFirst();
      if (previous.isEmpty()) {
         return false;
      }
      return this.setMemberRole(teamName, target, previous.get().getId());
   }

   public boolean setRoleFlag(String teamName, String roleId, ClaimFlag flag, boolean enabled) {
      ClaimRole role = this.getRole(teamName, roleId);
      if (role == null) {
         return false;
      }
      EnumSet<ClaimFlag> flags = EnumSet.copyOf(role.getFlags());
      if (enabled) {
         flags.add(flag);
      } else {
         flags.remove(flag);
      }
      ClaimRole updated = new ClaimRole(role.getId(), role.getTeamName(), role.getName(), role.getWeight(), flags);
      this.repository.saveRole(updated);
      this.roleCache.computeIfAbsent(teamName.toLowerCase(), ignored -> new HashMap<>()).put(roleId, updated);
      return true;
   }

   public ClaimsConfig.LevelEntry getTeamLevelEntry(ITeam team) {
      long score = LandScoreHelper.calculateLandScore(team);
      return this.config.resolveLevel(score);
   }

   public int getTeamLevel(ITeam team) {
      return this.getTeamLevelEntry(team).level();
   }

   public int getMaxChunks(ITeam team) {
      return this.getTeamLevelEntry(team).maxChunks();
   }

   public int getMaxMembers(ITeam team) {
      return this.getTeamLevelEntry(team).maxMembers();
   }

   public void refreshTeamLevel(ITeam team) {
      int level = this.getTeamLevel(team);
      this.repository.saveLandLevel(team.getName(), level);
   }

   public double getBankBalance(String teamName) {
      return this.repository.getBankBalance(teamName);
   }

   public record ClaimResult(boolean success, String message) {
      public static ClaimResult ok(String message) {
         return new ClaimResult(true, message);
      }

      public static ClaimResult fail(String message) {
         return new ClaimResult(false, message);
      }
   }
}
