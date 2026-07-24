package gg.drak.opendonut.afk;

import gg.drak.opendonut.util.LegacyColors;
import skido.oOo0o0o0KoOK;

public final class AfkMessages {
   private AfkMessages() {
   }

   public static String get(String key, String fallback) {
      return LegacyColors.color(oOo0o0o0KoOK.get("afk-status." + key, fallback));
   }
}
