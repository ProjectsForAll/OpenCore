package gg.drak.opendonut.menu;

import gg.drak.opendonut.alias.ClickableRawMessage;
import gg.drak.opendonut.util.LegacyColors;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import skido.oOKKoOoOoOK;

public final class YamlMenuActions {
   private YamlMenuActions() {
   }

   public static void handle(Player player, YamlMenuGui gui, YamlMenuItem item) {
      if (item == null) {
         return;
      }

      String action = item.action() == null ? "none" : item.action().trim().toLowerCase(Locale.ROOT);
      switch (action) {
         case "none", "" -> {
         }
         case "close" -> player.closeInventory();
         case "back" -> openMenu(player, gui, YamlMenuConfig.MAIN_MENU);
         case "open-menu", "menu" -> openMenu(player, gui, item.menu());
         case "open-url", "url" -> openUrl(player, gui, item);
         case "open-rules", "rules" -> {
            player.closeInventory();
            new oOKKoOoOoOK(player).open();
         }
         case "command", "run-command" -> runCommand(player, item.command());
         case "message", "messages" -> sendMessages(player, item);
         default -> {
            // Unknown actions are ignored so bad YAML can't break the GUI.
         }
      }
   }

   private static void openMenu(Player player, YamlMenuGui gui, String menuId) {
      String target = menuId == null || menuId.isBlank() ? YamlMenuConfig.MAIN_MENU : menuId;
      new YamlMenuGui(player, gui.getConfig(), target, gui.getFeatureLabel()).open();
   }

   private static void openUrl(Player player, YamlMenuGui gui, YamlMenuItem item) {
      String url = item.url();
      if (url == null || url.isBlank()) {
         url = gui.getConfig().getDefaultUrl();
      }
      if (url == null || url.isBlank()) {
         return;
      }

      player.closeInventory();
      sendMessages(player, item);
      new ClickableRawMessage()
         .addText(gui.getConfig().getUrlClickText())
         .addHover(gui.getConfig().getUrlHoverText())
         .addUrl(url)
         .show(player);
   }

   private static void runCommand(Player player, String command) {
      if (command == null || command.isBlank()) {
         return;
      }
      String trimmed = command.trim();
      if (trimmed.startsWith("/")) {
         trimmed = trimmed.substring(1);
      }
      trimmed = trimmed.replace("%player%", player.getName());
      player.closeInventory();
      Bukkit.dispatchCommand(player, trimmed);
   }

   private static void sendMessages(Player player, YamlMenuItem item) {
      if (item.messages() != null) {
         for (String line : item.messages()) {
            if (line != null && !line.isBlank()) {
               player.sendMessage(LegacyColors.color(line));
            }
         }
      }
      if (item.message() != null && !item.message().isBlank()) {
         player.sendMessage(LegacyColors.color(item.message()));
      }
   }
}
