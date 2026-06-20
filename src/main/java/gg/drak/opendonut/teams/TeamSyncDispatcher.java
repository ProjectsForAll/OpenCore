package gg.drak.opendonut.teams;

import java.util.UUID;
import org.bukkit.entity.Player;

/**
 * Cross-server team synchronization hook used by {@link TeamSyncBridge}.
 */
public interface TeamSyncDispatcher {
   boolean dispatchCrossServerInvite(Player inviter, String targetName, String teamName);

   void publishTeamChanged(String teamName, UUID actorUuid, boolean disbanded);
}
