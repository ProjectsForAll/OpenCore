package gg.drak.opendonut.api.team;

import java.util.Collection;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Team lookup API for external plugins. */
public interface ITeamManager {
   @Nullable
   ITeam getTeam(@NotNull String teamName);

   @Nullable
   ITeam getTeamByPlayer(@NotNull UUID playerUuid);

   boolean isInTeam(@NotNull UUID playerUuid);

   @NotNull
   Collection<ITeam> getAllTeams();

   int getTeamCount();
}
