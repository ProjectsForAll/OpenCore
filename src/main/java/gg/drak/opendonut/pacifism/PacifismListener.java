package gg.drak.opendonut.pacifism;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;

public final class PacifismListener implements Listener {
   private static final long NOTIFY_COOLDOWN_MS = 1500L;

   private final PacifismService service;
   private final java.util.Map<UUID, Long> lastNotifyMillis = new java.util.concurrent.ConcurrentHashMap<>();

   public PacifismListener(PacifismService service) {
      this.service = service;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      this.service.loadPlayer(event.getPlayer().getUniqueId());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.service.unloadPlayer(event.getPlayer().getUniqueId());
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onPlayerDamagePlayer(EntityDamageByEntityEvent event) {
      if (!(event.getEntity() instanceof Player victim)) {
         return;
      }
      if (!this.service.canWorldPacify(victim.getWorld())) {
         return;
      }

      Player attacker = PacifismDamage.resolveAttacker(event.getDamager());
      if (attacker == null) {
         // Crystal / explosion entity without tracked placer: still protect pacifist victims.
         if (PacifismDamage.isExplosiveEntity(event.getDamager()) && this.service.isPacifist(victim)) {
            event.setCancelled(true);
         }
         return;
      }

      if (attacker.getUniqueId().equals(victim.getUniqueId())) {
         return;
      }

      if (this.blockInteraction(attacker, victim)) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onEnvironmentalPvpDamage(EntityDamageEvent event) {
      if (!(event.getEntity() instanceof Player victim)) {
         return;
      }
      if (!this.service.canWorldPacify(victim.getWorld())) {
         return;
      }
      if (!(event instanceof EntityDamageByEntityEvent) && this.service.isPacifist(victim)) {
         EntityDamageEvent.DamageCause cause = event.getCause();
         if (cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
            || cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
            || cause == EntityDamageEvent.DamageCause.FALLING_BLOCK
            || cause == EntityDamageEvent.DamageCause.CONTACT) {
            // Protect pacifists from bed/anchor/dripstone-style hazards in radius.
            if (this.service.isPacifistInRadius(victim.getLocation(), this.service.explosionRadius())
               || cause == EntityDamageEvent.DamageCause.FALLING_BLOCK) {
               event.setCancelled(true);
            }
         }
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onPotionSplash(PotionSplashEvent event) {
      ProjectileSource source = event.getPotion().getShooter();
      if (!(source instanceof Player attacker)) {
         return;
      }
      if (!this.service.canWorldPacify(attacker.getWorld())) {
         return;
      }

      boolean notified = false;
      for (org.bukkit.entity.LivingEntity entity : event.getAffectedEntities()) {
         if (!(entity instanceof Player victim) || victim.getUniqueId().equals(attacker.getUniqueId())) {
            continue;
         }
         if (this.shouldBlock(attacker, victim)) {
            event.setIntensity(victim, 0.0D);
            if (!notified) {
               if (!this.service.isPvpEnabled(attacker)) {
                  this.notifySelf(attacker);
               } else {
                  this.notifyOther(attacker);
               }
               notified = true;
            }
         }
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onProjectileHit(ProjectileHitEvent event) {
      Projectile projectile = event.getEntity();
      if (!(projectile.getShooter() instanceof Player attacker)) {
         return;
      }
      if (!(event.getHitEntity() instanceof Player victim)) {
         return;
      }
      if (attacker.getUniqueId().equals(victim.getUniqueId())) {
         return;
      }
      if (!this.service.canWorldPacify(victim.getWorld())) {
         return;
      }
      // Snowballs / eggs deal no damage on some versions — still cancel the hit side-effects.
      // Wind charges must still burst for mobility; knockback is filtered separately.
      String type = projectile.getType().name();
      if (("SNOWBALL".equals(type) || "EGG".equals(type)) && this.blockInteraction(attacker, victim)) {
         event.setCancelled(true);
         victim.setVelocity(new Vector(0, 0, 0));
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onExplosionPrime(ExplosionPrimeEvent event) {
      Entity entity = event.getEntity();
      if (!PacifismDamage.isExplosiveEntity(entity)) {
         return;
      }
      if (PacifismDamage.isWindCharge(entity)) {
         return;
      }
      if (!this.service.canWorldPacify(entity.getWorld())) {
         return;
      }
      if (this.service.isPacifistInRadius(entity.getLocation(), this.service.explosionRadius())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onEntityExplode(EntityExplodeEvent event) {
      Entity entity = event.getEntity();
      if (event.getLocation().getWorld() == null || !this.service.canWorldPacify(event.getLocation().getWorld())) {
         return;
      }

      if (PacifismDamage.isWindCharge(entity)) {
         this.neutralizeWindCharge(event.getLocation(), PacifismDamage.resolveAttacker(entity));
         return;
      }

      if (PacifismDamage.isExplosiveEntity(entity)
         && this.service.isPacifistInRadius(event.getLocation(), this.service.explosionRadius())) {
         event.setCancelled(true);
         event.blockList().clear();
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onBlockExplode(BlockExplodeEvent event) {
      Block block = event.getBlock();
      if (!this.service.canWorldPacify(block.getWorld())) {
         return;
      }
      if (!PacifismDamage.isExplosiveBlockMaterial(block.getType().name())) {
         return;
      }
      if (this.service.isPacifistInRadius(block.getLocation(), this.service.explosionRadius())) {
         event.setCancelled(true);
         event.blockList().clear();
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onBlockIgnite(BlockIgniteEvent event) {
      BlockIgniteEvent.IgniteCause cause = event.getCause();
      if (cause != BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL
         && cause != BlockIgniteEvent.IgniteCause.FIREBALL) {
         return;
      }
      // BlockIgniteEvent is also fired when flint and steel lights an existing
      // block such as a candle, campfire, or TNT. Only protect ignition that
      // will actually place a fire block in an air block.
      if (!event.getBlock().getType().isAir()) {
         return;
      }
      if (!this.service.canWorldPacify(event.getBlock().getWorld())) {
         return;
      }
      Player igniter = event.getPlayer();
      UUID ignoredPlayer = igniter == null ? null : igniter.getUniqueId();
      if (!this.service.isPacifistInRadius(
         event.getBlock().getLocation(), this.service.fireRadius(), ignoredPlayer)) {
         return;
      }

      event.setCancelled(true);
      Player player = event.getPlayer();
      if (player != null) {
         player.sendMessage(LegacyColors.color("#FF5555You cannot ignite blocks near a pacifist player."));
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBlockPlace(BlockPlaceEvent event) {
      Material type = event.getBlockPlaced().getType();
      String name = type.name().toUpperCase(Locale.ROOT);
      if (name.endsWith("_BED")
         || name.equals("RESPAWN_ANCHOR")
         || name.equals("TNT")
         || name.contains("DRIPSTONE")
         || name.contains("STALACTITE")
         || name.contains("SULFUR")
         || name.contains("SULPHUR")) {
         PacifismPlacerTracker.trackBlock(event.getBlockPlaced(), event.getPlayer(), 20L * 60L);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onEntityPlace(EntityPlaceEvent event) {
      Player player = event.getPlayer();
      if (player == null) {
         return;
      }
      Entity entity = event.getEntity();
      if (PacifismDamage.isExplosiveEntity(entity)) {
         PacifismPlacerTracker.trackEntity(entity, player);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onEntitySpawn(EntitySpawnEvent event) {
      Entity entity = event.getEntity();
      if (!PacifismDamage.isExplosiveEntity(entity)) {
         return;
      }
      // Inherit nearby block placer (e.g. lit TNT / crystal).
      UUID placer = PacifismPlacerTracker.getPlacer(entity.getLocation());
      if (placer != null) {
         Player player = Bukkit.getPlayer(placer);
         if (player != null) {
            PacifismPlacerTracker.trackEntity(entity, player);
         }
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onWindChargeKnockback(org.bukkit.event.entity.EntityKnockbackByEntityEvent event) {
      if (!(event.getEntity() instanceof Player victim)) {
         return;
      }
      Entity source = event.getSourceEntity();
      if (!PacifismDamage.isWindCharge(source)) {
         return;
      }
      if (!this.service.canWorldPacify(victim.getWorld())) {
         return;
      }
      Player attacker = PacifismDamage.resolveAttacker(source);
      if (this.shouldBlockWindChargeKnockback(attacker, victim)) {
         event.setCancelled(true);
         victim.setVelocity(new Vector(0, 0, 0));
      }
   }

   private void neutralizeWindCharge(Location location, Player attacker) {
      if (location.getWorld() == null) {
         return;
      }
      double radius = this.service.windChargeRadius();
      ArrayList<Player> blocked = new ArrayList<>();
      for (Entity entity : location.getWorld().getNearbyEntities(location, radius, radius, radius)) {
         if (entity instanceof Player player && this.shouldBlockWindChargeKnockback(attacker, player)) {
            blocked.add(player);
         }
      }
      if (blocked.isEmpty()) {
         return;
      }
      Bukkit.getScheduler().runTaskLater(gg.drak.opendonut.DonutSMPCore.getInstance(), () -> {
         for (Player player : blocked) {
            if (player.isOnline()) {
               player.setVelocity(new Vector(0, 0, 0));
            }
         }
      }, 1L);
   }

   private boolean shouldBlockWindChargeKnockback(Player attacker, Player victim) {
      if (victim == null) {
         return false;
      }
      if (attacker != null && attacker.getUniqueId().equals(victim.getUniqueId())) {
         return false;
      }
      if (attacker != null) {
         return this.shouldBlock(attacker, victim);
      }
      return this.service.isPacifist(victim);
   }

   private boolean blockInteraction(Player attacker, Player victim) {
      if (!this.shouldBlock(attacker, victim)) {
         return false;
      }
      if (!this.service.isPvpEnabled(attacker)) {
         this.notifySelf(attacker);
      } else {
         this.notifyOther(attacker);
      }
      return true;
   }

   private boolean shouldBlock(Player attacker, Player victim) {
      return !this.service.isPvpEnabled(attacker) || !this.service.isPvpEnabled(victim);
   }

   private void notifySelf(Player attacker) {
      if (!this.canNotify(attacker)) {
         return;
      }
      attacker.sendMessage(LegacyColors.color("#FF5555You have PVP disabled! You cannot hurt other players."));
   }

   private void notifyOther(Player attacker) {
      if (!this.canNotify(attacker)) {
         return;
      }
      attacker.sendMessage(LegacyColors.color("#FF5555That player has PVP disabled! You cannot hurt them."));
   }

   private boolean canNotify(Player player) {
      long now = System.currentTimeMillis();
      Long last = this.lastNotifyMillis.get(player.getUniqueId());
      if (last != null && now - last < NOTIFY_COOLDOWN_MS) {
         return false;
      }
      this.lastNotifyMillis.put(player.getUniqueId(), now);
      return true;
   }
}
