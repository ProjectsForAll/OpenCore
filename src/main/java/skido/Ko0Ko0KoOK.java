package skido;

import gg.drak.opendonut.libs.folialib.wrapper.task.WrappedTask;
import gg.drak.opendonut.teleport.TeleportWarmup;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Same-server spawn teleport warmup. Replaces the jar copy so duration comes from
 * {@code tpa.teleport-countdown} (0 or below = instant). Staff with
 * {@code donutsmpcore.spawn.bypass} still skip the warmup.
 */
public final class Ko0Ko0KoOK {
   private static final String BYPASS_PERMISSION = "donutsmpcore.spawn.bypass";

   private final Player player;
   private final Location from;
   private final Location destination;
   private int seconds;
   private WrappedTask task;

   public Ko0Ko0KoOK(Player player, KKo0K spawn) {
      this.player = player;
      this.from = player.getLocation().clone();
      this.destination = spawn.getLocation().clone();
      this.seconds = TeleportWarmup.getSeconds();
   }

   public void start() {
      if (player.hasPermission(BYPASS_PERMISSION) || seconds <= 0) {
         teleportDirect();
         KoOKKo0K.sendActionBar(player, oOo0o0o0KoOK.get("teleport.teleported-spawn-instant"));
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
         teleportSafely();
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

   private void teleportDirect() {
      oOKoOoOK.getInstance().teleportAsync(player, destination);
   }

   private void teleportSafely() {
      oOKoOoOK.getInstance().runAtLocation(destination, () -> {
         Location safe = findSafeLocation(destination);
         if (safe == null) {
            safe = destination.clone();
         } else {
            safe.setYaw(destination.getYaw());
            safe.setPitch(destination.getPitch());
         }
         oOKoOoOK.getInstance().teleportAsync(player, safe);
         oOKoOoOK.getInstance().runAtEntity(player, () -> {
            if (!player.isOnline()) {
               return;
            }
            KoOKKo0K.sendActionBarAndChat(player, oOo0o0o0KoOK.get("teleport.teleported-spawn"));
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
         });
      });
   }

   private Location findSafeLocation(Location origin) {
      if (origin.getWorld() == null) {
         return null;
      }
      int x = origin.getBlockX();
      int z = origin.getBlockZ();
      int startY = origin.getBlockY();
      int maxY = Math.min(origin.getWorld().getMaxHeight() - 2, startY + 8);
      int minY = Math.max(origin.getWorld().getMinHeight() + 1, startY - 8);

      Location atOrigin = checkLocation(origin.getWorld(), x, startY, z);
      if (atOrigin != null) {
         return atOrigin;
      }
      for (int y = startY + 1; y <= maxY; y++) {
         Location found = checkLocation(origin.getWorld(), x, y, z);
         if (found != null) {
            return found;
         }
      }
      for (int y = startY - 1; y >= minY; y--) {
         Location found = checkLocation(origin.getWorld(), x, y, z);
         if (found != null) {
            return found;
         }
      }
      return null;
   }

   private Location checkLocation(org.bukkit.World world, int x, int y, int z) {
      org.bukkit.block.Block ground = world.getBlockAt(x, y - 1, z);
      org.bukkit.block.Block feet = world.getBlockAt(x, y, z);
      org.bukkit.block.Block head = world.getBlockAt(x, y + 1, z);
      if (!isSolidGround(ground) || !isPassable(feet) || !isPassable(head)) {
         return null;
      }
      return new Location(world, x + 0.5D, y, z + 0.5D);
   }

   private boolean isSolidGround(org.bukkit.block.Block block) {
      org.bukkit.Material type = block.getType();
      return type.isSolid()
         && type != org.bukkit.Material.LAVA
         && type != org.bukkit.Material.FIRE
         && type != org.bukkit.Material.CACTUS
         && type != org.bukkit.Material.MAGMA_BLOCK
         && type != org.bukkit.Material.CAMPFIRE
         && type != org.bukkit.Material.SOUL_CAMPFIRE
         && type != org.bukkit.Material.SWEET_BERRY_BUSH
         && type != org.bukkit.Material.WITHER_ROSE
         && type != org.bukkit.Material.POWDER_SNOW;
   }

   private boolean isPassable(org.bukkit.block.Block block) {
      org.bukkit.Material type = block.getType();
      if (type == org.bukkit.Material.LAVA
         || type == org.bukkit.Material.FIRE
         || type == org.bukkit.Material.SWEET_BERRY_BUSH
         || type == org.bukkit.Material.WITHER_ROSE
         || type == org.bukkit.Material.POWDER_SNOW) {
         return false;
      }
      return !type.isSolid() || isPassableBlock(type);
   }

   private boolean isPassableBlock(org.bukkit.Material type) {
      String name = type.name();
      return type == org.bukkit.Material.TALL_GRASS
         || type == org.bukkit.Material.SHORT_GRASS
         || type == org.bukkit.Material.FERN
         || type == org.bukkit.Material.LARGE_FERN
         || type == org.bukkit.Material.DEAD_BUSH
         || type == org.bukkit.Material.SEAGRASS
         || type == org.bukkit.Material.TALL_SEAGRASS
         || type == org.bukkit.Material.VINE
         || type == org.bukkit.Material.SNOW
         || name.endsWith("_CARPET")
         || name.endsWith("_SIGN")
         || name.contains("BUTTON")
         || name.contains("PRESSURE_PLATE")
         || name.contains("TORCH")
         || name.contains("BANNER");
   }
}
