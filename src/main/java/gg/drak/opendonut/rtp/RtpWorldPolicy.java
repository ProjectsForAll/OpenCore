package gg.drak.opendonut.rtp;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.LegacyColors;
import java.io.File;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import skido.oOo0o0o0KoOK;

/**
 * Per-dimension RTP allow-list. Overworld, nether, and end can be turned off independently.
 */
public final class RtpWorldPolicy {
   public static final String DENIED_MESSAGE_KEY = "rtp.world-disabled";
   public static final String DENIED_MESSAGE_DEFAULT = "&cYou cannot RTP to this world on this server!";

   private RtpWorldPolicy() {
   }

   /**
    * Called from the patched {@code o0Ko0oOK.startRTP}. Returns {@code false} when the
    * destination is disabled (and the player has already been told).
    */
   public static boolean allowOrDeny(Player player, World world) {
      if (isAllowed(world)) {
         return true;
      }
      if (player != null) {
         player.sendMessage(LegacyColors.color(oOo0o0o0KoOK.get(DENIED_MESSAGE_KEY, DENIED_MESSAGE_DEFAULT)));
      }
      return false;
   }

   public static boolean isAllowed(World world) {
      if (world == null) {
         return true;
      }
      return isAllowed(world.getEnvironment());
   }

   public static boolean isAllowed(World.Environment environment) {
      String key = sectionKey(environment);
      if (key == null) {
         return true;
      }
      return featureEnabled(key) && worldFileEnabled(key);
   }

   private static String sectionKey(World.Environment environment) {
      if (environment == null) {
         return null;
      }
      return switch (environment) {
         case NORMAL -> "overworld";
         case NETHER -> "nether";
         case THE_END -> "end";
         default -> null;
      };
   }

   private static boolean featureEnabled(String section) {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return true;
      }
      return plugin.getConfig().getBoolean("features.rtp-" + section + "-enabled", true);
   }

   private static boolean worldFileEnabled(String section) {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return true;
      }
      File file = new File(plugin.getDataFolder(), "donutrtpconfig.yml");
      if (!file.exists()) {
         return true;
      }
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      return yaml.getBoolean(section + ".enabled", true);
   }
}
