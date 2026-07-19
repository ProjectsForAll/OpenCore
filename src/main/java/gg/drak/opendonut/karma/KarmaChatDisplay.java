package gg.drak.opendonut.karma;

import org.bukkit.entity.Player;

/**
 * Spoofs auto karma chat as the chosen player so formatting/placeholders follow the
 * normal chat pipeline.
 */
public final class KarmaChatDisplay {
   private KarmaChatDisplay() {
   }

   public static void broadcastFakeChat(Player speaker, String message) {
      if (speaker == null || !speaker.isOnline() || message == null || message.isEmpty()) {
         return;
      }
      // Player#chat spoofs an inbound chat packet from this player (fires chat events as them).
      speaker.chat(message);
   }
}
