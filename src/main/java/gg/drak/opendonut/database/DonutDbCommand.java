package gg.drak.opendonut.database;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.SeasonDataMigrator.Engine;
import gg.drak.opendonut.database.SeasonDataMigrator.MigrateResult;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/**
 * Admin database utilities. Currently: {@code /donutdb migrate <SQLITE|MYSQL> <seasonId>}.
 */
public final class DonutDbCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.donutdb";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to use /donutdb."));
         return true;
      }

      if (args.length == 0) {
         sendUsage(sender, label);
         return true;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      if (!"migrate".equals(sub)) {
         sender.sendMessage(LegacyColors.color("#FF5555Unknown subcommand. Use #FFFFFF/" + label + " migrate <SQLITE|MYSQL> <seasonId>"));
         return true;
      }

      if (args.length < 3) {
         sendUsage(sender, label);
         return true;
      }

      Engine source = Engine.parse(args[1]);
      if (source == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Source must be #FFFFFFSQLITE #FF5555or #FFFFFFMYSQL#FF5555."));
         return true;
      }

      int seasonId;
      try {
         seasonId = Integer.parseInt(args[2]);
      } catch (NumberFormatException exception) {
         sender.sendMessage(LegacyColors.color("#FF5555Season id must be an integer."));
         return true;
      }
      if (seasonId < 1) {
         sender.sendMessage(LegacyColors.color("#FF5555Season id must be >= 1."));
         return true;
      }

      Engine active = SeasonDataMigrator.activeEngine();
      if (active == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Migrate is not supported while database.type is mongodb."));
         return true;
      }
      if (source == active) {
         sender.sendMessage(LegacyColors.color(
            "#FF5555Source matches the active database (#FFFFFF" + active + "#FF5555). "
               + "Use the other engine as the source."
         ));
         return true;
      }

      sender.sendMessage(LegacyColors.color(
         "#AAAAAAMigrating stats from #FFFFFF" + source + " #AAAAAAinto active #FFFFFF" + active
            + " #AAAAAAas season #FFFFFF" + seasonId + "#AAAAAA..."
      ));

      Bukkit.getScheduler().runTaskAsynchronously(DonutSMPCore.getInstance(), () -> {
         MigrateResult result = SeasonDataMigrator.migrate(source, seasonId);
         Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () -> {
            if (result.success()) {
               sender.sendMessage(LegacyColors.color("#55FF55" + result.message()));
            } else {
               sender.sendMessage(LegacyColors.color("#FF5555" + result.message()));
            }
         });
      });
      return true;
   }

   private static void sendUsage(CommandSender sender, String label) {
      sender.sendMessage(LegacyColors.color("#AAAAAAUsage: #FFFFFF/" + label + " migrate <SQLITE|MYSQL> <seasonId>"));
      sender.sendMessage(LegacyColors.color(
         "#555555Copies stats from the given source engine into the active database, tagged with seasonId."
      ));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         return List.of();
      }
      ArrayList<String> completions = new ArrayList<>();
      if (args.length == 1) {
         if ("migrate".startsWith(args[0].toLowerCase(Locale.ROOT))) {
            completions.add("migrate");
         }
      } else if (args.length == 2 && "migrate".equalsIgnoreCase(args[0])) {
         String prefix = args[1].toUpperCase(Locale.ROOT);
         for (String engine : List.of("SQLITE", "MYSQL")) {
            if (engine.startsWith(prefix)) {
               completions.add(engine);
            }
         }
      } else if (args.length == 3 && "migrate".equalsIgnoreCase(args[0])) {
         String current = String.valueOf(SeasonConfig.current());
         if (current.startsWith(args[2])) {
            completions.add(current);
         }
      }
      return completions;
   }
}
