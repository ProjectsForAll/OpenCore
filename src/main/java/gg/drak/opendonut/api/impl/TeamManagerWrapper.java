package gg.drak.opendonut.api.impl;

import java.util.Collection;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.api.team.ITeamManager;
import skido.KKKoOoOoOK;
import skido.o0o0KoOKoOK;

/** Adapts the internal team manager to the public {@link ITeamManager} API. */
public class TeamManagerWrapper implements ITeamManager {
   private final KKKoOoOoOK teamManager;

   public TeamManagerWrapper(@NotNull KKKoOoOoOK teamManager) {
      this.teamManager = teamManager;
   }

   @Nullable
   @Override
   public ITeam getTeam(@NotNull String teamName) {
      o0o0KoOKoOK team = this.teamManager.getTeam(teamName);
      return team != null ? new TeamWrapper(team) : null;
   }

   @Nullable
   @Override
   public ITeam getTeamByPlayer(@NotNull UUID playerUuid) {
      o0o0KoOKoOK team = this.teamManager.getTeamByPlayer(playerUuid);
      return team != null ? new TeamWrapper(team) : null;
   }

   @Override
   public boolean isInTeam(@NotNull UUID playerUuid) {
      return this.teamManager.isInTeam(playerUuid);
   }

   @NotNull
   @Override
   public Collection<ITeam> getAllTeams() {
      return this.teamManager.getAllTeamsInternal().stream()
         .map(TeamWrapper::new)
         .collect(Collectors.toUnmodifiableList());
   }

   @Override
   public int getTeamCount() {
      return this.teamManager.getAllTeamsInternal().size();
   }
}
