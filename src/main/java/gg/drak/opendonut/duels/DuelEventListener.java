package gg.drak.opendonut.duels;

import skido.KKKKoOK;
import skido.Ko0oOKoOK;
import gg.drak.opendonut.util.ChatText;
import skido.oOKo0K;
import skido.oOKo0KKoOK;
import skido.oOKo0oOo0K;
import skido.oOKoOo0KoOK;
import skido.oOKoOoOK;
import skido.oOo0o0o0KoOK;

import gg.drak.opendonut.duels.DuelSafety;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Duel event listener override: keep inventory copies, no drops, clean quit handling.
 */
public class DuelEventListener implements Listener {
   public DuelEventListener() {
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onPlayerDeath(PlayerDeathEvent event) {
      Player victim = event.getEntity();
      if (!oOKo0oOo0K.getInstance().isInDuel(victim.getUniqueId())) {
         return;
      }

      Player killer = victim.getKiller();
      if (killer == null) {
         oOKo0KKoOK duel = oOKo0oOo0K.getInstance().getDuel(victim.getUniqueId());
         if (duel != null) {
            UUID opponentId = duel.getOpponent(victim.getUniqueId());
            killer = opponentId == null ? null : Bukkit.getPlayer(opponentId);
         }
      }

      if (killer == null || !oOKo0oOo0K.getInstance().isInDuel(killer.getUniqueId())) {
         return;
      }

      event.setKeepInventory(true);
      event.setKeepLevel(true);
      event.getDrops().clear();
      event.setDroppedExp(0);
      event.deathMessage(null);

      oOKoOoOK.getInstance().runAtEntityLater(victim, () -> {
         if (victim.isDead()) {
            victim.spigot().respawn();
         }
      }, 1L);

      oOKo0oOo0K.getInstance().onPlayerDeath(victim, killer);
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onPlayerRespawn(PlayerRespawnEvent event) {
      Player player = event.getPlayer();
      oOKo0KKoOK duel = oOKo0oOo0K.getInstance().getDuel(player.getUniqueId());
      if (duel == null || !duel.isEnded() || !player.getUniqueId().equals(duel.getLoser())) {
         return;
      }
      Location center = duel.getArena().getCenter();
      if (center != null) {
         event.setRespawnLocation(center);
      }
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onPlayerQuit(PlayerQuitEvent event) {
      Player player = event.getPlayer();
      if (KKKKoOK.getInstance().isInQueue(player.getUniqueId())) {
         KKKKoOK.getInstance().handlePlayerQuit(player);
      }
      if (oOKo0oOo0K.getInstance().isInDuel(player.getUniqueId())) {
         oOKo0oOo0K.getInstance().handlePlayerQuit(player);
      } else {
         DuelSafety.discardSnapshot(player.getUniqueId());
      }
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onPlayerJoin(PlayerJoinEvent event) {
      Player player = event.getPlayer();
      oOKo0oOo0K.getInstance().handlePlayerJoin(player);
      oOKo0K cross = oOKo0K.getInstance();
      if (cross != null && cross.isConnected()) {
         cross.onPlayerJoin(player);
      }
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
      Player player = event.getPlayer();
      if (!oOKo0oOo0K.getInstance().isInDuel(player.getUniqueId())) {
         return;
      }
      if (oOKo0oOo0K.getInstance().getDuel(player.getUniqueId()) == null) {
         return;
      }

      String command = event.getMessage().toLowerCase().split(" ")[0];
      if (command.equals("/leave") || command.equals("/duel") || command.equals("/duels")) {
         return;
      }

      event.setCancelled(true);
      ChatText.sendActionBar(player, oOo0o0o0KoOK.get("duels.commands-blocked", "#FF5555You cannot use commands during a duel!"));
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onPlayerMove(PlayerMoveEvent event) {
      Player player = event.getPlayer();
      if (!oOKo0oOo0K.getInstance().isInDuel(player.getUniqueId())) {
         return;
      }

      oOKo0KKoOK duel = oOKo0oOo0K.getInstance().getDuel(player.getUniqueId());
      if (duel == null || !duel.isEnded() || !player.getUniqueId().equals(duel.getLoser())) {
         return;
      }

      Location to = event.getTo();
      if (to == null) {
         return;
      }

      oOKoOo0KoOK arena = duel.getArena();
      if (arena.isInside(to)) {
         return;
      }

      Location from = event.getFrom();
      if (arena.isInside(from)) {
         event.setTo(from);
         return;
      }

      Location center = arena.getCenter();
      if (center != null) {
         event.setTo(center);
      }
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onPlayerTeleport(PlayerTeleportEvent event) {
      Player player = event.getPlayer();
      if (!oOKo0oOo0K.getInstance().isInDuel(player.getUniqueId())) {
         return;
      }

      oOKo0KKoOK duel = oOKo0oOo0K.getInstance().getDuel(player.getUniqueId());
      if (duel == null || !duel.isEnded() || !player.getUniqueId().equals(duel.getLoser())) {
         return;
      }

      Location to = event.getTo();
      if (to == null) {
         return;
      }
      if (!duel.getArena().isInside(to)) {
         event.setCancelled(true);
      }
   }

   @EventHandler
   public void onPlayerInteract(PlayerInteractEvent event) {
      Player player = event.getPlayer();
      ItemStack item = event.getItem();
      if (item == null || !Ko0oOKoOK.getInstance().isSelectionWand(item)) {
         return;
      }
      if (!player.hasPermission("donutcore.admin")) {
         return;
      }

      event.setCancelled(true);
      Block block = event.getClickedBlock();
      if (block == null) {
         return;
      }

      Location location = block.getLocation();
      if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
         Ko0oOKoOK.getInstance().setPos1(player, location);
      } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
         Ko0oOKoOK.getInstance().setPos2(player, location);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onEntityDamageAll(EntityDamageEvent event) {
      Entity entity = event.getEntity();
      if (!(entity instanceof Player player)) {
         return;
      }
      oOKo0KKoOK duel = oOKo0oOo0K.getInstance().getDuel(player.getUniqueId());
      if (duel != null && duel.isInvulnerable(player.getUniqueId())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
      if (!(event.getEntity() instanceof Player victim)) {
         return;
      }

      oOKo0KKoOK victimDuel = oOKo0oOo0K.getInstance().getDuel(victim.getUniqueId());
      if (victimDuel != null && victimDuel.isInvulnerable(victim.getUniqueId())) {
         event.setCancelled(true);
         return;
      }

      if (!(event.getDamager() instanceof Player damager)) {
         return;
      }

      oOKo0KKoOK damagerDuel = oOKo0oOo0K.getInstance().getDuel(damager.getUniqueId());
      if (victimDuel != null) {
         if (!victimDuel.equals(damagerDuel) || victimDuel.isEnded()) {
            event.setCancelled(true);
         }
         return;
      }

      if (damagerDuel != null) {
         event.setCancelled(true);
      }
   }
}
