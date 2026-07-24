package gg.drak.opendonut.combat;

import org.bukkit.entity.Player;
import skido.oOoOo0o0oOK;

/**
 * Thin facade over the legacy combat-tag manager ({@code skido.oOoOo0o0oOK}).
 */
public final class CombatTags {
   private CombatTags() {
   }

   public static boolean isInCombat(Player player) {
      if (player == null) {
         return false;
      }
      oOoOo0o0oOK manager = oOoOo0o0oOK.getInstance();
      return manager != null && manager.isInCombat(player);
   }

   public static int getSecondsLeft(Player player) {
      if (player == null) {
         return 0;
      }
      oOoOo0o0oOK manager = oOoOo0o0oOK.getInstance();
      if (manager == null) {
         return 0;
      }
      return Math.max(0, manager.getCombatTimeLeft(player));
   }
}
