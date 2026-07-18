package gg.drak.opendonut.claims;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;

public final class ClaimsProtectionListener implements Listener {
   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onBlockBreak(BlockBreakEvent event) {
      if (this.shouldCancel(event.getPlayer(), event.getBlock().getLocation(), ClaimFlag.BLOCK_BREAK)) {
         event.setCancelled(true);
         this.sendDenied(event.getPlayer());
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onBlockPlace(BlockPlaceEvent event) {
      if (this.shouldCancel(event.getPlayer(), event.getBlock().getLocation(), ClaimFlag.BLOCK_PLACE)) {
         event.setCancelled(true);
         this.sendDenied(event.getPlayer());
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onInteract(PlayerInteractEvent event) {
      Block block = event.getClickedBlock();
      if (block == null) {
         return;
      }

      ClaimFlag flag = ClaimFlag.INTERACT;
      Material type = block.getType();
      if (this.isContainer(type)) {
         flag = ClaimFlag.CONTAINER;
      } else if (this.isDoor(type)) {
         flag = ClaimFlag.DOOR;
      }

      if (this.shouldCancel(event.getPlayer(), block.getLocation(), flag)) {
         event.setCancelled(true);
         this.sendDenied(event.getPlayer());
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onEntityDamage(EntityDamageByEntityEvent event) {
      if (!(event.getDamager() instanceof Player player)) {
         return;
      }

      ClaimFlag flag;
      if (event.getEntity() instanceof Player) {
         flag = ClaimFlag.ATTACK_PLAYER;
      } else if (event.getEntity() instanceof Animals) {
         flag = ClaimFlag.ATTACK_ANIMAL;
      } else if (event.getEntity() instanceof Monster) {
         flag = ClaimFlag.ATTACK_MONSTER;
      } else {
         return;
      }

      if (this.shouldCancel(player, event.getEntity().getLocation(), flag)) {
         event.setCancelled(true);
         this.sendDenied(player);
      }
   }

   private boolean shouldCancel(Player player, org.bukkit.Location location, ClaimFlag flag) {
      ClaimsService service = ClaimsService.getInstance();
      if (service == null) {
         return false;
      }
      if (player.hasPermission("donutsmpcore.claims.admin")) {
         return false;
      }
      if (service.getClaim(location).isEmpty()) {
         return false;
      }
      return !service.hasFlagInClaim(player, location, flag);
   }

   private void sendDenied(Player player) {
      player.sendMessage(LegacyColors.color("#FF5555You cannot do that in this claim."));
   }

   private boolean isContainer(Material material) {
      String name = material.name();
      return name.contains("CHEST")
         || name.contains("BARREL")
         || name.contains("SHULKER")
         || name.contains("HOPPER")
         || name.contains("FURNACE")
         || name.contains("DISPENSER")
         || name.contains("DROPPER");
   }

   private boolean isDoor(Material material) {
      String name = material.name();
      return name.contains("DOOR") || name.contains("GATE") || name.contains("TRAPDOOR");
   }
}
