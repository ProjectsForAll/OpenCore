package gg.drak.opendonut.display;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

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
         StaffTarget target = StaffSupport.resolvePlayer(args[args.length - 1]).orElse(null);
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
      return new ResolvedTarget(new StaffTarget(player, player), joinArgs(args, 0, args.length));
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

      StaffTarget target = StaffSupport.resolvePlayer(args[1]).orElse(null);
      if (target == null) {
         sender.sendMessage(LegacyColors.color("#FF5555That player was not found."));
         return true;
      }

      manager.clearNickname(target.uuid(), target.player().orElse(null));
      sender.sendMessage(LegacyColors.color("#00FC88Cleared nickname for #38C1FC" + target.name() + "#00FC88."));
      if (target.isOnline()) {
         target.player().ifPresent(player ->
            player.sendMessage(LegacyColors.color("#AAAAAAA staff member cleared your nickname."))
         );
      }
      return true;
   }

   private boolean setNickname(CommandSender sender, StaffTarget target, String display) {
      NickManager manager = NickManager.getInstance();
      if (manager == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Nick system is unavailable."));
         return true;
      }

      if (!manager.setNickname(target.uuid(), display, target.player().orElse(null))) {
         sender.sendMessage(LegacyColors.color("#FF5555Failed to set nickname."));
         return true;
      }

      String colored = LegacyColors.color(display);
      boolean self = sender instanceof Player player && player.getUniqueId().equals(target.uuid());
      if (self) {
         sender.sendMessage(LegacyColors.color("#00FC88Nickname set to " + colored + "#00FC88."));
      } else {
         sender.sendMessage(LegacyColors.color(
            "#00FC88Set #38C1FC" + target.name() + "#00FC88's nickname to " + colored + "#00FC88."
         ));
         if (target.isOnline()) {
            target.player().ifPresent(player ->
               player.sendMessage(LegacyColors.color("#AAAAAAA staff member set your nickname to " + colored + "#AAAAAA."))
            );
         }
      }
      return true;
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
         return StaffSupport.tabCompletePlayerNames(sender, args[1]);
      }
      if (args.length >= 2 && sender.hasPermission(OTHERS_PERMISSION)) {
         return StaffSupport.tabCompletePlayerNames(sender, args[args.length - 1]);
      }
      return Collections.emptyList();
   }

   private record ResolvedTarget(StaffTarget target, String display) {
   }
}
