package gg.drak.opendonut.karma;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.progression.ProgressionChatFormatter;
import gg.drak.opendonut.tags.TagManager;
import gg.drak.opendonut.util.LegacyColors;
import me.clip.placeholderapi.PlaceholderAPI;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

/**
 * Broadcasts a chat-looking message without firing {@code AsyncPlayerChatEvent}.
 */
public final class KarmaChatDisplay {
   private KarmaChatDisplay() {
   }

   public static void broadcastFakeChat(Player speaker, String message) {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin.getConfig().getBoolean("chat.custom-format.enabled", false)) {
         String format = plugin.getConfig().getString(
            "chat.custom-format.format",
            "%prefix%&f%player%%suffix% &8» &f%message%"
         );
         String rendered = formatChat(speaker, format, message, plugin);
         for (BaseComponent component : TextComponent.fromLegacyText(rendered)) {
            Bukkit.getServer().spigot().broadcast(component);
         }
         return;
      }

      String legacy = LegacyColors.color("&f<" + speaker.getName() + "> &f" + message);
      for (BaseComponent component : TextComponent.fromLegacyText(legacy)) {
         Bukkit.getServer().spigot().broadcast(component);
      }
   }

   private static String formatChat(Player speaker, String format, String message, DonutSMPCore plugin) {
      String prefix = "";
      String suffix = "";
      String starPrefix = ProgressionChatFormatter.getChatPrefix(speaker);
      if (starPrefix == null) {
         starPrefix = "";
      }

      String rendered = LegacyColors.color(format);
      boolean hasStars = rendered.contains("%stars%");
      rendered = rendered.replace("%stars%", starPrefix);
      if (!starPrefix.isEmpty() && !hasStars && !prefix.contains(starPrefix)) {
         prefix = starPrefix + (prefix.isEmpty() ? "" : " ") + prefix;
      }
      rendered = rendered.replace("%prefix%", prefix);
      rendered = rendered.replace("%suffix%", suffix);
      rendered = rendered.replace("%player%", speaker.getName());

      TagManager tags = TagManager.getInstance();
      String tag = tags == null ? "" : tags.getActiveTagDisplay(speaker);
      if (tag == null) {
         tag = "";
      }
      if (tag.isEmpty()) {
         rendered = rendered.replace("%tag%", "").replace("%tag-left%", "").replace("%tag-right%", "");
      } else {
         rendered = rendered
            .replace("%tag-left%", " " + tag)
            .replace("%tag-right%", tag + " ")
            .replace("%tag%", tag);
      }

      if (plugin.getConfig().getBoolean("chat.custom-format.placeholderapi", true)
         && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
         try {
            rendered = PlaceholderAPI.setPlaceholders(speaker, rendered);
         } catch (Throwable ignored) {
         }
      }

      rendered = rendered.replace("%message%", message);
      rendered = ChatColor.translateAlternateColorCodes('&', rendered);
      return LegacyColors.color(rendered);
   }
}
