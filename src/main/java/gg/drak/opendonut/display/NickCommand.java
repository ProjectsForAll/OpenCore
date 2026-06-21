package gg.drak.opendonut.display;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.KoOKKo0K;
import skido.oOo0o0oOo0K;

public final class NickCommand implements CommandExecutor, TabCompleter {
   private static final String USE_PERMISSION = "donutsmpcore.nick.use";
   private static final String OTHERS_PERMISSION = "donutsmpcore.nick.others";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /nick <display> [player] or /nick reset [player]"));
         return true;
      }

      if (args[0].equalsIgnoreCase("reset") || args[0].equalsIgnoreCase("off") || args[0].equalsIgnoreCase("clear")) {
         return this.handleReset(sender, args);
      }

      ResolvedTarget resolved = this.resolveTarget(sender, args);
      if (resolved == null) {
         return true;
      }

      return this.setNickname(sender, resolved.target(), resolved.display());
   }

   private ResolvedTarget resolveTarget(CommandSender sender, String[] args) {
      if (args.length >= 2 && sender.hasPermission(OTHERS_PERMISSION)) {
         Player target = findOnlinePlayer(args[args.length - 1]);
         if (target != null) {
            return new ResolvedTarget(target, joinArgs(args, 0, args.length - 1));
         }
      }

      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return null;
      }
      if (!sender.hasPermission(USE_PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return null;
      }
      return new ResolvedTarget(player, joinArgs(args, 0, args.length));
   }

   private boolean handleReset(CommandSender sender, String[] args) {
      NickManager manager = NickManager.getInstance();
      if (manager == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Nick system is unavailable."));
         return true;
      }

      if (args.length == 1) {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(LegacyColors.color("#FF5555Usage: /nick reset <player>"));
            return true;
         }
         if (!sender.hasPermission(USE_PERMISSION)) {
            sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
            return true;
         }
         manager.clearNickname(player);
         sender.sendMessage(LegacyColors.color("#00FC88Your nickname has been cleared."));
         return true;
      }

      if (!sender.hasPermission(OTHERS_PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to change other players' nicks."));
         return true;
      }

      Player target = findOnlinePlayer(args[1]);
      if (target == null) {
         sender.sendMessage(LegacyColors.color("#FF5555That player is not online."));
         return true;
      }

      manager.clearNickname(target);
      sender.sendMessage(LegacyColors.color("#00FC88Cleared nickname for #38C1FC" + target.getName() + "#00FC88."));
      target.sendMessage(LegacyColors.color("#AAAAAAA staff member cleared your nickname."));
      return true;
   }

   private boolean setNickname(CommandSender sender, Player target, String display) {
      NickManager manager = NickManager.getInstance();
      if (manager == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Nick system is unavailable."));
         return true;
      }

      if (!manager.setNickname(target, display)) {
         sender.sendMessage(LegacyColors.color("#FF5555Failed to set nickname."));
         return true;
      }

      String colored = LegacyColors.color(display);
      if (sender.equals(target)) {
         sender.sendMessage(LegacyColors.color("#00FC88Nickname set to " + colored + "#00FC88."));
      } else {
         sender.sendMessage(LegacyColors.color(
            "#00FC88Set #38C1FC" + target.getName() + "#00FC88's nickname to " + colored + "#00FC88."
         ));
         target.sendMessage(LegacyColors.color("#AAAAAAA staff member set your nickname to " + colored + "#AAAAAA."));
      }
      return true;
   }

   private static Player findOnlinePlayer(String name) {
      Player player = Bukkit.getPlayerExact(name);
      if (player == null || !player.isOnline()) {
         return null;
      }
      return player;
   }

   private static String joinArgs(String[] args, int from, int to) {
      StringBuilder builder = new StringBuilder();
      for (int i = from; i < to; i++) {
         if (i > from) {
            builder.append(' ');
         }
         builder.append(args[i]);
      }
      return builder.toString();
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return List.of("reset").stream()
            .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT)))
            .toList();
      }
      if (args.length == 2 && sender.hasPermission(OTHERS_PERMISSION) && "reset".equalsIgnoreCase(args[0])) {
         return oOo0o0oOo0K.allOnlineNamesIncludingSender(sender, args[1]);
      }
      if (args.length >= 2 && sender.hasPermission(OTHERS_PERMISSION)) {
         return oOo0o0oOo0K.allOnlineNamesIncludingSender(sender, args[args.length - 1]);
      }
      return Collections.emptyList();
   }

   private record ResolvedTarget(Player target, String display) {
   }
}
