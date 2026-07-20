package gg.drak.opendonut.progression;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class ProgressionLeaderboardCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can open progression leaderboards."));
         return true;
      }

      if (ProgressionService.getInstance() == null) {
         player.sendMessage(LegacyColors.color("#FF5555Progression is currently disabled."));
         return true;
      }

      if (args.length == 0) {
         new ProgressionLeaderboardHubGui(player).open();
         return true;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      ProgressionLeaderboardHubGui hub = new ProgressionLeaderboardHubGui(player);
      if (sub.equals("stars") || sub.equals("star")) {
         hub.openStarsBoard();
         return true;
      }
      if (sub.equals("total") || sub.equals("exp") || sub.equals("experience")) {
         hub.openTotalExpBoard();
         return true;
      }

      ProgressionStatType type = ProgressionStatType.fromArg(args[0]);
      if (type != null) {
         hub.openStatBoard(type);
         return true;
      }

      hub.open();
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1) {
         return Collections.emptyList();
      }
      List<String> options = new ArrayList<>();
      options.add("stars");
      options.add("total");
      for (ProgressionStatType type : ProgressionStatType.values()) {
         options.add(type.getConfigKey());
      }
      String prefix = args[0].toLowerCase(Locale.ROOT);
      List<String> matches = new ArrayList<>();
      for (String option : options) {
         if (option.startsWith(prefix)) {
            matches.add(option);
         }
      }
      return matches;
   }
}
