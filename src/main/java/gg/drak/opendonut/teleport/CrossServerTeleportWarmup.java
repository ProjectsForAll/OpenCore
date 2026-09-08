package gg.drak.opendonut.teleport;

import gg.drak.opendonut.libs.folialib.wrapper.task.WrappedTask;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.ChatText;
import skido.o0KoOoOKoOK;
import skido.o0o0o0K;
import skido.oOKo0oOK;
import skido.oOKoOoOK;
import skido.oOo0o0o0KoOK;
import skido.oOo0oOoOK;

/**
 * Cross-server TPA/spawn warmup that honors {@code tpa.teleport-countdown}.
 */
public final class CrossServerTeleportWarmup {
   private static final String TPA_TELEPORT_CHANNEL = "donutsmpcore:tpa_teleport";
   private static final Method TPA_PUBLISH = findMethod(oOo0oOoOK.class, "publish", String.class, oOKo0oOK.class);
   private static final Method SPAWN_PUBLISH = findMethod(o0o0o0K.class, "publish", o0KoOoOKoOK.class);

   private CrossServerTeleportWarmup() {
   }

   public static void startTpaTransfer(
      oOo0oOoOK manager,
      Player player,
      String targetServer,
      String worldName,
      double x,
      double y,
      double z,
      float yaw,
      float pitch
   ) {
      int seconds = TeleportWarmup.getSeconds();
      if (seconds <= 0) {
         completeTpaTransfer(manager, player, targetServer, worldName, x, y, z, yaw, pitch);
         return;
      }

      Location start = player.getLocation().clone();
      player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0F, 1.0F);
      AtomicInteger remaining = new AtomicInteger(seconds);
      AtomicReference<WrappedTask> taskRef = new AtomicReference<>();
      sendCountdown(player, remaining.get());

      WrappedTask task = oOKoOoOK.getInstance().runAtEntityTimer(player, () -> {
         if (!player.isOnline()) {
            cancel(taskRef);
            return;
         }

         Location current = player.getLocation();
         if (current.getWorld() == null
            || start.getWorld() == null
            || !current.getWorld().equals(start.getWorld())
            || current.distanceSquared(start) > 0.5D) {
            ChatText.sendActionBarAndChat(player, oOo0o0o0KoOK.get("teleport.cancelled"));
            cancel(taskRef);
            return;
         }

         int left = remaining.decrementAndGet();
         if (left <= 0) {
            cancel(taskRef);
            completeTpaTransfer(manager, player, targetServer, worldName, x, y, z, yaw, pitch);
            return;
         }

         sendCountdown(player, left);
         player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.0F, 2.0F);
      }, 20L, 20L);
      taskRef.set(task);
   }

   public static void startSpawnTransfer(o0o0o0K manager, Player player, String targetServer, o0KoOoOKoOK message) {
      int seconds = TeleportWarmup.getSeconds();
      if (seconds <= 0) {
         completeSpawnTransfer(manager, player, targetServer, message);
         return;
      }

      Location start = player.getLocation().clone();
      player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0F, 1.0F);
      AtomicInteger remaining = new AtomicInteger(seconds);
      AtomicReference<WrappedTask> taskRef = new AtomicReference<>();
      sendCountdown(player, remaining.get());

      WrappedTask task = oOKoOoOK.getInstance().runAtEntityTimer(player, () -> {
         if (!player.isOnline()) {
            cancel(taskRef);
            return;
         }

         Location current = player.getLocation();
         if (current.getWorld() == null
            || start.getWorld() == null
            || !current.getWorld().equals(start.getWorld())
            || current.getBlockX() != start.getBlockX()
            || current.getBlockY() != start.getBlockY()
            || current.getBlockZ() != start.getBlockZ()) {
            ChatText.sendActionBarAndChat(player, oOo0o0o0KoOK.get("teleport.cancelled"));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0F, 1.0F);
            cancel(taskRef);
            return;
         }

         int left = remaining.decrementAndGet();
         if (left <= 0) {
            cancel(taskRef);
            completeSpawnTransfer(manager, player, targetServer, message);
            return;
         }

         sendCountdown(player, left);
         player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.0F, 2.0F);
      }, 20L, 20L);
      taskRef.set(task);
   }

   private static void completeTpaTransfer(
      oOo0oOoOK manager,
      Player player,
      String targetServer,
      String worldName,
      double x,
      double y,
      double z,
      float yaw,
      float pitch
   ) {
      oOKo0oOK message = new oOKo0oOK(oOKo0oOK.K.TELEPORT_PENDING, manager.getServerId())
         .target(player.getUniqueId(), player.getName())
         .targetServer(targetServer)
         .location(worldName, x, y, z, yaw, pitch);
      invoke(TPA_PUBLISH, manager, TPA_TELEPORT_CHANNEL, message);
      player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
      oOKoOoOK.getInstance().runLater(() -> manager.sendToServer(player, targetServer), 5L);
   }

   private static void completeSpawnTransfer(o0o0o0K manager, Player player, String targetServer, o0KoOoOKoOK message) {
      invoke(SPAWN_PUBLISH, manager, message);
      player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
      oOKoOoOK.getInstance().runAtEntityLater(player, () -> manager.sendToServer(player, targetServer), 5L);
   }

   private static void sendCountdown(Player player, int seconds) {
      String text = oOo0o0o0KoOK.get("teleport.countdown").replace("%seconds%", String.valueOf(seconds));
      ChatText.sendActionBar(player, text);
   }

   private static void cancel(AtomicReference<WrappedTask> taskRef) {
      WrappedTask task = taskRef.getAndSet(null);
      if (task != null) {
         task.cancel();
      }
   }

   private static Method findMethod(Class<?> type, String name, Class<?>... parameterTypes) {
      try {
         Method method = type.getDeclaredMethod(name, parameterTypes);
         method.setAccessible(true);
         return method;
      } catch (ReflectiveOperationException exception) {
         throw new IllegalStateException("Missing " + type.getName() + "#" + name, exception);
      }
   }

   private static void invoke(Method method, Object target, Object... args) {
      try {
         method.invoke(target, args);
      } catch (ReflectiveOperationException exception) {
         throw new IllegalStateException("Failed to invoke " + method.getName(), exception);
      }
   }
}
