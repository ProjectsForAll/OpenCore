package gg.drak.opendonut.stream;

import gg.drak.opendonut.alias.ClickableRawMessage;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class LiveAnnounce {
   private LiveAnnounce() {
   }

   public static void broadcast(String streamerName, String link) {
      String displayName = streamerName == null || streamerName.isBlank() ? "Someone" : streamerName;
      String url = link.trim();

      new ClickableRawMessage()
         .addText("\n")
         .addText("#FF5555&m                                        ")
         .addText("\n")
         .addText("          #FF5555✦ #FFFFFF&lLIVE NOW #FF5555✦")
         .addText("\n\n")
         .addText("  #38C1FC&l" + displayName + " #AAAAAAis now #FF5555&lLIVE#AAAAAA!")
         .addText("\n")
         .addText("  #AAAAAAClick to watch: ")
         .addText("#00FC88&n" + url)
         .addUrl(url)
         .addHover("#00FC88Open stream\n#AAAAAA" + url)
         .addText("\n")
         .addText("#FF5555&m                                        ")
         .addText("\n")
         .broadcast();

      for (Player online : Bukkit.getOnlinePlayers()) {
         online.playSound(online.getLocation(), Sound.ENTITY_VILLAGER_YES, 1.0F, 1.2F);
      }
   }

   public static String normalizeLink(String raw) {
      if (raw == null) {
         return null;
      }
      String link = raw.trim();
      if (link.isEmpty()) {
         return null;
      }
      String lower = link.toLowerCase();
      if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
         link = "https://" + link;
      }
      return link;
   }
}
