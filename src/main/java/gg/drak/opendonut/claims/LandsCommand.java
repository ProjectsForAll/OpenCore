package gg.drak.opendonut.claims;

import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class LandsCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.claims.use";

   private final RentService rentService;

   public LandsCommand(RentService rentService) {
      this.rentService = rentService;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return true;
      }
      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to use lands."));
         return true;
      }

      ClaimsService service = ClaimsService.getInstance();
      if (service == null) {
         player.sendMessage(LegacyColors.color("#FF5555Claims are not enabled."));
         return true;
      }

      if (args.length == 0) {
         new ClaimsGui(player).open();
         return true;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      if ("help".equals(sub)) {
         this.sendHelp(player);
         return true;
      }
      if ("gui".equals(sub) || "menu".equals(sub)) {
         player.sendMessage(LegacyColors.color("#38C1FCOpening lands menu..."));
         new ClaimsGui(player).open();
         return true;
      }
      if ("role".equals(sub)) {
         this.handleRole(player, service, Arrays.copyOfRange(args, 1, args.length));
         return true;
      }
      if ("rent".equals(sub)) {
         this.rentService.handleCommand(player, Arrays.copyOfRange(args, 1, args.length));
         return true;
      }
      if ("promote".equals(sub) || "demote".equals(sub)) {
         if (args.length < 2) {
            player.sendMessage(LegacyColors.color("#FF5555Usage: /lands " + sub + " <player>"));
            return true;
         }
         ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
         if (team == null) {
            player.sendMessage(LegacyColors.color("#FF5555You must be in a team."));
            return true;
         }
         if (!service.hasFlag(player, team.getName(), ClaimFlag.SET_ROLE)) {
            player.sendMessage(LegacyColors.color("#FF5555You cannot change roles."));
            return true;
         }
         OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
         boolean ok = "promote".equals(sub)
            ? service.promoteMember(team.getName(), target.getUniqueId())
            : service.demoteMember(team.getName(), target.getUniqueId());
         player.sendMessage(LegacyColors.color(ok
            ? "#00FC88Updated role for #FFFFFF" + args[1] + "#00FC88."
            : "#FF5555Could not " + sub + " that player."));
         return true;
      }
      if ("upkeep".equals(sub) || "taxes".equals(sub) || "tax".equals(sub)) {
         ClaimEconomyService economy = ClaimEconomyService.getInstance();
         if (economy == null) {
            player.sendMessage(LegacyColors.color("#FF5555Claim economy is unavailable."));
            return true;
         }
         economy.handleCommand(player, sub, Arrays.copyOfRange(args, 1, args.length));
         return true;
      }
      if ("deposit".equals(sub) || "withdraw".equals(sub) || "balance".equals(sub) || "bank".equals(sub)) {
         ClaimEconomyService economy = ClaimEconomyService.getInstance();
         if (economy == null) {
            player.sendMessage(LegacyColors.color("#FF5555Claim economy is unavailable."));
            return true;
         }
         economy.handleBankCommand(player, sub, Arrays.copyOfRange(args, 1, args.length));
         return true;
      }

      player.sendMessage(LegacyColors.color("#FF5555Unknown subcommand. Use #38C1FC/lands help#FF5555."));
      return true;
   }

   private void sendHelp(Player player) {
      player.sendMessage(LegacyColors.color("#38C1FCLands Commands"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands #FFFFFF- Open lands GUI"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands role create <id> <name> <weight>"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands role delete <id>"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands role set <player> <roleId>"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands role list"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands role flags <roleId> <flag> [on|off]"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands promote|demote <player>"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands rent create <price> <days>"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands rent list"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands bank|deposit|withdraw|balance"));
      player.sendMessage(LegacyColors.color("#AAAAAA/lands upkeep|taxes"));
   }

   private void handleRole(Player player, ClaimsService service, String[] args) {
      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null) {
         player.sendMessage(LegacyColors.color("#FF5555You must be in a team."));
         return;
      }
      if (!service.hasFlag(player, team.getName(), ClaimFlag.EDIT_ROLES) && !service.hasFlag(player, team.getName(), ClaimFlag.SET_ROLE)) {
         player.sendMessage(LegacyColors.color("#FF5555You cannot manage roles."));
         return;
      }

      if (args.length == 0) {
         player.sendMessage(LegacyColors.color("#FF5555Usage: /lands role <create|delete|set|list|flags> ..."));
         return;
      }

      String action = args[0].toLowerCase(Locale.ROOT);
      switch (action) {
         case "create" -> {
            if (args.length < 4) {
               player.sendMessage(LegacyColors.color("#FF5555Usage: /lands role create <id> <name> <weight>"));
               return;
            }
            String roleId = args[1].toLowerCase(Locale.ROOT);
            String name = args[2];
            int weight;
            try {
               weight = Integer.parseInt(args[3]);
            } catch (NumberFormatException exception) {
               player.sendMessage(LegacyColors.color("#FF5555Weight must be a number."));
               return;
            }
            if (service.createCustomRole(team.getName(), roleId, name, weight, java.util.EnumSet.noneOf(ClaimFlag.class))) {
               player.sendMessage(LegacyColors.color("#00FC88Created role #FFFFFF" + name + "#00FC88."));
            } else {
               player.sendMessage(LegacyColors.color("#FF5555Failed to create role."));
            }
         }
         case "delete" -> {
            if (args.length < 2) {
               player.sendMessage(LegacyColors.color("#FF5555Usage: /lands role delete <id>"));
               return;
            }
            if (service.deleteCustomRole(team.getName(), args[1])) {
               player.sendMessage(LegacyColors.color("#00FC88Role deleted."));
            } else {
               player.sendMessage(LegacyColors.color("#FF5555Cannot delete that role."));
            }
         }
         case "set" -> {
            if (args.length < 3) {
               player.sendMessage(LegacyColors.color("#FF5555Usage: /lands role set <player> <roleId>"));
               return;
            }
            if (!service.hasFlag(player, team.getName(), ClaimFlag.SET_ROLE)) {
               player.sendMessage(LegacyColors.color("#FF5555You cannot assign roles."));
               return;
            }
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
            if (!service.setMemberRole(team.getName(), target.getUniqueId(), args[2])) {
               player.sendMessage(LegacyColors.color("#FF5555Failed to set role."));
               return;
            }
            player.sendMessage(LegacyColors.color("#00FC88Set role for #FFFFFF" + args[1] + "#00FC88."));
         }
         case "list" -> {
            for (ClaimRole role : service.listRoles(team.getName())) {
               player.sendMessage(
                  LegacyColors.color(
                     "#38C1FC" + role.getName()
                        + " #AAAAAA(" + role.getId() + ", weight " + role.getWeight() + ")"
                  )
               );
            }
         }
         case "flags" -> {
            if (args.length < 3) {
               player.sendMessage(LegacyColors.color("#FF5555Usage: /lands role flags <roleId> <flag> [on|off]"));
               return;
            }
            ClaimFlag flag = ClaimFlag.parse(args[2]);
            if (flag == null) {
               player.sendMessage(LegacyColors.color("#FF5555Unknown flag."));
               return;
            }
            boolean enabled = args.length < 4 || !args[3].equalsIgnoreCase("off");
            if (service.setRoleFlag(team.getName(), args[1], flag, enabled)) {
               player.sendMessage(LegacyColors.color("#00FC88Updated flag #FFFFFF" + flag.name() + "#00FC88."));
            } else {
               player.sendMessage(LegacyColors.color("#FF5555Failed to update flag."));
            }
         }
         default -> player.sendMessage(LegacyColors.color("#FF5555Unknown role action."));
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return filter(List.of(
            "help", "gui", "role", "rent", "promote", "demote", "upkeep", "taxes", "tax",
            "deposit", "withdraw", "balance", "bank"
         ), args[0]);
      }
      if (args.length == 2 && "role".equalsIgnoreCase(args[0])) {
         return filter(List.of("create", "delete", "set", "list", "flags"), args[1]);
      }
      if (args.length == 2 && "rent".equalsIgnoreCase(args[0])) {
         return filter(List.of("create", "list"), args[1]);
      }
      return Collections.emptyList();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix.toLowerCase(Locale.ROOT);
      return options.stream().filter(option -> option.startsWith(lower)).collect(Collectors.toCollection(ArrayList::new));
   }
}
