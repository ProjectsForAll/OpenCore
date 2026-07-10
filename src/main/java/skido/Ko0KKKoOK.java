package skido;

import gg.drak.opendonut.libs.folialib.wrapper.task.WrappedTask;
import gg.drak.opendonut.teleport.TeleportWarmup;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Home teleport warmup. Replaces the jar copy so duration comes from
 * {@code tpa.teleport-countdown} (0 or below = instant).
 */
public final class Ko0KKKoOK {
   private static final Map<UUID, Ko0KKKoOK> activeTasks = new ConcurrentHashMap<>();

   private final Player player;
   private final Location target;
   private final Location startLocation;
   private int timeLeft;
   private WrappedTask task;

   private Ko0KKKoOK(Player player, Location target, int seconds) {
      this.player = player;
      this.target = target;
      this.startLocation = player.getLocation().clone();
      this.timeLeft = seconds;
      sendCountdown();
      this.task = oOKoOoOK.getInstance().runAtEntityTimer(player, this::tick, 20L, 20L);
      activeTasks.put(player.getUniqueId(), this);
   }

   public static void start(Player player, Location target) {
      cancel(player);
      int seconds = TeleportWarmup.getSeconds();
      if (seconds <= 0) {
         finish(player, target);
         return;
      }
      new Ko0KKKoOK(player, target, seconds);
   }

   public static void cancel(Player player) {
      Ko0KKKoOK active = activeTasks.remove(player.getUniqueId());
      if (active != null) {
         active.cancelTaskOnly();
      }
   }

   public static boolean isTeleporting(Player player) {
      return activeTasks.containsKey(player.getUniqueId());
   }

   private static void finish(Player player, Location target) {
      o0oOoOoOK.preloadAndTeleport(player, target);
      String message = oOo0o0o0KoOK.get("teleport.teleported-home");
      player.sendMessage(message);
      o0Ko0oOK.sendActionBar(player, message);
   }

   private void tick() {
      if (!player.isOnline()) {
         cancel();
         return;
      }

      Location current = player.getLocation();
      if (current.getWorld() == null
         || startLocation.getWorld() == null
         || !current.getWorld().equals(startLocation.getWorld())
         || current.distanceSquared(startLocation) > 0.5D) {
         cancelWithMessage(oOo0o0o0KoOK.get("teleport.cancelled"));
         return;
      }

      timeLeft--;
      if (timeLeft <= 0) {
         finish(player, target);
         cancel();
         return;
      }

      sendCountdown();
   }

   private void sendCountdown() {
      String countdown = oOo0o0o0KoOK.get("teleport.countdown").replace("%seconds%", String.valueOf(timeLeft));
      o0Ko0oOK.sendActionBar(player, countdown);
   }

   private void cancelWithMessage(String message) {
      player.sendMessage(message);
      o0Ko0oOK.sendActionBar(player, oOo0o0o0KoOK.get("teleport.cancelled-actionbar"));
      player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0F, 1.0F);
      cancel();
   }

   private void cancel() {
      cancelTaskOnly();
      activeTasks.remove(player.getUniqueId(), this);
   }

   private void cancelTaskOnly() {
      if (task != null) {
         task.cancel();
         task = null;
      }
   }
}
