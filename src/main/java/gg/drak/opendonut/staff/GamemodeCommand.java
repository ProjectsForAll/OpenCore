package gg.drak.opendonut.staff;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.oOo0o0oOo0K;

public final class GamemodeCommand implements CommandExecutor, TabCompleter {
   private final GameMode gameMode;
   private final String modeLabel;

   public GamemodeCommand(GameMode gameMode, String modeLabel) {
      this.gameMode = gameMode;
      this.modeLabel = modeLabel;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.gamemode")) {
         return true;
      }

      Player target;
      if (args.length >= 1) {
         if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.others")) {
            return true;
         }
         target = StaffSupport.findOnlinePlayer(args[0]).orElse(null);
         if (target == null) {
            StaffSupport.sendInvalidPlayer(sender);
            return true;
         }
      } else if (sender instanceof Player player) {
         target = player;
      } else {
         sender.sendMessage(StaffMessages.get("staff.usage-target", "#FF5555Usage: /%command% <player>"));
         return true;
      }

      target.setGameMode(gameMode);
      String name = target.getName();

      if (sender.equals(target)) {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.gamemode-self", "#00FC88Gamemode set to #38C1FC%mode%#00FC88."),
            "%mode%",
            modeLabel
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffSupport.replace(
               StaffMessages.get("staff.gamemode-other", "#00FC88Set #38C1FC%player%#00FC88's gamemode to #38C1FC%mode%#00FC88."),
               "%player%",
               name
            ),
            "%mode%",
            modeLabel
         ));
         target.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.gamemode-target", "#00FC88Your gamemode was set to #38C1FC%mode%#00FC88."),
            "%mode%",
            modeLabel
         ));
      }

      return true;
   }

   public static GamemodeCommand forLabel(String label) {
      return switch (label.toLowerCase(Locale.ROOT)) {
         case "gmc" -> new GamemodeCommand(GameMode.CREATIVE, "Creative");
         case "gma" -> new GamemodeCommand(GameMode.ADVENTURE, "Adventure");
         case "gmsp" -> new GamemodeCommand(GameMode.SPECTATOR, "Spectator");
         default -> new GamemodeCommand(GameMode.SURVIVAL, "Survival");
      };
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission("donutsmpcore.staff.others")) {
         return oOo0o0oOo0K.allOnlineNamesIncludingSender(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
