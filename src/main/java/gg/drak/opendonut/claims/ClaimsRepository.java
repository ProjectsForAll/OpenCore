package gg.drak.opendonut.claims;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class ClaimsRepository {
   public ClaimsRepository() {
      this.createTables();
   }

   private void createTables() {
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_claims ("
            + "world VARCHAR(64) NOT NULL,"
            + "chunk_x INT NOT NULL,"
            + "chunk_z INT NOT NULL,"
            + "team_name VARCHAR(64) NOT NULL,"
            + "PRIMARY KEY (world, chunk_x, chunk_z)"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_claim_roles ("
            + "team_name VARCHAR(64) NOT NULL,"
            + "role_id VARCHAR(32) NOT NULL,"
            + "role_name VARCHAR(64) NOT NULL,"
            + "weight INT NOT NULL,"
            + "PRIMARY KEY (team_name, role_id)"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_claim_role_flags ("
            + "team_name VARCHAR(64) NOT NULL,"
            + "role_id VARCHAR(32) NOT NULL,"
            + "flag VARCHAR(32) NOT NULL,"
            + "PRIMARY KEY (team_name, role_id, flag)"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_claim_members ("
            + "team_name VARCHAR(64) NOT NULL,"
            + "uuid VARCHAR(36) NOT NULL,"
            + "role_id VARCHAR(32) NOT NULL,"
            + "PRIMARY KEY (team_name, uuid)"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_claim_bank ("
            + "team_name VARCHAR(64) PRIMARY KEY,"
            + "balance DOUBLE NOT NULL DEFAULT 0"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_land_levels ("
            + "team_name VARCHAR(64) PRIMARY KEY,"
            + "level INT NOT NULL DEFAULT 1"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_nations ("
            + "name VARCHAR(64) PRIMARY KEY,"
            + "capital_team VARCHAR(64) NOT NULL,"
            + "leader_uuid VARCHAR(36) NOT NULL"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_nation_members ("
            + "nation VARCHAR(64) NOT NULL,"
            + "team_name VARCHAR(64) NOT NULL,"
            + "PRIMARY KEY (nation, team_name)"
            + ")"
      );
      if (o0KoOo0o0K.isMySql()) {
         this.execute(
            "CREATE TABLE IF NOT EXISTS donut_wars ("
               + "id INT PRIMARY KEY AUTO_INCREMENT,"
               + "attacker VARCHAR(64) NOT NULL,"
               + "defender VARCHAR(64) NOT NULL,"
               + "active TINYINT NOT NULL DEFAULT 1,"
               + "started_at BIGINT NOT NULL"
               + ")"
         );
      } else {
         this.execute(
            "CREATE TABLE IF NOT EXISTS donut_wars ("
               + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
               + "attacker VARCHAR(64) NOT NULL,"
               + "defender VARCHAR(64) NOT NULL,"
               + "active INTEGER NOT NULL DEFAULT 1,"
               + "started_at BIGINT NOT NULL"
               + ")"
         );
      }
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_rentals ("
            + "world VARCHAR(64) NOT NULL,"
            + "minx INT NOT NULL,"
            + "miny INT NOT NULL,"
            + "minz INT NOT NULL,"
            + "maxx INT NOT NULL,"
            + "maxy INT NOT NULL,"
            + "maxz INT NOT NULL,"
            + "team_name VARCHAR(64) NOT NULL,"
            + "renter_uuid VARCHAR(36),"
            + "price DOUBLE NOT NULL DEFAULT 0,"
            + "expires_at BIGINT NOT NULL,"
            + "PRIMARY KEY (world, minx, miny, minz, maxx, maxy, maxz)"
            + ")"
      );
   }

   private void execute(String sql) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         Statement statement = connection.createStatement()
      ) {
         statement.executeUpdate(sql);
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe("[Claims] Failed DDL: " + exception.getMessage());
      }
   }

   public Map<String, ClaimChunk> loadAllClaims() {
      Map<String, ClaimChunk> claims = new HashMap<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT world, chunk_x, chunk_z, team_name FROM donut_claims"
         );
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            ClaimChunk chunk = new ClaimChunk(
               result.getString("world"),
               result.getInt("chunk_x"),
               result.getInt("chunk_z"),
               result.getString("team_name")
            );
            claims.put(chunk.key(), chunk);
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load claims: " + exception.getMessage());
      }
      return claims;
   }

   public boolean insertClaim(ClaimChunk chunk) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_claims (world, chunk_x, chunk_z, team_name) VALUES (?, ?, ?, ?)"
         )
      ) {
         statement.setString(1, chunk.getWorld());
         statement.setInt(2, chunk.getX());
         statement.setInt(3, chunk.getZ());
         statement.setString(4, chunk.getTeamName());
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to insert claim: " + exception.getMessage());
         return false;
      }
   }

   public boolean deleteClaim(String world, int x, int z) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "DELETE FROM donut_claims WHERE world = ? AND chunk_x = ? AND chunk_z = ?"
         )
      ) {
         statement.setString(1, world);
         statement.setInt(2, x);
         statement.setInt(3, z);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to delete claim: " + exception.getMessage());
         return false;
      }
   }

   public int countTeamClaims(String teamName) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT COUNT(*) FROM donut_claims WHERE team_name = ?"
         )
      ) {
         statement.setString(1, teamName);
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return result.getInt(1);
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to count claims: " + exception.getMessage());
      }
      return 0;
   }

   public void saveRole(ClaimRole role) {
      String upsert = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_claim_roles (team_name, role_id, role_name, weight) VALUES (?, ?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), weight = VALUES(weight)"
         : "INSERT INTO donut_claim_roles (team_name, role_id, role_name, weight) VALUES (?, ?, ?, ?)"
            + " ON CONFLICT(team_name, role_id) DO UPDATE SET role_name = excluded.role_name, weight = excluded.weight";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(upsert)
      ) {
         statement.setString(1, role.getTeamName());
         statement.setString(2, role.getId());
         statement.setString(3, role.getName());
         statement.setInt(4, role.getWeight());
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to save role: " + exception.getMessage());
      }

      this.deleteRoleFlags(role.getTeamName(), role.getId());
      for (ClaimFlag flag : role.getFlags()) {
         this.insertRoleFlag(role.getTeamName(), role.getId(), flag);
      }
   }

   private void deleteRoleFlags(String teamName, String roleId) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "DELETE FROM donut_claim_role_flags WHERE team_name = ? AND role_id = ?"
         )
      ) {
         statement.setString(1, teamName);
         statement.setString(2, roleId);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to delete role flags: " + exception.getMessage());
      }
   }

   private void insertRoleFlag(String teamName, String roleId, ClaimFlag flag) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_claim_role_flags (team_name, role_id, flag) VALUES (?, ?, ?)"
         )
      ) {
         statement.setString(1, teamName);
         statement.setString(2, roleId);
         statement.setString(3, flag.name());
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to insert role flag: " + exception.getMessage());
      }
   }

   public void deleteRole(String teamName, String roleId) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "DELETE FROM donut_claim_roles WHERE team_name = ? AND role_id = ?"
         )
      ) {
         statement.setString(1, teamName);
         statement.setString(2, roleId);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to delete role: " + exception.getMessage());
      }
      this.deleteRoleFlags(teamName, roleId);
   }

   public Map<String, ClaimRole> loadTeamRoles(String teamName) {
      Map<String, ClaimRole> roles = new HashMap<>();
      Map<String, EnumSet<ClaimFlag>> flagsByRole = new HashMap<>();

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT role_id, role_name, weight FROM donut_claim_roles WHERE team_name = ?"
         )
      ) {
         statement.setString(1, teamName);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               String roleId = result.getString("role_id");
               roles.put(
                  roleId,
                  new ClaimRole(
                     roleId,
                     teamName,
                     result.getString("role_name"),
                     result.getInt("weight"),
                     EnumSet.noneOf(ClaimFlag.class)
                  )
               );
               flagsByRole.put(roleId, EnumSet.noneOf(ClaimFlag.class));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load roles: " + exception.getMessage());
      }

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT role_id, flag FROM donut_claim_role_flags WHERE team_name = ?"
         )
      ) {
         statement.setString(1, teamName);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               ClaimFlag flag = ClaimFlag.parse(result.getString("flag"));
               if (flag != null) {
                  flagsByRole.computeIfAbsent(result.getString("role_id"), ignored -> EnumSet.noneOf(ClaimFlag.class)).add(flag);
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load role flags: " + exception.getMessage());
      }

      Map<String, ClaimRole> resolved = new HashMap<>();
      for (Map.Entry<String, ClaimRole> entry : roles.entrySet()) {
         ClaimRole base = entry.getValue();
         resolved.put(
            entry.getKey(),
            new ClaimRole(base.getId(), base.getTeamName(), base.getName(), base.getWeight(), flagsByRole.getOrDefault(entry.getKey(), EnumSet.noneOf(ClaimFlag.class)))
         );
      }
      return resolved;
   }

   public void setMemberRole(String teamName, UUID uuid, String roleId) {
      String upsert = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_claim_members (team_name, uuid, role_id) VALUES (?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE role_id = VALUES(role_id)"
         : "INSERT INTO donut_claim_members (team_name, uuid, role_id) VALUES (?, ?, ?)"
            + " ON CONFLICT(team_name, uuid) DO UPDATE SET role_id = excluded.role_id";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(upsert)
      ) {
         statement.setString(1, teamName);
         statement.setString(2, uuid.toString());
         statement.setString(3, roleId);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to set member role: " + exception.getMessage());
      }
   }

   public Optional<String> getMemberRoleId(String teamName, UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT role_id FROM donut_claim_members WHERE team_name = ? AND uuid = ?"
         )
      ) {
         statement.setString(1, teamName);
         statement.setString(2, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return Optional.of(result.getString("role_id"));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load member role: " + exception.getMessage());
      }
      return Optional.empty();
   }

   public double getBankBalance(String teamName) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT balance FROM donut_claim_bank WHERE team_name = ?"
         )
      ) {
         statement.setString(1, teamName);
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return result.getDouble("balance");
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load bank: " + exception.getMessage());
      }
      return 0.0;
   }

   public void setBankBalance(String teamName, double balance) {
      String upsert = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_claim_bank (team_name, balance) VALUES (?, ?) ON DUPLICATE KEY UPDATE balance = VALUES(balance)"
         : "INSERT INTO donut_claim_bank (team_name, balance) VALUES (?, ?) ON CONFLICT(team_name) DO UPDATE SET balance = excluded.balance";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(upsert)
      ) {
         statement.setString(1, teamName);
         statement.setDouble(2, balance);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to save bank: " + exception.getMessage());
      }
   }

   public int getStoredLandLevel(String teamName) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT level FROM donut_land_levels WHERE team_name = ?"
         )
      ) {
         statement.setString(1, teamName);
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return result.getInt("level");
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load land level: " + exception.getMessage());
      }
      return 1;
   }

   public void saveLandLevel(String teamName, int level) {
      String upsert = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_land_levels (team_name, level) VALUES (?, ?) ON DUPLICATE KEY UPDATE level = VALUES(level)"
         : "INSERT INTO donut_land_levels (team_name, level) VALUES (?, ?) ON CONFLICT(team_name) DO UPDATE SET level = excluded.level";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(upsert)
      ) {
         statement.setString(1, teamName);
         statement.setInt(2, level);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to save land level: " + exception.getMessage());
      }
   }

   public boolean createNation(String name, String capitalTeam, UUID leader) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_nations (name, capital_team, leader_uuid) VALUES (?, ?, ?)"
         )
      ) {
         statement.setString(1, name);
         statement.setString(2, capitalTeam);
         statement.setString(3, leader.toString());
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to create nation: " + exception.getMessage());
         return false;
      }
   }

   public void addNationMember(String nation, String teamName) {
      String upsert = o0KoOo0o0K.isMySql()
         ? "INSERT IGNORE INTO donut_nation_members (nation, team_name) VALUES (?, ?)"
         : "INSERT OR IGNORE INTO donut_nation_members (nation, team_name) VALUES (?, ?)";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(upsert)
      ) {
         statement.setString(1, nation);
         statement.setString(2, teamName);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to add nation member: " + exception.getMessage());
      }
   }

   public void removeNationMember(String nation, String teamName) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "DELETE FROM donut_nation_members WHERE nation = ? AND team_name = ?"
         )
      ) {
         statement.setString(1, nation);
         statement.setString(2, teamName);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to remove nation member: " + exception.getMessage());
      }
   }

   public List<NationRecord> loadNations() {
      List<NationRecord> nations = new ArrayList<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT name, capital_team, leader_uuid FROM donut_nations"
         );
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            nations.add(
               new NationRecord(
                  result.getString("name"),
                  result.getString("capital_team"),
                  UUID.fromString(result.getString("leader_uuid"))
               )
            );
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load nations: " + exception.getMessage());
      }
      return nations;
   }

   public List<String> loadNationTeams(String nation) {
      List<String> teams = new ArrayList<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT team_name FROM donut_nation_members WHERE nation = ?"
         )
      ) {
         statement.setString(1, nation);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               teams.add(result.getString("team_name"));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load nation teams: " + exception.getMessage());
      }
      return teams;
   }

   public Optional<NationRecord> findNationByTeam(String teamName) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT n.name, n.capital_team, n.leader_uuid FROM donut_nations n"
               + " JOIN donut_nation_members m ON m.nation = n.name WHERE m.team_name = ?"
         )
      ) {
         statement.setString(1, teamName);
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return Optional.of(
                  new NationRecord(
                     result.getString("name"),
                     result.getString("capital_team"),
                     UUID.fromString(result.getString("leader_uuid"))
                  )
               );
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to find nation: " + exception.getMessage());
      }
      return Optional.empty();
   }

   public int insertWar(String attacker, String defender, long startedAt) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_wars (attacker, defender, active, started_at) VALUES (?, ?, 1, ?)",
            Statement.RETURN_GENERATED_KEYS
         )
      ) {
         statement.setString(1, attacker);
         statement.setString(2, defender);
         statement.setLong(3, startedAt);
         statement.executeUpdate();
         try (ResultSet keys = statement.getGeneratedKeys()) {
            if (keys.next()) {
               return keys.getInt(1);
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to insert war: " + exception.getMessage());
      }
      return -1;
   }

   public void setWarActive(int warId, boolean active) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "UPDATE donut_wars SET active = ? WHERE id = ?"
         )
      ) {
         statement.setInt(1, active ? 1 : 0);
         statement.setInt(2, warId);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to update war: " + exception.getMessage());
      }
   }

   public List<WarRecord> loadWars(boolean activeOnly) {
      List<WarRecord> wars = new ArrayList<>();
      String sql = activeOnly
         ? "SELECT id, attacker, defender, active, started_at FROM donut_wars WHERE active = 1"
         : "SELECT id, attacker, defender, active, started_at FROM donut_wars";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql);
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            wars.add(
               new WarRecord(
                  result.getInt("id"),
                  result.getString("attacker"),
                  result.getString("defender"),
                  result.getInt("active") == 1,
                  result.getLong("started_at")
               )
            );
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load wars: " + exception.getMessage());
      }
      return wars;
   }

   public Optional<WarRecord> findWar(int id) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT id, attacker, defender, active, started_at FROM donut_wars WHERE id = ?"
         )
      ) {
         statement.setInt(1, id);
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return Optional.of(
                  new WarRecord(
                     result.getInt("id"),
                     result.getString("attacker"),
                     result.getString("defender"),
                     result.getInt("active") == 1,
                     result.getLong("started_at")
                  )
               );
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to find war: " + exception.getMessage());
      }
      return Optional.empty();
   }

   public boolean insertRental(RentalRecord rental) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_rentals (world, minx, miny, minz, maxx, maxy, maxz, team_name, renter_uuid, price, expires_at)"
               + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
         )
      ) {
         statement.setString(1, rental.world());
         statement.setInt(2, rental.minX());
         statement.setInt(3, rental.minY());
         statement.setInt(4, rental.minZ());
         statement.setInt(5, rental.maxX());
         statement.setInt(6, rental.maxY());
         statement.setInt(7, rental.maxZ());
         statement.setString(8, rental.teamName());
         statement.setString(9, rental.renterUuid() == null ? null : rental.renterUuid().toString());
         statement.setDouble(10, rental.price());
         statement.setLong(11, rental.expiresAt());
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to insert rental: " + exception.getMessage());
         return false;
      }
   }

   public List<RentalRecord> loadRentalsForTeam(String teamName) {
      List<RentalRecord> rentals = new ArrayList<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT world, minx, miny, minz, maxx, maxy, maxz, team_name, renter_uuid, price, expires_at"
               + " FROM donut_rentals WHERE team_name = ?"
         )
      ) {
         statement.setString(1, teamName);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               String renterRaw = result.getString("renter_uuid");
               rentals.add(
                  new RentalRecord(
                     result.getString("world"),
                     result.getInt("minx"),
                     result.getInt("miny"),
                     result.getInt("minz"),
                     result.getInt("maxx"),
                     result.getInt("maxy"),
                     result.getInt("maxz"),
                     result.getString("team_name"),
                     renterRaw == null ? null : UUID.fromString(renterRaw),
                     result.getDouble("price"),
                     result.getLong("expires_at")
                  )
               );
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Claims] Failed to load rentals: " + exception.getMessage());
      }
      return rentals;
   }

   public record NationRecord(String name, String capitalTeam, UUID leaderUuid) {
   }

   public record WarRecord(int id, String attacker, String defender, boolean active, long startedAt) {
   }

   public record RentalRecord(
      String world,
      int minX,
      int minY,
      int minZ,
      int maxX,
      int maxY,
      int maxZ,
      String teamName,
      UUID renterUuid,
      double price,
      long expiresAt
   ) {
   }
}
