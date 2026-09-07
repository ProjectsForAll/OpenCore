package gg.drak.opendonut.community;

import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import gg.drak.opendonut.leaderboards.gui.LeaderboardOpen;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

public final class CommunityGoalsCommand implements CommandExecutor, TabCompleter {
   public static final String ADMIN_PERMISSION = "donutsmpcore.community.admin";
   private static final int LEADERBOARD_LIMIT = 100;

   private final CommunityGoalsService service;

   public CommunityGoalsCommand(CommunityGoalsService service) {
      this.service = service;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
         this.sendActiveGoals(sender);
         return true;
      }

      String subcommand = args[0].toLowerCase(Locale.ROOT);
      if (subcommand.equals("info")) {
         this.info(sender, args);
         return true;
      }
      if (subcommand.equals("leaderboard") || subcommand.equals("top") || subcommand.equals("view")) {
         if (args.length < 2) {
            sender.sendMessage(LegacyColors.color("#FF5555Usage: /community leaderboard <id>"));
            return true;
         }
         this.openLeaderboard(sender, args[1]);
         return true;
      }

      if (!sender.hasPermission(ADMIN_PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555No permission!"));
         return true;
      }

      switch (subcommand) {
         case "create" -> this.create(sender, args);
         case "setup" -> this.setup(sender, args);
         case "start" -> this.lifecycle(sender, args, "start");
         case "timed" -> this.timed(sender, args);
         case "finish" -> this.lifecycle(sender, args, "finish");
         case "cancel" -> this.lifecycle(sender, args, "cancel");
         case "announce" -> this.announce(sender, args);
         default -> this.sendUsage(sender);
      }
      return true;
   }

