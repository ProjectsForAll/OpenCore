package gg.drak.opendonut.teams;

import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.util.StoredLocation;
import gg.drak.opendonut.util.Text;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** A team and its members. Changes go through {@link TeamModule}, which persists them. */
public final class Team implements ITeam {
    public enum Role {
        LEADER,
        MANAGER,
        MEMBER;

        public boolean atLeast(Role other) {
            return ordinal() <= other.ordinal();
        }
    }

    private final String key;
    private String name;
    private UUID leader;
    private final long createdAt;
    private boolean pvp;
    private StoredLocation home;
    private final Map<UUID, Role> members = new ConcurrentHashMap<>();
    private final Map<UUID, String> memberNames = new ConcurrentHashMap<>();
    private TeamModule module;

    Team(String name, UUID leader, long createdAt, boolean pvp, StoredLocation home) {
        this.key = TeamModule.key(name);
        this.name = name;
        this.leader = leader;
        this.createdAt = createdAt;
        this.pvp = pvp;
        this.home = home;
    }

    void attach(TeamModule module) {
        this.module = module;
    }

    public String key() {
        return key;
    }

    void name(String name) {
        this.name = name;
    }

    void leader(UUID leader) {
        this.leader = leader;
    }

    void pvp(boolean pvp) {
        this.pvp = pvp;
    }

    StoredLocation home() {
        return home;
    }

    void home(StoredLocation home) {
        this.home = home;
    }

    void putMember(UUID uuid, Role role, String playerName) {
        members.put(uuid, role);
        if (playerName != null) {
            memberNames.put(uuid, playerName);
        }
    }

    void removeMember(UUID uuid) {
        members.remove(uuid);
        memberNames.remove(uuid);
    }

    public Role role(UUID uuid) {
        return members.get(uuid);
    }

    public String memberName(UUID uuid) {
        return memberNames.getOrDefault(uuid, uuid.toString().substring(0, 8));
    }

    /** Members in leader, manager, member order. */
    public Map<UUID, Role> membersByRole() {
        Map<UUID, Role> ordered = new LinkedHashMap<>();
        for (Role role : Role.values()) {
            members.forEach((uuid, memberRole) -> {
                if (memberRole == role) {
                    ordered.put(uuid, memberRole);
                }
            });
        }
        return ordered;
    }

    // ---- ITeam -------------------------------------------------------------------------

    @Override
    public @NotNull String getName() {
        return Text.strip(name);
    }

    @Override
    public @NotNull String getDisplayName() {
        return Text.legacy(name);
    }

    @Override
    public @NotNull String getRawDisplayName() {
        return name;
    }

    @Override
    public @NotNull UUID getLeader() {
        return leader;
    }

    @Override
    public @NotNull Set<UUID> getMembers() {
        return Collections.unmodifiableSet(members.keySet());
    }

    @Override
    public long getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean isLeader(@NotNull UUID playerUuid) {
        return leader.equals(playerUuid);
    }

    @Override
    public boolean isMember(@NotNull UUID playerUuid) {
        return members.containsKey(playerUuid);
    }

    @Override
    public int getMemberCount() {
        return members.size();
    }

    @Override
    public boolean isPvpEnabled() {
        return pvp;
    }

    @Override
    public boolean hasTeamHome() {
        return home != null;
    }

    @Override
    public @Nullable Location getTeamHome() {
        return home == null ? null : home.toLocation();
    }

    @Override
    public void setTeamHome(@NotNull Location location) {
        if (module != null) {
            module.setHome(this, location);
        }
    }

    @Override
    public void removeTeamHome() {
        if (module != null) {
            module.setHome(this, null);
        }
    }

    private boolean manager(UUID uuid) {
        Role role = members.get(uuid);
        return role != null && role.atLeast(Role.MANAGER);
    }

    @Override
    public boolean canInvite(@NotNull UUID playerUuid) {
        return manager(playerUuid);
    }

    @Override
    public boolean canKick(@NotNull UUID playerUuid) {
        return manager(playerUuid);
    }

    @Override
    public boolean canTogglePvP(@NotNull UUID playerUuid) {
        return manager(playerUuid);
    }

    @Override
    public boolean canSetHome(@NotNull UUID playerUuid) {
        return manager(playerUuid);
    }

    @Override
    public boolean canVisitHome(@NotNull UUID playerUuid) {
        return isMember(playerUuid);
    }

    @Override
    public boolean isTeamChatEnabled(@NotNull UUID playerUuid) {
        return module != null && module.isChatMode(playerUuid);
    }
}
