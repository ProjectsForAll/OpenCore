package gg.drak.opendonut.back;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.staff.offline.StaffOfflineService;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.oOo0o0o0KoOK;
import skido.oOKoOoOK;

/**
 * {@code /back (<player> (target) || <n> <player> (target))}
 *
 * <p>{@code player} is whose back location is used, {@code target} is who gets
 * teleported there, and {@code n} selects how far back to go (1 = most recent).
 */
public final class BackCommand implements CommandExecutor, TabCompleter {
   public static final String OTHERS_PERMISSION = "donutback.others";
   public static final String TELEPORT_OTHERS_PERMISSION = "donutback.teleportothers";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      boolean deathBack = command.getName().equalsIgnoreCase("dback");
      String permission = deathBack ? "donutback.use.death" : "donutback.use.back";
      if (!sender.hasPermission(permission)) {
         sender.sendMessage(get("general.no-permission", "&cYou don't have permission to do this."));
         return true;
      }

      // /dback keeps its original single-location behaviour; only /back takes n.
      Arguments parsed = Arguments.parse(args, deathBack);
      if (parsed == null) {
         sender.sendMessage(get(
            "back.usage",
            "#FF5555Usage: /" + label
               + (deathBack ? " (<player> (target))" : " (<player> (target)|<n> <player> (target))")
         ));
         return true;
      }

      // Whose location we read: the named player, else the sender.
      StaffTarget source = resolve(sender, parsed.sourceName(), OTHERS_PERMISSION);
      if (source == null) {
         return true;
      }
      // Who gets moved: the named target, else the sender.
      StaffTarget destination = parsed.targetName() == null
         ? source(sender, source, parsed.sourceName())
         : resolve(sender, parsed.targetName(), TELEPORT_OTHERS_PERMISSION);
      if (destination == null) {
         return true;
      }

