package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;

public final class ProgressionChatFormatter {
   private static final int REPEAT_STAR_LIMIT = 10;

   private ProgressionChatFormatter() {
   }

   public static String formatStars(int stars) {
      if (stars <= 0) {
         return "";
      }
      if (stars <= REPEAT_STAR_LIMIT) {
         return "★".repeat(stars);
      }
      return "★" + stars;
   }

   public static String getChatPrefix(Player player) {
      if (player == null) {
         return "";
      }

      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.getConfig().getBoolean("progression.chat-stars-enabled", true)) {
         return "";
      }

      ProgressionService service = ProgressionService.getInstance();
      if (service == null) {
         return "";
      }

      int stars = service.getStars(player.getUniqueId());
      if (stars <= 0) {
         return "";
      }

      return LegacyColors.color("#FFD700" + formatStars(stars) + " ");
   }
}
