package gg.drak.opendonut.staff;

import gg.drak.opendonut.staff.offline.StaffOfflineService;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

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

      StaffTarget target;
      if (args.length >= 1) {
         target = StaffSupport.resolveTarget(sender, args[0], sender.hasPermission("donutsmpcore.staff.others")).orElse(null);
         if (target == null) {
            if (sender.hasPermission("donutsmpcore.staff.others")) {
               StaffSupport.sendInvalidPlayer(sender);
            }
            return true;
         }
      } else if (sender instanceof Player player) {
         target = new StaffTarget(player, player);
      } else {
         sender.sendMessage(StaffMessages.get("staff.usage-target", "#FF5555Usage: /%command% <player>"));
         return true;
      }

      StaffOfflineService offlineService = StaffOfflineService.getInstance();
      if (offlineService == null) {
         sender.sendMessage(StaffMessages.get("staff.unavailable", "#FF5555Staff services are unavailable."));
         return true;
      }

      offlineService.setGamemode(target, gameMode);
      String name = target.name();
      boolean self = sender instanceof Player player && player.getUniqueId().equals(target.uuid());

      if (self) {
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
         if (target.isOnline()) {
            target.player().ifPresent(player -> player.sendMessage(StaffSupport.replace(
               StaffMessages.get("staff.gamemode-target", "#00FC88Your gamemode was set to #38C1FC%mode%#00FC88."),
               "%mode%",
               modeLabel
            )));
         } else {
            StaffSupport.sendOfflineApplied(sender, name);
         }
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
         return StaffSupport.tabCompletePlayerNames(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
