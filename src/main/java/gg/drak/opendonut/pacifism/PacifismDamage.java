package gg.drak.opendonut.pacifism;

import java.util.Locale;
import java.util.UUID;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.projectiles.ProjectileSource;

/**
 * Resolves a player source for indirect PVP (projectiles, TNT, clouds, dripstone, etc.).
 */
public final class PacifismDamage {
   private PacifismDamage() {
   }

   public static Player resolveAttacker(Entity damager) {
      if (damager == null) {
         return null;
      }
      if (damager instanceof Player player) {
         return player;
      }
      if (damager instanceof Projectile projectile) {
         ProjectileSource source = projectile.getShooter();
         if (source instanceof Player player) {
            return player;
         }
         return null;
      }
      if (damager instanceof TNTPrimed tnt) {
         Entity source = tnt.getSource();
         if (source instanceof Player player) {
            return player;
         }
         return resolveAttacker(source);
      }
      if (damager instanceof AreaEffectCloud cloud) {
         ProjectileSource source = cloud.getSource();
         if (source instanceof Player player) {
            return player;
         }
         return null;
      }
      if (damager instanceof FallingBlock falling && isHazardFallingBlock(falling)) {
         UUID placer = PacifismPlacerTracker.getPlacer(falling);
         if (placer != null) {
            Player online = org.bukkit.Bukkit.getPlayer(placer);
            if (online != null) {
               return online;
            }
         }
      }

      // End crystals / minecarts / other entities: use tracked placer when present.
      UUID tracked = PacifismPlacerTracker.getPlacer(damager);
      if (tracked != null) {
         return org.bukkit.Bukkit.getPlayer(tracked);
      }
      return null;
   }

   public static boolean isHazardFallingBlock(FallingBlock falling) {
      if (falling == null) {
         return false;
      }
      String name = falling.getBlockData().getMaterial().name().toUpperCase(Locale.ROOT);
      return name.contains("DRIPSTONE")
         || name.contains("STALACTITE")
         || name.contains("STALAGMITE")
         || name.contains("SULFUR")
         || name.contains("SULPHUR");
   }

   public static boolean isWindCharge(Entity entity) {
      if (entity == null) {
         return false;
      }
      String type = entity.getType().name();
      return "WIND_CHARGE".equals(type) || "BREEZE_WIND_CHARGE".equals(type);
   }

   public static boolean isExplosiveEntity(Entity entity) {
      if (entity == null) {
         return false;
      }
      return switch (entity.getType().name()) {
         case "TNT", "PRIMED_TNT", "TNT_MINECART", "MINECART_TNT", "ENDER_CRYSTAL", "END_CRYSTAL",
              "WIND_CHARGE", "BREEZE_WIND_CHARGE", "FIREBALL", "SMALL_FIREBALL", "WITHER_SKULL",
              "DRAGON_FIREBALL" -> true;
         default -> false;
      };
   }

   public static boolean isExplosiveBlockMaterial(String materialName) {
      if (materialName == null || materialName.isEmpty()) {
         return false;
      }
      String name = materialName.toUpperCase(Locale.ROOT);
      return name.endsWith("_BED")
         || name.equals("RESPAWN_ANCHOR")
         || name.equals("TNT")
         || name.contains("DRIPSTONE")
         || name.contains("STALACTITE")
         || name.contains("SULFUR")
         || name.contains("SULPHUR");
   }
}