      // Resolving an offline player's history hits the database, so do it off-thread.
      oOKoOoOK.getInstance().runAsync(() -> {
         Location location = deathBack
            ? resolveDeath(source)
            : resolveBack(source, parsed.depth());
         Player online = destination.player().orElse(null);
         Runnable finish = () -> apply(sender, source, destination, online, location, parsed, deathBack);
         if (online == null) {
            // Queuing an offline teleport writes to the database; stay off-thread.
            finish.run();
         } else {
            // Touching a player must happen on that player's region.
            oOKoOoOK.getInstance().runAtEntity(online, finish);
         }
      });
      return true;
   }

   /**
    * When no target is named the sender is moved. That requires the sender to be
    * a player even if they read someone else's location.
    */
   private StaffTarget source(CommandSender sender, StaffTarget source, String sourceName) {
      if (sourceName == null) {
         return source;
      }
      if (!(sender instanceof Player player)) {
         sender.sendMessage(get("back.players-only", "#FF5555Only players can use this command."));
         return null;
      }
      return new StaffTarget(player, player);
   }

   private StaffTarget resolve(CommandSender sender, String name, String othersPermission) {
      if (name == null) {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(get("back.players-only", "#FF5555Only players can use this command."));
            return null;
         }
         return new StaffTarget(player, player);
      }

      boolean self = sender instanceof Player player && player.getName().equalsIgnoreCase(name);
      if (!self && !sender.hasPermission(othersPermission)) {
         sender.sendMessage(get("general.no-permission", "&cYou don't have permission to do this."));
         return null;
      }

      StaffTarget target = StaffSupport.resolvePlayer(name).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return null;
      }
      return target;
   }

   /**
    * Always reads through {@link BackLocationManager#loadHistory}, which falls
    * back to the database. Hydration is asynchronous, so an online player who
    * just joined may not have their history cached yet.
    */
   private Location resolveBack(StaffTarget source, int depth) {
      List<StoredLocation> history = BackLocationManager.getInstance().loadHistory(source.uuid());
      if (depth < 1 || depth > history.size()) {
         return null;
      }
      return history.get(depth - 1).toLocation().orElse(null);
   }

   private Location resolveDeath(StaffTarget source) {
      BackLocationManager manager = BackLocationManager.getInstance();
      Location cached = manager.getDeathLocation(source.uuid());
      if (cached != null) {
         return cached;
      }
      return manager.repository()
         .load(source.uuid(), PlayerLocationRepository.Kind.DEATH)
         .orElse(null);
   }

   /**
    * Runs on the destination player's entity region when they are online, and on
    * an async thread when they are not, because queuing an offline teleport
    * writes to the database. Nothing here may be main-thread-only.
    */
   private void apply(
      CommandSender sender,
      StaffTarget source,
      StaffTarget destination,
      Player online,
      Location location,
      Arguments parsed,
      boolean deathBack
   ) {
      if (location == null) {
         sender.sendMessage(get(
            deathBack ? "back.no-death-location" : "back.no-location",
            deathBack
               ? "#FF5555That player has no death location to return to."
               : "#FF5555That player has no location to go back to."
         ));
         return;
      }
      if (location.getWorld() == null) {
         sender.sendMessage(get("back.world-unavailable", "#FF5555That world is not loaded."));
         return;
      }

      BackLocationManager manager = BackLocationManager.getInstance();
      boolean selfBack = parsed.sourceName() == null && parsed.targetName() == null;

      if (online == null || !online.isOnline()) {
         // Offline destination: queue it so the move lands when they next join.
         StaffOfflineService offlineService = StaffOfflineService.getInstance();
         if (offlineService == null || !offlineService.teleportOffline(destination, location)) {
            sender.sendMessage(get("back.offline-failed", "#FF5555Unable to queue that teleport."));
            return;
         }
         StaffSupport.sendOfflineApplied(sender, destination.name());
         return;
      }

      // Only a plain self-/back consumes the entry, so /back twice returns you.
      if (selfBack) {
         if (deathBack) {
            manager.clearDeathLocation(source.uuid());
         } else {
            manager.setPreviousLocation(source.uuid(), online.getLocation());
         }
      } else {
         manager.setPreviousLocation(destination.uuid(), online.getLocation());
      }

      manager.markIgnoreNextTeleport(destination.uuid());
      oOKoOoOK.getInstance().teleportAsync(online, location);

      if (selfBack) {
         online.sendMessage(get(
            deathBack ? "back.teleported-death" : "back.teleported",
            deathBack
               ? "#00FC88Teleported to your last death location."
               : "#00FC88Teleported to your previous location."
         ));
         return;
      }

      online.sendMessage(LegacyColors.color(
         "#00FC88You were teleported to #38C1FC" + source.name() + "#00FC88's previous location."
      ));
      if (!sender.equals(online)) {
         sender.sendMessage(LegacyColors.color(
            "#00FC88Teleported #38C1FC" + destination.name()
               + "#00FC88 to #38C1FC" + source.name() + "#00FC88's previous location."
         ));
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      boolean deathBack = command.getName().equalsIgnoreCase("dback");
      boolean canTargetOthers = sender.hasPermission(OTHERS_PERMISSION)
         || sender.hasPermission(TELEPORT_OTHERS_PERMISSION);

      // Depth works without any others-permission, so suggest it regardless.
      if (!deathBack && args.length == 1) {
         List<String> suggestions = new ArrayList<>();
         for (String depth : depths()) {
            if (depth.startsWith(args[0])) {
               suggestions.add(depth);
            }
         }
         if (canTargetOthers) {
            suggestions.addAll(StaffSupport.tabCompletePlayerNames(sender, args[0]));
         }
         return suggestions;
      }
      if (!canTargetOthers) {
         return Collections.emptyList();
      }

      // Depth only leads the arguments for /back, never /dback.
      boolean depthLed = !deathBack && args.length > 0 && isNumeric(args[0]);
      int nameIndex = depthLed ? args.length - 2 : args.length - 1;
      if (nameIndex == 0 || nameIndex == 1) {
         return StaffSupport.tabCompletePlayerNames(sender, args[args.length - 1]);
      }
      return Collections.emptyList();
   }

   private static List<String> depths() {
      List<String> depths = new ArrayList<>();
      for (int depth = 1; depth <= BackLocationManager.historySize(); depth++) {
         depths.add(Integer.toString(depth));
      }
      return depths;
   }

   private static boolean isNumeric(String value) {
      return parseDepth(value).isPresent();
   }

   private static Optional<Integer> parseDepth(String value) {
      try {
         int parsed = Integer.parseInt(value);
         return parsed >= 1 ? Optional.of(parsed) : Optional.empty();
      } catch (NumberFormatException exception) {
         return Optional.empty();
      }
   }

   private static String get(String key, String fallback) {
      try {
         return oOo0o0o0KoOK.get(key, fallback);
      } catch (Throwable ignored) {
         return LegacyColors.color(fallback);
      }
   }

   /** Parsed form of {@code (<player> (target) || <n> <player> (target))}. */
   private record Arguments(int depth, String sourceName, String targetName) {
      /** Null when the arguments do not fit the grammar. */
      static Arguments parse(String[] args, boolean deathBack) {
         int index = 0;
         int depth = 1;

         if (!deathBack && args.length > 0) {
            Optional<Integer> parsed = parseDepth(args[0]);
            if (parsed.isPresent()) {
               depth = Math.min(parsed.get(), BackLocationManager.historySize());
               index = 1;
            }
         }

         int remaining = args.length - index;
         if (remaining < 0 || remaining > 2) {
            return null;
         }
         String sourceName = remaining >= 1 ? args[index] : null;
         String targetName = remaining == 2 ? args[index + 1] : null;
         return new Arguments(depth, sourceName, targetName);
      }
   }
}
