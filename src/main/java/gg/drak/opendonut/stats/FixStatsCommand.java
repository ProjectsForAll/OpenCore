package gg.drak.opendonut.stats;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.collections.CollectionsService;
import gg.drak.opendonut.progression.ProgressionService;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * Admin command: recompute stars/progression (and collections) from vanilla Minecraft
 * statistics and persist the result to the database.
 *
 * <p>{@code /fixstats} with no args rebuilds every player present in the DB.
 * {@code /fixstats <player>} rebuilds one player (online or offline).
 */
public final class FixStatsCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.stats.fix";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to fix stats."));
         return true;
      }

      ProgressionService progression = ProgressionService.getInstance();
      CollectionsService collections = CollectionsService.getInstance();
      if (progression == null && collections == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Progression and collections are both disabled."));
         return true;
      }

      if (args.length >= 1) {
         OfflinePlayer target = resolvePlayer(args[0]);
         if (target == null || target.getUniqueId() == null) {
            sender.sendMessage(LegacyColors.color("#FF5555Unknown player: #FFFFFF" + args[0]));
            return true;
         }
         fixOne(sender, target);
         return true;
      }

      fixAll(sender, progression, collections);
      return true;
   }

   private static void fixAll(
      CommandSender sender,
      ProgressionService progression,
      CollectionsService collections
   ) {
      sender.sendMessage(LegacyColors.color(
         "#AAAAAACollecting all players from the database..."
      ));

      Bukkit.getScheduler().runTaskAsynchronously(DonutSMPCore.getInstance(), () -> {
         LinkedHashMap<UUID, String> players = new LinkedHashMap<>();
         if (progression != null) {
            players.putAll(progression.listAllPlayers());
         }
         if (collections != null) {
            for (Map.Entry<UUID, String> entry : collections.listAllPlayers().entrySet()) {
               players.putIfAbsent(entry.getKey(), entry.getValue());
            }
         }

         // Always include currently online players even if they have no DB row yet.
         for (Player online : Bukkit.getOnlinePlayers()) {
            players.putIfAbsent(online.getUniqueId(), online.getName());
         }

         if (players.isEmpty()) {
            Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () ->
               sender.sendMessage(LegacyColors.color("#FFAA00No players found in the database."))
            );
            return;
         }

         Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () ->
            sender.sendMessage(LegacyColors.color(
               "#AAAAAAFixing stats for #FFFFFF" + players.size()
                  + " #AAAAAAplayers from vanilla Minecraft statistics..."
            ))
         );

         int fixed = 0;
         int failed = 0;
         int index = 0;
         int total = players.size();
         for (Map.Entry<UUID, String> entry : players.entrySet()) {
            index++;
            UUID uuid = entry.getKey();
            String fallbackName = entry.getValue() == null || entry.getValue().isBlank()
               ? uuid.toString()
               : entry.getValue();
            int done = index;
            try {
               OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
               String display = offline.getName() != null && !offline.getName().isBlank()
                  ? offline.getName()
                  : fallbackName;
               SyncOutcome outcome = applyPlayer(offline, display);
               if (outcome.ok()) {
                  fixed++;
                  String detail = outcome.message();
                  Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () ->
                     sender.sendMessage(LegacyColors.color(
                        "#00FC88Fixed #FFFFFF" + display
                           + " #AAAAAA(" + done + "/" + total + ")"
                           + (detail == null || detail.isBlank() ? "" : " #7A7A7A— " + detail)
                     ))
                  );
               } else {
                  failed++;
                  String detail = outcome.message();
                  Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () ->
                     sender.sendMessage(LegacyColors.color(
                        "#FF5555Failed #FFFFFF" + display
                           + " #AAAAAA(" + done + "/" + total + ")"
                           + (detail == null || detail.isBlank() ? "" : " #7A7A7A— " + detail)
                     ))
                  );
               }
            } catch (Exception exception) {
               failed++;
               String error = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
               DonutSMPCore.getInstance().getLogger().warning(
                  "[FixStats] Failed for " + fallbackName + " (" + uuid + "): " + error
               );
               Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () ->
                  sender.sendMessage(LegacyColors.color(
                     "#FF5555Failed #FFFFFF" + fallbackName
                        + " #AAAAAA(" + done + "/" + total + ") #7A7A7A— " + error
                  ))
               );
            }
         }

         int finalFixed = fixed;
         int finalFailed = failed;
         Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () -> {
            sender.sendMessage(LegacyColors.color(
               "#00FC88Finished fixing stats for all DB players."
            ));
            sender.sendMessage(LegacyColors.color(
               "#AAAAAAFixed: #00FC88" + finalFixed
                  + " #AAAAAA| Failed: #FF5555" + finalFailed
                  + " #AAAAAA| Total: #FFFFFF" + players.size()
            ));
         });
      });
   }

   private static void fixOne(CommandSender sender, OfflinePlayer target) {
      String display = target.getName() != null ? target.getName() : target.getUniqueId().toString();
      long starsBefore = ProgressionService.getInstance() == null
         ? 0L
         : PlayerStatsMiddleware.get().getStars(target.getUniqueId());

      sender.sendMessage(LegacyColors.color(
         "#AAAAAAFixing stats for #FFFFFF" + display
            + "#AAAAAA from vanilla Minecraft statistics and saving to the database..."
      ));

      Bukkit.getScheduler().runTaskAsynchronously(DonutSMPCore.getInstance(), () -> {
         SyncOutcome outcome = applyPlayer(target, display);
         long starsAfter = ProgressionService.getInstance() == null
            ? 0L
            : PlayerStatsMiddleware.get().getStars(target.getUniqueId());

         Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () -> {
            if (!outcome.ok()) {
               sender.sendMessage(LegacyColors.color("#FF5555Failed: #FFFFFF" + outcome.message()));
               return;
            }
            sender.sendMessage(LegacyColors.color("#00FC88Fixed stats for #FFFFFF" + display + "#00FC88."));
            sender.sendMessage(LegacyColors.color(
               "#AAAAAA" + outcome.message()
                  + " #AAAAAA| Stars: #FFD700" + starsBefore + " #AAAAAA→ #FFD700" + starsAfter
            ));
            if (target instanceof Player online && online.isOnline() && online != sender) {
               online.sendMessage(LegacyColors.color(
                  "#00FC88Your progression/collection stats were rebuilt from vanilla Minecraft statistics."
               ));
            }
         });
      });
   }

   private static SyncOutcome applyPlayer(OfflinePlayer player, String fallbackName) {
      if (player == null || player.getUniqueId() == null) {
         return SyncOutcome.fail("Player unavailable.");
      }

      // Ensure OfflinePlayer has a usable name for DB rows when possible.
      if ((player.getName() == null || player.getName().isBlank()) && fallbackName != null) {
         // Can't rename OfflinePlayer; apply methods fall back to uuid string — preload via services.
      }

      StringBuilder message = new StringBuilder();
      boolean anySuccess = false;

      if (ProgressionService.getInstance() != null) {
         VanillaProgressionSync.SyncResult prog = VanillaProgressionSync.applyToDatabase(player);
         message.append(prog.message());
         anySuccess |= prog.success();
         Player online = player.getPlayer();
         if (online != null && online.isOnline()) {
            PlayerStatsMiddleware.get().notifyStarUpsIfNeeded(online.getUniqueId());
         }
      }

      if (CollectionsService.getInstance() != null) {
         VanillaCollectionsSync.SyncResult coll = VanillaCollectionsSync.applyToDatabase(player);
         if (message.length() > 0) {
            message.append(" | ");
         }
         message.append(coll.message());
         anySuccess |= coll.success();
      }

      if (!anySuccess) {
         return SyncOutcome.fail(message.length() == 0 ? "Nothing to update." : message.toString());
      }
      return SyncOutcome.ok(message.toString());
   }

   private static OfflinePlayer resolvePlayer(String input) {
      Player online = Bukkit.getPlayerExact(input);
      if (online != null) {
         return online;
      }
      for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
         if (offline.getName() != null && offline.getName().equalsIgnoreCase(input)) {
            return offline;
         }
      }
      try {
         return Bukkit.getOfflinePlayer(UUID.fromString(input));
      } catch (IllegalArgumentException ignored) {
         return Bukkit.getOfflinePlayer(input);
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1 || !sender.hasPermission(PERMISSION)) {
         return Collections.emptyList();
      }
      String prefix = args[0].toLowerCase(Locale.ROOT);
      List<String> names = new ArrayList<>();
      for (Player online : Bukkit.getOnlinePlayers()) {
         if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
            names.add(online.getName());
         }
      }
      return names;
   }

   private record SyncOutcome(boolean ok, String message) {
      static SyncOutcome ok(String message) {
         return new SyncOutcome(true, message);
      }

      static SyncOutcome fail(String message) {
         return new SyncOutcome(false, message);
      }
   }
}
