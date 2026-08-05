package gg.drak.opendonut.staff.offline;

import gg.drak.opendonut.staff.GodCommand;
import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class StaffOfflineService {
   private static StaffOfflineService instance;

   private final StaffOfflineStateRepository repository;

   public StaffOfflineService(JavaPlugin plugin) {
      this.repository = new StaffOfflineStateRepository();
      instance = this;
      plugin.getServer().getPluginManager().registerEvents(new StaffOfflineJoinListener(this), plugin);
   }

   public static StaffOfflineService getInstance() {
      return instance;
   }

   public StaffOfflineStateRepository repository() {
      return repository;
   }

   public boolean toggleGod(StaffTarget target) {
      boolean enabled = !repository.loadGodMode(target.uuid()).orElse(false);
      repository.saveGodMode(target.uuid(), enabled);
      if (target.isOnline()) {
         GodCommand.applyGodState(target.player().orElseThrow(), enabled);
      }
      return enabled;
   }

   /** Clears persisted god mode so it does not return on the next join. */
   public void clearGodOnQuit(Player player) {
      repository.saveGodMode(player.getUniqueId(), false);
      GodCommand.applyGodState(player, false);
   }

   public boolean toggleFly(StaffTarget target) {
      boolean enabled = !repository.loadFlyEnabled(target.uuid()).orElse(false);
      repository.saveFlyEnabled(target.uuid(), enabled);
      target.player().ifPresent(player -> StaffSupport.applyFlightState(player, enabled));
      return enabled;
   }

   public void setFlySpeed(StaffTarget target, float speed) {
      repository.saveFlySpeed(target.uuid(), speed);
      target.player().ifPresent(player -> player.setFlySpeed(speed));
   }

   public void setGamemode(StaffTarget target, GameMode gameMode) {
      repository.saveGamemode(target.uuid(), gameMode.getValue());
      if (target.isOnline()) {
         target.player().ifPresent(player -> player.setGameMode(gameMode));
         return;
      }
      OfflinePlayerDataService.setGamemode(target.uuid(), target.name(), gameMode);
   }

   public void heal(StaffTarget target) {
      if (target.isOnline()) {
         Player player = target.player().orElseThrow();
         double maxHealth = player.getAttribute(Attribute.MAX_HEALTH) != null
            ? player.getAttribute(Attribute.MAX_HEALTH).getValue()
            : 20.0D;
         player.setHealth(maxHealth);
         player.setFireTicks(0);
         try {
            player.setVisualFire(false);
         } catch (NoSuchMethodError ignored) {
            // Older API without visual-fire control.
         }
         player.setFoodLevel(20);
         player.setSaturation(20.0F);
         return;
      }
      if (!OfflinePlayerDataService.heal(target.uuid(), target.name())) {
         repository.queueHealOnJoin(target.uuid());
      }
      if (!OfflinePlayerDataService.feed(target.uuid(), target.name())) {
         repository.queueFeedOnJoin(target.uuid());
      }
   }

   public void feed(StaffTarget target) {
      if (target.isOnline()) {
         Player player = target.player().orElseThrow();
         player.setFoodLevel(20);
         player.setSaturation(20.0F);
         return;
      }
      if (!OfflinePlayerDataService.feed(target.uuid(), target.name())) {
         repository.queueFeedOnJoin(target.uuid());
      }
   }

   public void restoreAir(StaffTarget target) {
      if (target.isOnline()) {
         Player player = target.player().orElseThrow();
         player.setRemainingAir(player.getMaximumAir());
         return;
      }
      if (!OfflinePlayerDataService.restoreAir(target.uuid(), target.name())) {
         repository.queueAirOnJoin(target.uuid());
      }
   }

   public void extinguish(StaffTarget target) {
      if (target.isOnline()) {
         Player player = target.player().orElseThrow();
         player.setFireTicks(0);
         try {
            player.setVisualFire(false);
         } catch (NoSuchMethodError ignored) {
            // Older API without visual-fire control.
         }
         return;
      }
      OfflinePlayerDataService.extinguish(target.uuid(), target.name());
   }

   public Optional<Location> resolveLocation(StaffTarget target) {
      if (target.isOnline()) {
         return target.player().map(Player::getLocation);
      }
      return OfflinePlayerDataService.getLastLocation(target.uuid(), target.name());
   }

   public boolean teleportOffline(StaffTarget target, Location location) {
      if (target.isOnline()) {
         StaffSupport.teleport(target.player().orElseThrow(), location);
         return true;
      }
      if (OfflinePlayerDataService.setLastLocation(target.uuid(), target.name(), location)) {
         return true;
      }
      repository.savePendingTeleport(target.uuid(), new StaffOfflineStateRepository.PendingTeleport(
         location.getWorld().getName(),
         location.getX(),
         location.getY(),
         location.getZ(),
         location.getYaw(),
         location.getPitch()
      ));
      return true;
   }

   public void applyOnJoin(Player player) {
      UUID uuid = player.getUniqueId();

      // Always sync (including false) so a leftover Invulnerable NBT flag
      // from a previous session cannot stick after god was turned off.
      GodCommand.applyGodState(player, repository.loadGodMode(uuid).orElse(false));

      repository.loadFlyEnabled(uuid).ifPresent(enabled ->
         StaffSupport.applyFlightState(player, enabled)
      );

      repository.loadFlySpeed(uuid).ifPresent(player::setFlySpeed);

      repository.loadGamemode(uuid).ifPresent(value -> {
         GameMode mode = GameMode.getByValue(value);
         if (mode != null) {
            player.setGameMode(mode);
         }
      });

      StaffOfflineStateRepository.JoinFlags flags = repository.loadJoinFlags(uuid);
      if (flags.heal()) {
         double maxHealth = player.getAttribute(Attribute.MAX_HEALTH) != null
            ? player.getAttribute(Attribute.MAX_HEALTH).getValue()
            : 20.0D;
         player.setHealth(maxHealth);
         player.setFireTicks(0);
      }
      if (flags.feed()) {
         player.setFoodLevel(20);
         player.setSaturation(20.0F);
      }
      if (flags.air()) {
         player.setRemainingAir(player.getMaximumAir());
      }
      if (flags.any()) {
         repository.clearJoinFlags(uuid);
      }

      StaffOfflineStateRepository.PendingTeleport pending = repository.loadPendingTeleport(uuid);
      if (pending.isPresent()) {
         WorldLookup.applyPendingTeleport(player, pending);
         repository.clearPendingTeleport(uuid);
      }
   }

   private static final class WorldLookup {
      private static void applyPendingTeleport(Player player, StaffOfflineStateRepository.PendingTeleport pending) {
         Location location = new Location(
            Bukkit.getWorld(pending.world()),
            pending.x(),
            pending.y(),
            pending.z(),
            pending.yaw(),
            pending.pitch()
         );
         if (location.getWorld() != null) {
            StaffSupport.teleport(player, location);
         }
      }
   }
}
