package gg.drak.opendonut.staff.offline;

import gg.drak.opendonut.back.BackLocationManager;
import gg.drak.opendonut.back.PlayerLocationRepository;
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
import skido.oOKoOoOK;

public final class StaffOfflineService {
   private static StaffOfflineService instance;

   private final JavaPlugin plugin;
   private final StaffOfflineStateRepository repository;

   public StaffOfflineService(JavaPlugin plugin) {
      this.plugin = plugin;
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
      UUID uuid = player.getUniqueId();
      GodCommand.applyGodState(player, false);
      runAsync(() -> repository.saveGodMode(uuid, false));
   }

   private void runAsync(Runnable task) {
      oOKoOoOK folia = oOKoOoOK.getInstance();
      if (folia != null) {
         folia.runAsync(task);
      } else {
         this.plugin.getServer().getScheduler().runTaskAsynchronously(this.plugin, task);
      }
   }

   /**
    * Toggles flight. For an online player the live {@code allowFlight} flag is the
    * source of truth so the toggle always matches what the player currently has,
    * even if something else changed it since the value was persisted. Offline
    * players fall back to the stored value and apply on their next join.
    */
   public boolean toggleFly(StaffTarget target) {
      UUID uuid = target.uuid();
      Player online = target.player().orElse(null);

      boolean current = online != null
         ? StaffSupport.hasStaffFlight(online)
         : repository.loadFlyEnabled(uuid).orElse(false);
      boolean enabled = !current;

      if (online != null) {
         // Creative and spectator fly by game mode; record the intent for when
         // they return to a mode where it matters, but leave the live flags alone.
         if (StaffSupport.isSelfFlyingGameMode(online)) {
            StaffSupport.trackStaffFlight(online, enabled);
         } else {
            StaffSupport.applyFlightState(online, enabled, enabled);
         }
         runAsync(() -> repository.saveFlyEnabled(uuid, enabled));
      } else {
         repository.saveFlyEnabled(uuid, enabled);
      }
      return enabled;
   }

   /**
    * Persists flight on quit. A player standing on the ground is stored as
    * disabled so they do not come back airborne after logging out on foot;
    * only a player who logs out actually flying keeps it for the next join.
    * Creative and spectator players fly by game mode, so their state is left
    * alone rather than being recorded as staff flight.
    */
   public void saveFlyOnQuit(Player player) {
      if (StaffSupport.isSelfFlyingGameMode(player)) {
         StaffSupport.forgetStaffFlight(player);
         return;
      }
      UUID uuid = player.getUniqueId();
      boolean enabled = StaffSupport.hasStaffFlight(player) && player.isFlying() && !player.isOnGround();
      StaffSupport.forgetStaffFlight(player);
      runAsync(() -> repository.saveFlyEnabled(uuid, enabled));
   }

   /** Re-checks flight permission and persisted state, for join and world change. */
   public void refreshFlightState(Player player) {
      StaffSupport.reconcileFlightState(player, repository.loadFlyEnabled(player.getUniqueId()).orElse(false));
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

      Optional<Location> pending = toLocation(repository.loadPendingTeleport(target.uuid()));
      if (pending.isPresent()) {
         return pending;
      }

      Location saved = BackLocationManager.getInstance().resolveOfflineLocation(target.uuid());
      if (saved != null && saved.getWorld() != null) {
         return Optional.of(saved);
      }

      return OfflinePlayerDataService.getLastLocation(target.uuid(), target.name());
   }

   public boolean teleportOffline(StaffTarget target, Location location) {
      if (location == null || location.getWorld() == null) {
         return false;
      }
      if (target.isOnline()) {
         StaffSupport.teleport(target.player().orElseThrow(), location);
         return true;
      }

      BackLocationManager locations = BackLocationManager.getInstance();
      Location previous = locations.getLogoutLocation(target.uuid());
      if (previous == null) {
         previous = OfflinePlayerDataService.getLastLocation(target.uuid(), target.name()).orElse(null);
      }
      if (previous != null && previous.getWorld() != null) {
         locations.setPreviousLocation(target.uuid(), previous);
         locations.repository().save(target.uuid(), PlayerLocationRepository.Kind.BACK, previous);
      }
      locations.setLogoutLocation(target.uuid(), location);

      repository.savePendingTeleport(target.uuid(), new StaffOfflineStateRepository.PendingTeleport(
         location.getWorld().getName(),
         location.getX(),
         location.getY(),
         location.getZ(),
         location.getYaw(),
         location.getPitch()
      ));
      OfflinePlayerDataService.setLastLocation(target.uuid(), target.name(), location);
      return true;
   }

   public void applyOnJoin(Player player) {
      UUID uuid = player.getUniqueId();

      // Always sync (including false) so a leftover Invulnerable NBT flag
      // from a previous session cannot stick after god was turned off.
      GodCommand.applyGodState(player, repository.loadGodMode(uuid).orElse(false));

      // Game mode first: the flight gate below skips creative and spectator, so it
      // has to see the mode the player is actually restored into.
      repository.loadGamemode(uuid).ifPresent(value -> {
         GameMode mode = GameMode.getByValue(value);
         if (mode != null) {
            player.setGameMode(mode);
         }
      });

      // Always reconcile (including the absent/false case) so a leftover vanilla
      // flight NBT flag cannot survive a logout on the ground or a lost permission.
      StaffSupport.reconcileFlightState(player, repository.loadFlyEnabled(uuid).orElse(false));

      repository.loadFlySpeed(uuid).ifPresent(player::setFlySpeed);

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
         BackLocationManager.getInstance().markIgnoreNextTeleport(uuid);
         WorldLookup.applyPendingTeleport(player, pending);
         repository.clearPendingTeleport(uuid);
      }
   }

   public Optional<Location> pendingTeleportLocation(UUID uuid) {
      return toLocation(repository.loadPendingTeleport(uuid));
   }

   private static Optional<Location> toLocation(StaffOfflineStateRepository.PendingTeleport pending) {
      if (pending == null || !pending.isPresent()) {
         return Optional.empty();
      }
      Location location = WorldLookup.toLocation(pending);
      return location.getWorld() == null ? Optional.empty() : Optional.of(location);
   }

   private static final class WorldLookup {
      private static void applyPendingTeleport(Player player, StaffOfflineStateRepository.PendingTeleport pending) {
         Location location = toLocation(pending);
         if (location.getWorld() != null) {
            StaffSupport.teleport(player, location);
         }
      }

      private static Location toLocation(StaffOfflineStateRepository.PendingTeleport pending) {
         return new Location(
            Bukkit.getWorld(pending.world()),
            pending.x(),
            pending.y(),
            pending.z(),
            pending.yaw(),
            pending.pitch()
         );
      }
   }
}
