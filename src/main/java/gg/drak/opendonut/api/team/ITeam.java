package gg.drak.opendonut.api.team;

import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Read-only team view exposed to external plugins via {@link gg.drak.opendonut.api.OpenDonutAPI}. */
public interface ITeam {
   @NotNull
   String getName();

   @NotNull
   String getDisplayName();

   @NotNull
   String getRawDisplayName();

   @NotNull
   UUID getLeader();

   @NotNull
   Set<UUID> getMembers();

   long getCreatedAt();

   boolean isLeader(@NotNull UUID playerUuid);

   boolean isMember(@NotNull UUID playerUuid);

   int getMemberCount();

   boolean isPvpEnabled();

   boolean hasTeamHome();

   @Nullable
   Location getTeamHome();

   void setTeamHome(@NotNull Location location);

   void removeTeamHome();

   boolean canInvite(@NotNull UUID playerUuid);

   boolean canKick(@NotNull UUID playerUuid);

   boolean canTogglePvP(@NotNull UUID playerUuid);

   boolean canSetHome(@NotNull UUID playerUuid);

   boolean canVisitHome(@NotNull UUID playerUuid);

   boolean isTeamChatEnabled(@NotNull UUID playerUuid);
}
