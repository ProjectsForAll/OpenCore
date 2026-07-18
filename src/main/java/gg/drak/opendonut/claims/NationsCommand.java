package gg.drak.opendonut.claims;

import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class NationsCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      NationService service = NationService.getInstance();
      if (service == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Nations are not enabled."));
         return true;
      }

      if (args.length == 0) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /nations <create|invite|leave|list|info> ..."));
         return true;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      return switch (sub) {
         case "create" -> this.handleCreate(sender, service, args);
         case "invite" -> this.handleInvite(sender, service, args);
         case "leave" -> this.handleLeave(sender, service);
         case "list" -> this.handleList(sender, service);
         case "info" -> this.handleInfo(sender, service, args);
         default -> {
            sender.sendMessage(LegacyColors.color("#FF5555Unknown subcommand."));
            yield true;
         }
      };
   }

   private boolean handleCreate(CommandSender sender, NationService service, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can create nations."));
         return true;
      }
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /nations create <name>"));
         return true;
      }
      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null || !team.isLeader(player.getUniqueId())) {
         player.sendMessage(LegacyColors.color("#FF5555You must be a team leader."));
         return true;
      }
      String name = args[1];
      if (service.createNation(name, team, player.getUniqueId())) {
         String message = LegacyColors.color("#00FC88Nation #FFFFFF" + name + " #00FC88was created by #FFFFFF" + team.getName() + "#00FC88.");
         for (Player online : Bukkit.getOnlinePlayers()) {
            online.sendMessage(message);
         }
         return true;
      }
      player.sendMessage(LegacyColors.color("#FF5555Failed to create nation."));
      return true;
   }

   private boolean handleInvite(CommandSender sender, NationService service, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can invite teams."));
         return true;
      }
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /nations invite <team>"));
         return true;
      }
      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null) {
         player.sendMessage(LegacyColors.color("#FF5555You must be in a team."));
         return true;
      }
      Optional<ClaimsRepository.NationRecord> nation = service.findNationByTeam(team.getName());
      if (nation.isEmpty() || !team.isLeader(player.getUniqueId())) {
         player.sendMessage(LegacyColors.color("#FF5555You must lead your nation's capital team."));
         return true;
      }
      if (service.inviteTeam(nation.get().name(), args[1])) {
         player.sendMessage(LegacyColors.color("#00FC88Invited team #FFFFFF" + args[1] + "#00FC88 to nation #FFFFFF" + nation.get().name() + "#00FC88."));
      } else {
         player.sendMessage(LegacyColors.color("#FF5555Failed to invite team."));
      }
      return true;
   }

   private boolean handleLeave(CommandSender sender, NationService service) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can leave nations."));
         return true;
      }
      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null || !team.isLeader(player.getUniqueId())) {
         player.sendMessage(LegacyColors.color("#FF5555You must be a team leader."));
         return true;
      }
      if (service.leaveNation(team.getName())) {
         player.sendMessage(LegacyColors.color("#00FC88Your team left the nation."));
      } else {
         player.sendMessage(LegacyColors.color("#FF5555Failed to leave nation (capital teams cannot leave)."));
      }
      return true;
   }

   private boolean handleList(CommandSender sender, NationService service) {
      sender.sendMessage(LegacyColors.color("#38C1FCNations"));
      for (ClaimsRepository.NationRecord nation : service.listNations()) {
         sender.sendMessage(
            LegacyColors.color(
               "#FFFFFF" + nation.name() + " #AAAAAA(capital: " + nation.capitalTeam() + ")"
            )
         );
      }
      return true;
   }

   private boolean handleInfo(CommandSender sender, NationService service, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /nations info <name>"));
         return true;
      }
      Optional<ClaimsRepository.NationRecord> nation = service.findNation(args[1]);
      if (nation.isEmpty()) {
         sender.sendMessage(LegacyColors.color("#FF5555Nation not found."));
         return true;
      }
      ClaimsRepository.NationRecord record = nation.get();
      sender.sendMessage(LegacyColors.color("#38C1FC" + record.name()));
      sender.sendMessage(LegacyColors.color("#AAAAAACapital: #FFFFFF" + record.capitalTeam()));
      sender.sendMessage(LegacyColors.color("#AAAAAATeams: #FFFFFF" + String.join(", ", service.getNationTeams(record.name()))));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return filter(List.of("create", "invite", "leave", "list", "info"), args[0]);
      }
      return Collections.emptyList();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix.toLowerCase(Locale.ROOT);
      return options.stream().filter(option -> option.startsWith(lower)).collect(Collectors.toCollection(ArrayList::new));
   }
}
