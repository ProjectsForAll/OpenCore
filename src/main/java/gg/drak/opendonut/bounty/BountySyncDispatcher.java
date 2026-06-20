package gg.drak.opendonut.bounty;

import java.util.UUID;

/**
 * Cross-server bounty synchronization hook used by {@link BountySyncBridge}.
 */
public interface BountySyncDispatcher {
   void publishBountyChanged(UUID targetUuid, String targetName, double amount, String setterName, double total);

   void publishBountyKill(String killerName, String victimName, double payout);
}
