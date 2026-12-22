package gg.drak.opencore.teams;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.api.OpenCoreAPI;
import gg.drak.opencore.api.team.ITeam;
import gg.drak.opencore.api.team.ITeamManager;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.settings.Setting;
import gg.drak.opencore.util.StoredLocation;
import gg.drak.opencore.util.Text;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Teams: creation, membership and roles, invites, the team home, friendly fire and team
 * chat. All teams are held in memory (they are few and small) and every change is
 * written behind to the database.
 */
public final class TeamModule implements Module, Listener, ITeamManager {
    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<String, Team> teams = new ConcurrentHashMap<>();
    private final Map<UUID, Team> byMember = new ConcurrentHashMap<>();
    /** Invited player -> keys of the teams that invited them, with the invite's expiry. */
    private final Map<UUID, Map<String, Long>> invites = new ConcurrentHashMap<>();
    private final Set<UUID> chatMode = ConcurrentHashMap.newKeySet();
    private final List<Consumer<UUID>> changeListeners = new CopyOnWriteArrayList<>();
    private String teamTable;
    private String memberTable;

    @Override
    public void enable() {
        Database db = plugin.getDatabase();
        teamTable = db.table("teams");
        memberTable = db.table("team_members");
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + teamTable + " (team_key VARCHAR(32) NOT NULL PRIMARY KEY, "
                        + "name VARCHAR(64) NOT NULL, leader VARCHAR(36) NOT NULL, created BIGINT NOT NULL, "
                        + "pvp INT NOT NULL DEFAULT 0, home VARCHAR(255))",
                "CREATE TABLE IF NOT EXISTS " + memberTable + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                        + "team_key VARCHAR(32) NOT NULL, role VARCHAR(16) NOT NULL, name VARCHAR(16), joined BIGINT NOT NULL)");
        load();
        plugin.registerListener(this);
        OpenCoreAPI.register(this);
        new TeamCommand();
    }

    @Override
    public void disable() {
        OpenCoreAPI.unregister();
    }

    @Override
    public void reloadStoredData() {
        load();
    }

    private void load() {
        teams.clear();
        byMember.clear();
        Database db = plugin.getDatabase();
        db.query("SELECT team_key, name, leader, created, pvp, home FROM " + teamTable, row -> {
            Team team = new Team(row.getString(2), UUID.fromString(row.getString(3)), row.getLong(4),
                    row.getInt(5) != 0, StoredLocation.parse(row.getString(6)));
            return teams.put(row.getString(1), team);
        });
        db.query("SELECT uuid, team_key, role, name FROM " + memberTable, row -> {
            Team team = teams.get(row.getString(2));
            if (team != null) {
                UUID uuid = UUID.fromString(row.getString(1));
                team.putMember(uuid, parseRole(row.getString(3)), row.getString(4));
                byMember.put(uuid, team);
            }
            return null;
        });
    }

    private static Team.Role parseRole(String text) {
        try {
            return Team.Role.valueOf(text);
        } catch (RuntimeException exception) {
            return Team.Role.MEMBER;
        }
    }

    static String key(String name) {
        return Text.strip(name).toLowerCase(Locale.ROOT);
    }

    /** Called with a player's UUID whenever their team (or its membership) changes. */
    public void onChange(Consumer<UUID> listener) {
        changeListeners.add(listener);
    }

    private void changed(Team team) {
        for (UUID member : team.getMembers()) {
            changed(member);
        }
    }

    private void changed(UUID uuid) {
        for (Consumer<UUID> listener : changeListeners) {
            listener.accept(uuid);
        }
    }

    // ---- lookups -----------------------------------------------------------------------

    public Team teamOf(UUID uuid) {
        return byMember.get(uuid);
    }

    public Team byName(String name) {
        return name == null ? null : teams.get(key(name));
    }

    public List<Team> all() {
        List<Team> list = new ArrayList<>(teams.values());
        list.sort((a, b) -> Integer.compare(b.getMemberCount(), a.getMemberCount()));
        return list;
    }

    public boolean sameTeam(UUID a, UUID b) {
        Team team = byMember.get(a);
        return team != null && team.isMember(b);
    }

    public int maxMembers() {
        return Math.max(1, plugin.getConf().integer("teams.max-members", 50));
    }

    // ---- operations --------------------------------------------------------------------

    enum Result { OK, IN_TEAM, NAME_TAKEN, BAD_NAME, NOT_INVITED, FULL, NOT_IN_TEAM }

    Result create(Player leader, String name) {
        if (byMember.containsKey(leader.getUniqueId())) {
            return Result.IN_TEAM;
        }
        String plain = Text.strip(name);
        int min = plugin.getConf().integer("teams.name-min-length", 3);
        int max = plugin.getConf().integer("teams.name-max-length", 16);
        if (plain.length() < min || plain.length() > max || !plain.matches("[A-Za-z0-9_]+")) {
            return Result.BAD_NAME;
        }
        if (teams.containsKey(key(name))) {
            return Result.NAME_TAKEN;
        }
        long now = System.currentTimeMillis();
        Team team = new Team(name, leader.getUniqueId(), now, false, null);
        teams.put(team.getKey(), team);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "INSERT INTO " + teamTable + " (team_key, name, leader, created, pvp, home) VALUES (?, ?, ?, ?, 0, NULL)",
                team.getKey(), name, leader.getUniqueId(), now));
        addMember(team, leader.getUniqueId(), leader.getName(), Team.Role.LEADER);
        return Result.OK;
    }

    void disband(Team team) {
        teams.remove(team.getKey());
        for (UUID member : List.copyOf(team.getMembers())) {
            byMember.remove(member);
            chatMode.remove(member);
            changed(member);
        }
        invites.values().forEach(map -> map.remove(team.getKey()));
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + memberTable + " WHERE team_key = ?", team.getKey());
            plugin.getDatabase().update("DELETE FROM " + teamTable + " WHERE team_key = ?", team.getKey());
        });
    }

    void invite(Team team, UUID target) {
        long expiry = System.currentTimeMillis() + plugin.getConf().integer("teams.invite-timeout-seconds", 120) * 1000L;
        invites.computeIfAbsent(target, ignored -> new ConcurrentHashMap<>()).put(team.getKey(), expiry);
    }

    List<Team> invitesFor(UUID uuid) {
        Map<String, Long> map = invites.get(uuid);
        List<Team> out = new ArrayList<>();
        if (map == null) {
            return out;
        }
        long now = System.currentTimeMillis();
        map.entrySet().removeIf(entry -> entry.getValue() < now || !teams.containsKey(entry.getKey()));
        for (String key : map.keySet()) {
            out.add(teams.get(key));
        }
        return out;
    }

    Result join(Player player, Team team) {
        if (byMember.containsKey(player.getUniqueId())) {
            return Result.IN_TEAM;
        }
        if (!invitesFor(player.getUniqueId()).contains(team)) {
            return Result.NOT_INVITED;
        }
        if (team.getMemberCount() >= maxMembers()) {
            return Result.FULL;
        }
        invites.get(player.getUniqueId()).remove(team.getKey());
        addMember(team, player.getUniqueId(), player.getName(), Team.Role.MEMBER);
        return Result.OK;
    }

    void deny(UUID player, Team team) {
        Map<String, Long> map = invites.get(player);
        if (map != null) {
            map.remove(team.getKey());
        }
    }

    private void addMember(Team team, UUID uuid, String name, Team.Role role) {
        team.putMember(uuid, role, name);
        byMember.put(uuid, team);
        long now = System.currentTimeMillis();
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(memberTable, new String[]{"uuid"}, new String[]{"team_key", "role", "name", "joined"}),
                uuid, team.getKey(), role.name(), name, now));
        changed(team);
    }

    /** Removes a member (leave or kick). A leaving leader disbands the team. */
    void removeMember(Team team, UUID uuid) {
        if (team.isLeader(uuid)) {
            disband(team);
            return;
        }
        team.removeMember(uuid);
        byMember.remove(uuid);
        chatMode.remove(uuid);
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + memberTable + " WHERE uuid = ?", uuid));
        changed(uuid);
        changed(team);
    }

    void setRole(Team team, UUID uuid, Team.Role role) {
        team.putMember(uuid, role, null);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "UPDATE " + memberTable + " SET role = ? WHERE uuid = ?", role.name(), uuid));
    }

    void transfer(Team team, UUID newLeader) {
        UUID old = team.getLeader();
        setRole(team, old, Team.Role.MANAGER);
        setRole(team, newLeader, Team.Role.LEADER);
        team.setLeader(newLeader);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "UPDATE " + teamTable + " SET leader = ? WHERE team_key = ?", newLeader, team.getKey()));
    }

    void setPvp(Team team, boolean pvp) {
        team.setPvp(pvp);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "UPDATE " + teamTable + " SET pvp = ? WHERE team_key = ?", pvp, team.getKey()));
    }

    void setHome(Team team, Location location) {
        StoredLocation home = location == null ? null : StoredLocation.of(location);
        team.setHome(home);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "UPDATE " + teamTable + " SET home = ? WHERE team_key = ?", home == null ? null : home.serialize(), team.getKey()));
    }

    /**
     * Changes how the name is written (colour codes, capitals) but never the name itself.
     * MiniMessage tags are refused: a team name is shown to other players, and a tag such
     * as a click action must not ride along with it.
     */
    boolean rename(Team team, String name) {
        if (name.indexOf('<') >= 0 || name.indexOf('>') >= 0 || !key(name).equals(team.getKey())) {
            return false;
        }
        team.setName(name);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "UPDATE " + teamTable + " SET name = ? WHERE team_key = ?", name, team.getKey()));
        changed(team);
        return true;
    }

    /** Removes a player from their team (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        Team team = byMember.get(uuid);
        if (team != null) {
            removeMember(team, uuid);
        }
    }

    // ---- team chat ---------------------------------------------------------------------

    public boolean isChatMode(UUID uuid) {
        return chatMode.contains(uuid);
    }

    boolean toggleChatMode(UUID uuid) {
        if (!chatMode.remove(uuid)) {
            chatMode.add(uuid);
            return true;
        }
        return false;
    }

    /** Sends {@code message} to the sender's online teammates who have team chat on. */
    public void teamChat(Player sender, String message) {
        Team team = byMember.get(sender.getUniqueId());
        if (team == null) {
            plugin.getMessages().send(sender, "teams.not-in-team");
            return;
        }
        net.kyori.adventure.text.Component line = Text.splice(plugin.getMessages().raw("teams.chat-format",
                "team", team.getRawDisplayName(), "player", sender.getName()), "%message%",
                net.kyori.adventure.text.Component.text(message));
        for (UUID member : team.getMembers()) {
            Player online = Bukkit.getPlayer(member);
            if (online != null && (online.equals(sender) || plugin.getPlayerSettings().is(online, Setting.TEAM_CHAT))) {
                Text.send(online, line);
            }
        }
        // BOU's console logger expands colour codes and %newline%, so player text goes in as plain text.
        String plain = Text.strip(message).replace("%newline%", "");
        plugin.logInfo("[Team " + team.getName() + "] " + sender.getName() + ": " + plain);
    }

    // ---- events ------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFriendlyFire(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !plugin.getConf().feature("teams")) {
            return;
        }
        Player attacker = attacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        Team team = byMember.get(attacker.getUniqueId());
        if (team != null && team.isMember(victim.getUniqueId()) && !team.isPvpEnabled()
                && !isPvpWorld(victim.getWorld())) {
            event.setCancelled(true);
        }
    }

    /**
     * Whether teammates can always fight in {@code world}, whatever their team's PVP setting.
     * Configs without {@code teams.pvp-worlds} use OpenDuels' default arena world.
     */
    private boolean isPvpWorld(World world) {
        List<String> worlds = plugin.getConf().yaml().isList("teams.pvp-worlds")
                ? plugin.getConf().yaml().getStringList("teams.pvp-worlds") : List.of("openduels_arenas");
        return worlds.stream().anyMatch(name -> name.trim().equalsIgnoreCase(world.getName()));
    }

    private static Player attacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        chatMode.remove(event.getPlayer().getUniqueId());
    }

    // ---- ITeamManager ------------------------------------------------------------------

    @Override
    public ITeam getTeam(@NotNull String teamName) {
        return byName(teamName);
    }

    @Override
    public ITeam getTeamByPlayer(@NotNull UUID playerUuid) {
        return teamOf(playerUuid);
    }

    @Override
    public boolean isInTeam(@NotNull UUID playerUuid) {
        return byMember.containsKey(playerUuid);
    }

    @Override
    public @NotNull Collection<ITeam> getAllTeams() {
        return List.copyOf(teams.values());
    }

    @Override
    public int getTeamCount() {
        return teams.size();
    }
}
