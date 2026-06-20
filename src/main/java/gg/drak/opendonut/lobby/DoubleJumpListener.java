package gg.drak.opendonut.lobby;

import gg.drak.opendonut.DonutSMPCore;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.util.Vector;

public final class DoubleJumpListener implements Listener {
   private static final int MAX_PERMISSION_LOOKUP = 50;
   private final DonutSMPCore plugin;
   private final Map<UUID, JumpState> states = new ConcurrentHashMap<>();

   public DoubleJumpListener(DonutSMPCore plugin) {
      this.plugin = plugin;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      states.put(event.getPlayer().getUniqueId(), new JumpState());
      refreshFlightAccess(event.getPlayer());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      states.remove(event.getPlayer().getUniqueId());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onMove(PlayerMoveEvent event) {
      refreshFlightAccess(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onToggleFlight(PlayerToggleFlightEvent event) {
      if (!isEnabled() || !event.isFlying()) {
         return;
      }

      Player player = event.getPlayer();
      if (!canUseDoubleJump(player) || isStaffFlying(player)) {
         return;
      }

      int maxJumps = maxJumps(player);
      if (maxJumps <= 0 || !isEligible(player)) {
         return;
      }

      JumpState state = state(player);
      event.setCancelled(true);
      player.setFlying(false);

      long now = System.currentTimeMillis();
      long interval = plugin.getConfig().getLong("double-jump.double-space-interval-ms", 1500L);

      if (player.isOnGround()) {
         state.jumpStartedAt = now;
         player.setAllowFlight(true);
         return;
      }

      if (state.usedJumps < maxJumps && state.jumpStartedAt > 0L && now - state.jumpStartedAt <= interval) {
         applyLaunch(player);
         state.usedJumps++;
         state.jumpStartedAt = now;
         player.setAllowFlight(state.usedJumps < maxJumps);
         return;
      }

      player.setAllowFlight(state.usedJumps < maxJumps);
   }

   private void refreshFlightAccess(Player player) {
      if (!isEnabled() || !canUseDoubleJump(player) || isStaffFlying(player)) {
         return;
      }

      JumpState state = state(player);
      int maxJumps = maxJumps(player);
      if (!isEligible(player) || maxJumps <= 0) {
         if (!player.isFlying()) {
            player.setAllowFlight(false);
         }
         resetAirborneState(state);
         return;
      }

      if (player.isOnGround()) {
         resetAirborneState(state);
         player.setAllowFlight(true);
         return;
      }

      if (state.wasOnGround) {
         state.wasOnGround = false;
         if (state.jumpStartedAt == 0L) {
            state.jumpStartedAt = System.currentTimeMillis();
         }
      }

      player.setAllowFlight(state.usedJumps < maxJumps);
   }

   private static void resetAirborneState(JumpState state) {
      state.usedJumps = 0;
      state.jumpStartedAt = 0L;
      state.wasOnGround = true;
   }

   private void applyLaunch(Player player) {
      double x = plugin.getConfig().getDouble("double-jump.x-launch", 0.0D);
      double y = plugin.getConfig().getDouble("double-jump.y-launch", 0.5D);
      double z = plugin.getConfig().getDouble("double-jump.z-launch", 0.0D);
      boolean addVertical = plugin.getConfig().getString("double-jump.y-launch-mode", "set")
         .equalsIgnoreCase("add");

      Vector forward = player.getLocation().getDirection().clone();
      forward.setY(0.0D);
      if (forward.lengthSquared() > 0.0D) {
         forward.normalize();
      } else {
         forward.zero();
      }

      Vector right = new Vector(-forward.getZ(), 0.0D, forward.getX());
      Vector horizontal = forward.multiply(x).add(right.multiply(z));

      player.getScheduler().runDelayed(plugin, task -> applyVelocity(player, horizontal, y, addVertical), null, 1L);
   }

   private void applyVelocity(Player player, Vector horizontal, double y, boolean addVertical) {
      if (!player.isOnline()) {
         return;
      }

      Vector velocity = player.getVelocity();
      velocity.setX(velocity.getX() + horizontal.getX());
      velocity.setZ(velocity.getZ() + horizontal.getZ());
      if (addVertical) {
         velocity.setY(velocity.getY() + y);
      } else {
         velocity.setY(y);
      }

      player.setVelocity(velocity);
      player.setFallDistance(0.0F);
      playJumpSound(player);
   }

   private void playJumpSound(Player player) {
      if (!plugin.getConfig().getBoolean("double-jump.sound.enabled", true)) {
         return;
      }

      String effect = plugin.getConfig().getString("double-jump.sound.effect", "ENTITY_FIREWORK_ROCKET_LAUNCH");
      float volume = (float) plugin.getConfig().getDouble("double-jump.sound.volume", 0.7D);
      float pitch = (float) plugin.getConfig().getDouble("double-jump.sound.pitch", 1.35D);
      String soundKey = effect.contains(".") ? effect : effect.toLowerCase().replace('_', '.');
      player.playSound(player.getLocation(), soundKey, volume, pitch);
   }

   private boolean isEligible(Player player) {
      if (!isEnabled() || maxJumps(player) <= 0) {
         return false;
      }
      if (!plugin.getConfig().getBoolean("double-jump.require-worldguard-region", true)) {
         return true;
      }
      return DoubleJumpWorldGuard.isAllowed(player);
   }

   private boolean isEnabled() {
      return plugin.getConfig().getBoolean("double-jump.enabled", true);
   }

   private static boolean canUseDoubleJump(Player player) {
      GameMode mode = player.getGameMode();
      return mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
   }

   private static boolean isStaffFlying(Player player) {
      return canUseDoubleJump(player) && player.isFlying();
   }

   static int maxJumps(Player player) {
      for (int amount = MAX_PERMISSION_LOOKUP; amount >= 1; amount--) {
         if (player.hasPermission("donutlobby.doublejump.max." + amount)) {
            return amount;
         }
      }
      return 0;
   }

   private JumpState state(Player player) {
      return states.computeIfAbsent(player.getUniqueId(), ignored -> new JumpState());
   }

   private static final class JumpState {
      private int usedJumps;
      private long jumpStartedAt;
      private boolean wasOnGround = true;
   }
}
