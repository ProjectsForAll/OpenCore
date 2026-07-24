package gg.drak.opendonut.explosiontoggle;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;

public final class ExplosionToggleListener implements Listener {
   private final ExplosionToggleService service;

   public ExplosionToggleListener(ExplosionToggleService service) {
      this.service = service;
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onExplosionPrime(ExplosionPrimeEvent event) {
      if (!this.service.isEnabled()) {
         return;
      }
      // Fireworks use prime/explode for rocket boosts — leave them alone.
      if (isFirework(event.getEntity())) {
         return;
      }

      event.setCancelled(true);

      Entity entity = event.getEntity();
      String type = entity.getType().name();
      // Primed TNT / projectiles would otherwise linger after a cancelled prime.
      if (type.contains("TNT")
         || type.contains("FIREBALL")
         || type.contains("WITHER_SKULL")
         || type.contains("WIND_CHARGE")) {
         entity.remove();
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onEntityExplode(EntityExplodeEvent event) {
      if (!this.service.isEnabled()) {
         return;
      }
      if (isFirework(event.getEntity())) {
         return;
      }
      event.setCancelled(true);
      event.blockList().clear();
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onBlockExplode(BlockExplodeEvent event) {
      if (!this.service.isEnabled()) {
         return;
      }
      event.setCancelled(true);
      event.blockList().clear();
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onEntityDamage(EntityDamageEvent event) {
      if (!this.service.isEnabled()) {
         return;
      }
      EntityDamageEvent.DamageCause cause = event.getCause();
      if (cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
         || cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) {
         event.setCancelled(true);
      }
   }

   private static boolean isFirework(Entity entity) {
      if (entity == null) {
         return false;
      }
      if (entity instanceof Firework) {
         return true;
      }
      String type = entity.getType().name();
      return type.contains("FIREWORK");
   }
}
