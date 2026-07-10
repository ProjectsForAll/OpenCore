package skido;

import gg.drak.opendonut.libs.folialib.wrapper.task.WrappedTask;
import gg.drak.opendonut.teleport.TeleportWarmup;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Same-server TPA teleport warmup. Replaces the jar copy so duration comes from
 * {@code tpa.teleport-countdown} (0 or below = instant).
 */
public final class o0oOoOo0oOK {
   private final Player player;
   private final Location from;
   private final Location to;
   private int seconds;
   private WrappedTask task;

   public o0oOoOo0oOK(Player player, Location destination) {
      this.player = player;
      this.to = destination.clone();
      this.from = player.getLocation().clone();
      this.seconds = TeleportWarmup.getSeconds();
      player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.0F, 2.0F);
   }

   public void start() {
      if (seconds <= 0) {
         teleportNow();
         return;
      }

      sendCountdown();
      task = oOKoOoOK.getInstance().runAtEntityTimer(player, this::tick, 20L, 20L);
   }

   public void cancel() {
      if (task != null) {
         task.cancel();
         task = null;
      }
   }

   private void tick() {
      if (!player.isOnline()) {
         cancel();
         return;
      }

      Location current = player.getLocation();
      if (current.getWorld() == null
         || from.getWorld() == null
         || !current.getWorld().equals(from.getWorld())
         || current.distanceSquared(from) > 0.5D) {
         KoOKKo0K.sendActionBarAndChat(player, oOo0o0o0KoOK.get("teleport.cancelled"));
         player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0F, 1.0F);
         cancel();
         return;
      }

      seconds--;
      if (seconds <= 0) {
         teleportNow();
         cancel();
         return;
      }

      sendCountdown();
      player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.0F, 2.0F);
   }

   private void sendCountdown() {
      String message = oOo0o0o0KoOK.get("teleport.countdown").replace("%seconds%", String.valueOf(seconds));
      KoOKKo0K.sendActionBar(player, message);
   }

   private void teleportNow() {
      oOKoOoOK.getInstance().teleportAsync(player, to, () -> {
         if (player.isOnline()) {
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
         }
      });
   }
}
