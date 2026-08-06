package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/**
 * Records chat-message progression from both the listener and the custom chat formatter
 * (which cancels {@code AsyncPlayerChatEvent} after rebroadcasting).
 */
public final class ProgressionChatTracker {
   private static final long DEBOUNCE_MS = 50L;
   private static final Map<UUID, Long> RECENT = new ConcurrentHashMap<>();

   private ProgressionChatTracker() {
   }

   public static void record(Player player) {
      if (player == null) {
         return;
      }
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.progression-enabled")) {
         return;
      }
      ProgressionService service = ProgressionService.getInstance();
      if (service == null) {
         return;
      }

      long now = System.currentTimeMillis();
      Long previous = RECENT.put(player.getUniqueId(), now);
      if (previous != null && now - previous < DEBOUNCE_MS) {
         return;
      }

      service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.CHAT_MESSAGES, 1.0D);
   }
}
