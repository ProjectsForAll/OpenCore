package skido;

import gg.drak.opendonut.libs.folialib.wrapper.task.WrappedTask;
import gg.drak.opendonut.teleport.TeleportWarmup;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Warp teleport warmup. Replaces the jar copy so duration comes from
 * {@code tpa.teleport-countdown} (0 or below = instant).
 */
public final class o0oOKo0KoOK {
   private static final Map<UUID, WrappedTask> activeCountdowns = new ConcurrentHashMap<>();
   private static final Map<UUID, Location> lastLocation = new ConcurrentHashMap<>();

   private o0oOKo0KoOK() {
   }

   public static void startWarpTeleport(Player player, String warpName, Location destination) {
      cancelCountdown(player);

      int seconds = TeleportWarmup.getSeconds();
      if (seconds <= 0) {
         finishTeleport(player, destination, warpName);
         return;
      }

      Location start = player.getLocation().clone();
      lastLocation.put(player.getUniqueId(), start);

      AtomicInteger secondsLeft = new AtomicInteger(seconds);
      AtomicBoolean finished = new AtomicBoolean(false);

      player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.0F, 2.0F);
      sendCountdown(player, secondsLeft.get());

      WrappedTask task = oOKoOoOK.getInstance().runAtEntityTimer(
         player,
         () -> tick(finished, player, start, secondsLeft, destination, warpName),
         20L,
         20L
      );
      activeCountdowns.put(player.getUniqueId(), task);
   }

   public static void cancelCountdown(Player player) {
      WrappedTask task = activeCountdowns.remove(player.getUniqueId());
      if (task != null) {
         task.cancel();
      }
      lastLocation.remove(player.getUniqueId());
   }

   public static boolean hasActiveCountdown(Player player) {
      return activeCountdowns.containsKey(player.getUniqueId());
   }

   public static void sendActionBar(Player player, String message) {
      KoOKKo0K.sendActionBar(player, message);
   }

   public static String capitalize(String input) {
      if (input == null || input.isEmpty()) {
         return input;
      }
      return Character.toUpperCase(input.charAt(0)) + input.substring(1);
   }

   private static void tick(
      AtomicBoolean finished,
      Player player,
      Location start,
      AtomicInteger secondsLeft,
      Location destination,
      String warpName
   ) {
      if (finished.get() || !player.isOnline()) {
         cancelCountdown(player);
         return;
      }

      Location current = player.getLocation();
      if (current.getWorld() == null
         || start.getWorld() == null
         || current.getBlockX() != start.getBlockX()
         || current.getBlockY() != start.getBlockY()
         || current.getBlockZ() != start.getBlockZ()) {
         cancelCountdown(player);
         player.sendMessage(oOo0o0o0KoOK.get("teleport.cancelled"));
         sendActionBar(player, oOo0o0o0KoOK.get("teleport.cancelled-actionbar"));
         player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0F, 1.0F);
         return;
      }

      int remaining = secondsLeft.decrementAndGet();
      if (remaining <= 0) {
         if (!finished.compareAndSet(false, true)) {
            return;
         }
         cancelCountdown(player);
         oOKoOoOK.getInstance().runAtLocation(destination, () -> finishTeleport(player, destination, warpName));
         return;
      }

      sendCountdown(player, remaining);
      player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.0F, 2.0F);
   }

   private static void sendCountdown(Player player, int seconds) {
      String message = oOo0o0o0KoOK.get("teleport.countdown").replace("%seconds%", String.valueOf(seconds));
      sendActionBar(player, message);
   }

   private static void finishTeleport(Player player, Location destination, String warpName) {
      player.teleportAsync(destination).thenAccept(success -> {
         if (!Boolean.TRUE.equals(success) || !player.isOnline()) {
            return;
         }
         player.playSound(destination, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
         String message = oOo0o0o0KoOK.get("teleport.teleported-warp").replace("%name%", capitalize(warpName));
         player.sendMessage(message);
         sendActionBar(player, message);
      });
   }
}
