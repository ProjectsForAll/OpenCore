package gg.drak.opendonut.pacifism;

import gg.drak.opendonut.combat.CombatTags;
import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.util.PlayerTabCompletion;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class TogglePvpCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.pacifism.toggle";
   public static final String OTHERS_PERMISSION = "donutsmpcore.pacifism.toggle.others";
   public static final String FORCE_PERMISSION = "donutsmpcore.pacifism.force";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      PacifismService service = PacifismService.getInstance();
      if (service == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Pacifism is not available."));
         return true;
      }

      boolean force = false;
      List<String> positional = new ArrayList<>();
      for (String arg : args) {
         if ("-f".equalsIgnoreCase(arg) || "force".equalsIgnoreCase(arg)) {
            if (!sender.hasPermission(FORCE_PERMISSION)) {
               sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to force-toggle PVP."));
               return true;
            }
            force = true;
         } else {
            positional.add(arg);
         }
      }

      Player target;
      if (positional.isEmpty()) {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(LegacyColors.color("#FF5555Usage: /" + label + " <player> [-f]"));
            return true;
         }
         if (!player.hasPermission(PERMISSION)) {
            player.sendMessage(LegacyColors.color("#FF5555You don't have permission to toggle PVP."));
            return true;
         }
         target = player;
      } else {
         if (!sender.hasPermission(OTHERS_PERMISSION)) {
            sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to toggle other players' PVP."));
            return true;
         }
         StaffTarget resolved = StaffSupport.resolvePlayer(positional.get(0)).orElse(null);
         if (resolved == null || resolved.online() == null) {
            StaffSupport.sendInvalidPlayer(sender);
            return true;
         }
         target = resolved.online();
      }

      PacifismService.ToggleResult result = service.toggle(target, force);
      switch (result) {
         case IN_COMBAT -> {
            int seconds = CombatTags.getSecondsLeft(target);
            sender.sendMessage(LegacyColors.color(
               "#FF5555You cannot toggle PVP while in combat"
                  + (seconds > 0 ? " (#FFFFFF" + seconds + "s#FF5555 left)." : ".")
            ));
         }
         case COOLDOWN -> {
            long seconds = Math.max(1L, (service.cooldownMillisLeft(target.getUniqueId()) + 999L) / 1000L);
            sender.sendMessage(LegacyColors.color(
               "#FF5555You must wait #FFFFFF" + seconds + "s #FF5555before toggling PVP again."
            ));
         }
         case FAILED -> sender.sendMessage(LegacyColors.color("#FF5555Failed to update PVP status."));
         case ENABLED -> {
            if (sender.equals(target)) {
               sender.sendMessage(LegacyColors.color("#00FC88PVP enabled#AAAAAA — you can fight and be fought."));
            } else {
               sender.sendMessage(LegacyColors.color("#00FC88Enabled PVP for #FFFFFF" + target.getName() + "#00FC88."));
               target.sendMessage(LegacyColors.color("#00FC88Your PVP was enabled by #FFFFFF" + sender.getName() + "#00FC88."));
            }
         }
         case DISABLED -> {
            if (sender.equals(target)) {
               sender.sendMessage(LegacyColors.color("#00FC88PVP disabled#AAAAAA — you are a pacifist."));
            } else {
               sender.sendMessage(LegacyColors.color("#00FC88Disabled PVP for #FFFFFF" + target.getName() + "#00FC88."));
               target.sendMessage(LegacyColors.color("#00FC88Your PVP was disabled by #FFFFFF" + sender.getName() + "#00FC88."));
            }
         }
      }
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         List<String> options = new ArrayList<>();
         if (sender.hasPermission(OTHERS_PERMISSION)) {
            options.addAll(PlayerTabCompletion.onlineNames(args[0]));
         }
         if (sender.hasPermission(FORCE_PERMISSION) && "-f".startsWith(args[0].toLowerCase(Locale.ROOT))) {
            options.add("-f");
         }
         return options;
      }
      if (args.length == 2 && sender.hasPermission(FORCE_PERMISSION)) {
         return filter(List.of("-f", "force"), args[1]);
      }
      return List.of();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
      List<String> out = new ArrayList<>();
      for (String option : options) {
         if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
            out.add(option);
         }
      }
      return out;
   }
}
