package gg.drak.opendonut.staff;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.util.PlayerTabCompletion;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import skido.oOo0o0o0KoOK;

public final class StaffSupport {
   private StaffSupport() {
   }

   public static boolean requirePlayer(CommandSender sender) {
      if (sender instanceof Player) {
         return true;
      }
      sender.sendMessage(StaffMessages.get("staff.players-only", "#FF5555Only players can use this command."));
      return false;
   }

   public static boolean hasPermission(CommandSender sender, String permission) {
      if (sender.hasPermission(permission)) {
         return true;
      }
      sender.sendMessage(StaffMessages.noPermission());
      return false;
   }

   static Optional<Player> findOnlinePlayer(String name) {
      Player player = Bukkit.getPlayer(name);
      if (player == null || !player.isOnline()) {
         return Optional.empty();
      }
      return Optional.of(player);
   }

   public static Optional<StaffTarget> resolvePlayer(String name) {
      if (name == null || name.isBlank()) {
         return Optional.empty();
      }

      Player online = Bukkit.getPlayer(name);
      if (online != null && online.isOnline()) {
         return Optional.of(new StaffTarget(online, online));
      }

      OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
      if (!offline.hasPlayedBefore() && !offline.isOnline()) {
         return Optional.empty();
      }
      return Optional.of(new StaffTarget(offline, offline.isOnline() ? offline.getPlayer() : null));
   }

   public static Optional<StaffTarget> resolveTarget(CommandSender sender, String name, boolean othersPermission) {
      if (name == null || name.isBlank()) {
         return Optional.empty();
      }
      if (sender instanceof Player player && player.getName().equalsIgnoreCase(name)) {
         return Optional.of(new StaffTarget(player, player));
      }
      if (!othersPermission) {
         sender.sendMessage(StaffMessages.noPermission());
         return Optional.empty();
      }
      return resolvePlayer(name);
   }

   public static void sendInvalidPlayer(CommandSender sender) {
      sender.sendMessage(StaffMessages.invalidPlayer());
   }

   public static void sendOfflineApplied(CommandSender sender, String playerName) {
      sender.sendMessage(StaffSupport.replace(
         StaffMessages.get("staff.offline-applied", "#AAAAAAChanges for offline player #38C1FC%player%#AAAAAA will apply when they join."),
         "%player%",
         playerName
      ));
   }

   public static void teleport(Player player, Location location) {
      skido.oOKoOoOK.getInstance().teleportAsync(player, location);
   }

   /** Permission node that grants persistent staff flight. */
   public static final String FLY_PERMISSION = "donutsmpcore.staff.fly";

   /**
    * Players currently granted staff flight. Bukkit's {@code allowFlight} flag
    * cannot be used as the source of truth because other features write it too
    * (the lobby double jump grants it on the ground, and creative/spectator have
    * it set unconditionally), so toggling off it would read another system's
    * state. This set is owned solely by staff flight.
    */
   private static final Set<UUID> FLYING_PLAYERS = ConcurrentHashMap.newKeySet();

   /** Whether staff flight is currently granted to this player. */
   public static boolean hasStaffFlight(Player player) {
      return FLYING_PLAYERS.contains(player.getUniqueId());
   }

   /** Drops tracking for a player that is leaving. */
   public static void forgetStaffFlight(Player player) {
      FLYING_PLAYERS.remove(player.getUniqueId());
   }

   /** Records staff-flight intent without touching the live flight flags. */
   public static void trackStaffFlight(Player player, boolean enabled) {
      if (enabled) {
         FLYING_PLAYERS.add(player.getUniqueId());
      } else {
         FLYING_PLAYERS.remove(player.getUniqueId());
      }
   }

   /**
    * Game modes that fly on their own. Their flight flags are managed by the
    * server, so staff flight state must never be forced onto them.
    */
   public static boolean isSelfFlyingGameMode(Player player) {
      GameMode mode = player.getGameMode();
      return mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR;
   }

   /**
    * Applies flight to a live player. {@code airborne} is only honoured when
    * flight is allowed; clearing always drops the player out of the air first so
    * a stale flying flag cannot survive.
    */
   public static void applyFlightState(Player player, boolean enabled, boolean airborne) {
      if (enabled) {
         FLYING_PLAYERS.add(player.getUniqueId());
         player.setAllowFlight(true);
         player.setFlying(airborne);
         return;
      }
      FLYING_PLAYERS.remove(player.getUniqueId());
      player.setFlying(false);
      player.setAllowFlight(false);
   }

   /**
    * Reconciles a live player's flight with the persisted state, used on join and
    * on world change. Creative and spectator players are left untouched because
    * their flight is not ours to manage. Otherwise flight is granted only when the
    * player both still holds the permission and has it enabled in the database;
    * any other case explicitly clears the flags so a leftover vanilla
    * {@code abilities.mayfly}/{@code flying} NBT value cannot stick.
    */
   public static void reconcileFlightState(Player player, boolean persistedEnabled) {
      boolean allowed = persistedEnabled && player.hasPermission(FLY_PERMISSION);
      if (isSelfFlyingGameMode(player)) {
         // Their flight is the game mode's, not ours; just mirror the stored intent.
         trackStaffFlight(player, allowed);
         return;
      }
      applyFlightState(player, allowed, allowed);
   }

   public static List<String> tabCompletePlayerNames(CommandSender sender, String prefix) {
      return PlayerTabCompletion.onlineNames(prefix);
   }

   static String color(String message) {
      return LegacyColors.color(message);
   }

   static String getMessage(String key, String fallback) {
      try {
         return oOo0o0o0KoOK.get(key, fallback);
      } catch (Throwable ignored) {
         return LegacyColors.color(fallback);
      }
   }

   public static String replace(String message, String placeholder, String value) {
      return message.replace(placeholder, value);
   }
}
