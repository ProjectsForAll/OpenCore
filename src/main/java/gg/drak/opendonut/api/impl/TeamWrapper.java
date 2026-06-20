package gg.drak.opendonut.api.impl;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import gg.drak.opendonut.api.team.ITeam;
import skido.o0o0KoOKoOK;

/** Adapts the internal team model to the public {@link ITeam} API. */
public class TeamWrapper implements ITeam {
   private final o0o0KoOKoOK team;

   public TeamWrapper(@NotNull o0o0KoOKoOK team) {
      this.team = team;
   }

   @NotNull
   @Override
   public String getName() {
      return this.team.getName();
   }

   @NotNull
   @Override
   public String getDisplayName() {
      return this.team.getDisplayName();
   }

   @NotNull
   @Override
   public String getRawDisplayName() {
      return this.team.getRawDisplayName();
   }

   @NotNull
   @Override
   public UUID getLeader() {
      return this.team.getLeader();
   }

   @NotNull
   @Override
   public Set<UUID> getMembers() {
      return Collections.unmodifiableSet(this.team.getMembers());
   }

   @Override
   public long getCreatedAt() {
      return this.team.getCreatedAt();
   }

   @Override
   public boolean isLeader(@NotNull UUID playerUuid) {
      return this.team.isLeader(playerUuid);
   }

   @Override
   public boolean isMember(@NotNull UUID playerUuid) {
      return this.team.isMember(playerUuid);
   }

   @Override
   public int getMemberCount() {
      return this.team.getMembers().size();
   }

   @Override
   public boolean isPvpEnabled() {
      return this.team.isPvpEnabled();
   }

   @Override
   public boolean hasTeamHome() {
      return this.team.hasTeamHome();
   }

   @Nullable
   @Override
   public Location getTeamHome() {
      return this.team.getTeamHome();
   }

   @Override
   public void setTeamHome(@NotNull Location location) {
      this.team.setTeamHome(location);
   }

   @Override
   public void removeTeamHome() {
      this.team.setTeamHome(null);
   }

   @Override
   public boolean canInvite(@NotNull UUID playerUuid) {
      return this.team.canInvite(playerUuid);
   }

   @Override
   public boolean canKick(@NotNull UUID playerUuid) {
      return this.team.canKick(playerUuid);
   }

   @Override
   public boolean canTogglePvP(@NotNull UUID playerUuid) {
      return this.team.canTogglePvP(playerUuid);
   }

   @Override
   public boolean canSetHome(@NotNull UUID playerUuid) {
      return this.team.canSetHome(playerUuid);
   }

   @Override
   public boolean canVisitHome(@NotNull UUID playerUuid) {
      return this.team.canVisitHome(playerUuid);
   }

   @Override
   public boolean isTeamChatEnabled(@NotNull UUID playerUuid) {
      return this.team.isTeamChatEnabled(playerUuid);
   }
}
