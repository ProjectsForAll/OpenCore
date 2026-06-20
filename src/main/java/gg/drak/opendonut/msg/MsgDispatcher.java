package gg.drak.opendonut.msg;

import org.bukkit.entity.Player;

/**
 * Cross-server hook for private messages when the target is not on this server.
 */
public interface MsgDispatcher {
   boolean dispatchCrossServer(Player sender, String targetName, String message);
}