   private void create(CommandSender sender, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /community create <id> <MINING|KILLING|BOTH>"));
         return;
      }
      this.sendResult(sender, this.service.create(args[1], CommunityGoalType.parse(args[2])));
   }

   private void setup(CommandSender sender, String[] args) {
      if (args.length < 5 || !args[2].equalsIgnoreCase("set") || args.length > 6) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /community setup <id> set <mining|killing> <block/entity type> <point amount>"));
         return;
      }
      String category = args.length == 6 ? args[3] : null;
      String target = args.length == 6 ? args[4] : args[3];
      String pointsArgument = args.length == 6 ? args[5] : args[4];
      long points;
      try {
         points = Long.parseLong(pointsArgument);
      } catch (NumberFormatException ignored) {
         sender.sendMessage(LegacyColors.color("#FF5555Point amount must be a whole number greater than zero."));
         return;
      }
      this.sendResult(sender, this.service.setPoints(args[1], category, target, points));
   }

   private void info(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /community info <id>"));
         return;
      }
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Community goal information can only be opened by a player."));
         return;
      }
      CommunityGoal goal = this.service.get(args[1]);
      if (goal == null) {
         sender.sendMessage(LegacyColors.color("#FF5555That community goal does not exist."));
         return;
      }
      new CommunityGoalInfoGui(player, goal, 0).open();
   }

   private void timed(CommandSender sender, String[] args) {
      if (args.length != 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /community timed <id> <duration> (for example, 10d)"));
         return;
      }
      this.sendResult(sender, this.service.timedStart(args[1], args[2]));
   }

   private void announce(CommandSender sender, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /community announce <id> <message>"));
         return;
      }
      String message = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
      this.sendResult(sender, this.service.announce(args[1], message));
   }

   private void lifecycle(CommandSender sender, String[] args, String action) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /community " + action + " <id>"));
         return;
      }
      CommunityGoalsService.ActionResult result = switch (action) {
         case "start" -> this.service.start(args[1]);
         case "finish" -> this.service.finish(args[1]);
         case "cancel" -> this.service.cancel(args[1]);
         default -> CommunityGoalsService.ActionResult.fail("#FF5555Unknown community goal action.");
      };
      this.sendResult(sender, result);
   }

   private void sendActiveGoals(CommandSender sender) {
      List<CommunityGoal> running = this.service.runningGoals(null);
      if (running.isEmpty()) {
         sender.sendMessage(LegacyColors.color("#AAAAAANo community goals are currently running."));
         return;
      }
      sender.sendMessage(LegacyColors.color("#00FC88Running community goals:"));
      for (CommunityGoal goal : running) {
         sender.sendMessage(LegacyColors.color(
            "#FFFFFF- " + goal.id() + " #AAAAAA(" + goal.type().name() + ") #AAAAAA— /community leaderboard " + goal.id()
         ));
      }
   }

   private void openLeaderboard(CommandSender sender, String rawId) {
      CommunityGoal goal = this.service.get(rawId);
      if (goal == null) {
         sender.sendMessage(LegacyColors.color("#FF5555That community goal does not exist."));
         return;
      }
      if (goal.status() == CommunityGoalStatus.CANCELLED) {
         sender.sendMessage(LegacyColors.color("#FF5555That community goal was cancelled."));
         return;
      }
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#00FC88Community goal #FFFFFF" + goal.id() + " #00FC88leaderboard:"));
         List<LeaderboardEntry> entries = this.service.leaderboard(goal.id(), 10);
         if (entries.isEmpty()) {
            sender.sendMessage(LegacyColors.color("#AAAAAANobody has earned points yet."));
            return;
         }
         for (LeaderboardEntry entry : entries) {
            sender.sendMessage(LegacyColors.color(
               "#AAAAAA" + entry.rank() + ". #FFFFFF" + entry.playerName() + " #AAAAAA— #00FC88" + entry.scoreLabel() + " points"
            ));
         }
         return;
      }

      LeaderboardOpen.openAsync(
         player,
         "#00FC88&lCommunity Goal: " + goal.id(),
         "points",
         () -> this.service.leaderboard(goal.id(), LEADERBOARD_LIMIT),
         null
      );
   }

   private void sendUsage(CommandSender sender) {
      sender.sendMessage(LegacyColors.color("#FFAA00Community Goals commands:"));
      sender.sendMessage(LegacyColors.color("#FFFFFF/community info <id>"));
      sender.sendMessage(LegacyColors.color("#FFFFFF/community leaderboard <id>"));
      if (sender.hasPermission(ADMIN_PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FFFFFF/community create <id> <MINING|KILLING|BOTH>"));
         sender.sendMessage(LegacyColors.color("#FFFFFF/community setup <id> set <mining|killing> <block/entity type> <point amount>"));
         sender.sendMessage(LegacyColors.color("#FFFFFF/community start <id>"));
         sender.sendMessage(LegacyColors.color("#FFFFFF/community timed <id> <duration>"));
         sender.sendMessage(LegacyColors.color("#FFFFFF/community finish|cancel <id>"));
         sender.sendMessage(LegacyColors.color("#FFFFFF/community announce <id> <message>"));
      }
   }

   private void sendResult(CommandSender sender, CommunityGoalsService.ActionResult result) {
      sender.sendMessage(LegacyColors.color(result.message()));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         ArrayList<String> options = new ArrayList<>(List.of("list", "info", "leaderboard", "top", "view"));
         if (sender.hasPermission(ADMIN_PERMISSION)) {
            options.addAll(List.of("create", "setup", "start", "timed", "finish", "cancel", "announce"));
         }
         return filter(options, args[0]);
      }
      if (args.length == 2 && (args[0].equalsIgnoreCase("info") || args[0].equalsIgnoreCase("leaderboard")
         || args[0].equalsIgnoreCase("top")
         || args[0].equalsIgnoreCase("view") || args[0].equalsIgnoreCase("setup")
         || args[0].equalsIgnoreCase("start") || args[0].equalsIgnoreCase("finish")
         || args[0].equalsIgnoreCase("timed") || args[0].equalsIgnoreCase("cancel")
         || args[0].equalsIgnoreCase("announce"))) {
         ArrayList<String> ids = new ArrayList<>();
         for (CommunityGoal goal : this.service.allGoals()) {
            ids.add(goal.id());
         }
         return filter(ids, args[1]);
      }
      if (args.length == 3 && args[0].equalsIgnoreCase("create")) {
         return filter(List.of("MINING", "KILLING", "BOTH"), args[2]);
      }
      if (args.length == 3 && args[0].equalsIgnoreCase("setup")) {
         return filter(List.of("set"), args[2]);
      }
      if (args.length == 4 && args[0].equalsIgnoreCase("setup")) {
         CommunityGoal goal = this.service.get(args[1]);
         if (goal == null || !args[2].equalsIgnoreCase("set")) {
            return Collections.emptyList();
         }
         List<String> categories = goal.type() == CommunityGoalType.BOTH
            ? List.of("mining", "killing")
            : List.of(goal.type().name().toLowerCase(Locale.ROOT), goal.type().targetKey());
         return filter(categories, args[3]);
      }
      if (args.length == 5 && args[0].equalsIgnoreCase("setup") && args[2].equalsIgnoreCase("set")) {
         CommunityGoal goal = this.service.get(args[1]);
         CommunityGoalType activity = CommunityGoalType.parseSetupCategory(args[3]);
         if (goal == null || activity == null || !goal.type().supports(activity)) {
            return Collections.emptyList();
         }
         return activity == CommunityGoalType.MINING
            ? filter(materialTargets(), args[4])
            : filter(entityTargets(), args[4]);
      }
      if (args.length == 3 && args[0].equalsIgnoreCase("timed")) {
         return filter(List.of("1h", "1d", "7d", "10d", "30d"), args[2]);
      }
      return Collections.emptyList();
   }

   private static List<String> materialTargets() {
      ArrayList<String> targets = new ArrayList<>();
      for (Material material : Material.values()) {
         if (material.isBlock() && !material.isAir()) {
            targets.add(material.name());
         }
      }
      return targets;
   }

   private static List<String> entityTargets() {
      ArrayList<String> targets = new ArrayList<>();
      for (EntityType entityType : EntityType.values()) {
         if (entityType.isAlive()) {
            targets.add(entityType.name());
         }
      }
      return targets;
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
      ArrayList<String> matches = new ArrayList<>();
      for (String option : options) {
         if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
            matches.add(option);
         }
      }
      return matches;
   }
}
