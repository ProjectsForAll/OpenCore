package gg.drak.opendonut.claims;

import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class WarsCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      WarService service = WarService.getInstance();
      if (service == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Wars are not enabled."));
         return true;
      }

      if (args.length == 0) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /wars <declare|deny|list|info> ..."));
         return true;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      return switch (sub) {
         case "declare" -> this.handleDeclare(sender, service, args);
         case "deny" -> this.handleDeny(sender, service, args);
         case "list" -> this.handleList(sender, service);
         case "info" -> this.handleInfo(sender, service, args);
         default -> {
            sender.sendMessage(LegacyColors.color("#FF5555Unknown subcommand."));
            yield true;
         }
      };
   }

   private boolean handleDeclare(CommandSender sender, WarService service, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can declare war."));
         return true;
      }
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /wars declare <team>"));
         return true;
      }

      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null || !team.isLeader(player.getUniqueId())) {
         player.sendMessage(LegacyColors.color("#FF5555You must be a team leader."));
         return true;
      }

      ClaimsService claims = ClaimsService.getInstance();
      if (claims != null && !claims.hasFlag(player, team.getName(), ClaimFlag.MANAGE_WAR)) {
         player.sendMessage(LegacyColors.color("#FF5555You cannot manage wars for your team."));
         return true;
      }

      Optional<ClaimsRepository.WarRecord> war = service.declareWar(team.getName(), args[1]);
      if (war.isPresent()) {
         player.sendMessage(LegacyColors.color("#00FC88War declared against #FFFFFF" + args[1] + "#00FC88."));
      } else {
         player.sendMessage(LegacyColors.color("#FF5555Failed to declare war."));
      }
      return true;
   }

   private boolean handleDeny(CommandSender sender, WarService service, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /wars deny <id>"));
         return true;
      }
      int id;
      try {
         id = Integer.parseInt(args[1]);
      } catch (NumberFormatException exception) {
         sender.sendMessage(LegacyColors.color("#FF5555War id must be a number."));
         return true;
      }
      if (service.denyWar(id)) {
         sender.sendMessage(LegacyColors.color("#00FC88War denied/ended."));
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555War not found or already inactive."));
      }
      return true;
   }

   private boolean handleList(CommandSender sender, WarService service) {
      sender.sendMessage(LegacyColors.color("#38C1FCActive Wars"));
      List<ClaimsRepository.WarRecord> wars = service.listWars(true);
      if (wars.isEmpty()) {
         sender.sendMessage(LegacyColors.color("#AAAAAANo active wars."));
         return true;
      }
      for (ClaimsRepository.WarRecord war : wars) {
         sender.sendMessage(
            LegacyColors.color(
               "#FFFFFF#" + war.id() + " #FF5555" + war.attacker() + " vs " + war.defender()
            )
         );
      }
      return true;
   }

   private boolean handleInfo(CommandSender sender, WarService service, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /wars info <id>"));
         return true;
      }
      int id;
      try {
         id = Integer.parseInt(args[1]);
      } catch (NumberFormatException exception) {
         sender.sendMessage(LegacyColors.color("#FF5555War id must be a number."));
         return true;
      }
      Optional<ClaimsRepository.WarRecord> war = service.findWar(id);
      if (war.isEmpty()) {
         sender.sendMessage(LegacyColors.color("#FF5555War not found."));
         return true;
      }
      ClaimsRepository.WarRecord record = war.get();
      sender.sendMessage(LegacyColors.color("#38C1FCWar #" + record.id()));
      sender.sendMessage(LegacyColors.color("#AAAAAAAttacker: #FFFFFF" + record.attacker()));
      sender.sendMessage(LegacyColors.color("#AAAAAADefender: #FFFFFF" + record.defender()));
      sender.sendMessage(
         LegacyColors.color("#AAAAAAStatus: #FFFFFF" + (record.active() ? "Active" : "Inactive"))
      );
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return filter(List.of("declare", "deny", "list", "info"), args[0]);
      }
      return Collections.emptyList();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix.toLowerCase(Locale.ROOT);
      return options.stream().filter(option -> option.startsWith(lower)).collect(Collectors.toCollection(ArrayList::new));
   }
}
