package gg.drak.opendonut.credits;

import gg.drak.opendonut.util.LegacyColors;
import skido.oOo0o0o0KoOK;

public final class CreditsMessages {
   private CreditsMessages() {
   }

   public static String get(String key, String fallback) {
      return LegacyColors.color(oOo0o0o0KoOK.get("credits." + key, fallback));
   }

   public static String replace(String message, String placeholder, String value) {
      return message.replace(placeholder, value);
   }
}
