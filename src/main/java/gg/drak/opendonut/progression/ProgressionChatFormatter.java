package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.LegacyColors;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.entity.Player;

public final class ProgressionChatFormatter {
   private static final int REPEAT_STAR_LIMIT = 10;
   private static final String STAR = "★";

   private ProgressionChatFormatter() {
   }

   public static boolean isChatStarsEnabled() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      return core != null && core.getConfig().getBoolean("progression.chat-stars-enabled", true);
   }

   /**
    * Legacy multi-star glyph string (repeats ★ up to 10, then a single ★).
    */
   public static String formatStars(int stars) {
      if (stars <= 0) {
         return "";
      }
      if (stars <= REPEAT_STAR_LIMIT) {
         return STAR.repeat(stars);
      }
      return STAR;
   }

   /** Always the gold ★ glyph (independent of star count). */
   public static String getStarEmoji(UUID uuid) {
      return LegacyColors.color("#FFD700" + STAR);
   }

   /** Star level number, including {@code 0}. */
   public static String getStarLevel(UUID uuid) {
      return Integer.toString(Math.max(0, getStars(uuid)));
   }

   public static String getStarExp(UUID uuid) {
      ProgressionService service = ProgressionService.getInstance();
      if (service == null || uuid == null) {
         return "0";
      }
      ProgressionPlayerData data = service.load(uuid, null);
      return formatNumber(service.getTotalExperience(data));
   }

   public static String getStarExp(UUID uuid, String expType) {
      if (expType == null || expType.isBlank()) {
         return "0";
      }
      ProgressionStatType type = resolveStatType(expType);
      if (type == null) {
         return null;
      }
      ProgressionService service = ProgressionService.getInstance();
      if (service == null || uuid == null) {
         return "0";
      }
      ProgressionPlayerData data = service.load(uuid, null);
      return formatNumber(data.getStat(type));
   }

   /** Legacy combined prefix used by {@code %stars%}. */
   public static String getChatPrefix(Player player) {
      if (player == null || !isChatStarsEnabled()) {
         return "";
      }
      return getStarEmoji(player.getUniqueId()) + " " + getStarLevel(player.getUniqueId()) + " ";
   }

   private static int getStars(UUID uuid) {
      ProgressionService service = ProgressionService.getInstance();
      if (service == null || uuid == null) {
         return 0;
      }
      return service.getStars(uuid);
   }

   private static ProgressionStatType resolveStatType(String raw) {
      String normalized = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
      for (ProgressionStatType type : ProgressionStatType.values()) {
         if (type.name().equalsIgnoreCase(normalized)
            || type.name().toLowerCase(Locale.ROOT).equals(normalized)) {
            return type;
         }
      }
      return null;
   }

   private static String formatNumber(double value) {
      if (Math.rint(value) == value) {
         return Long.toString((long) value);
      }
      return String.format(Locale.ROOT, "%.2f", value);
   }
}
