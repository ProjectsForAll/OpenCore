package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.stats.PlayerStatsMiddleware;
import gg.drak.opendonut.stats.VanillaStatsConfig;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;

public final class ProgressionListener implements Listener {
   private final ProgressionService service;

   public ProgressionListener(ProgressionService service) {
      this.service = service;
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onJoin(PlayerJoinEvent event) {
      if (!isProgressionEnabled()) {
         return;
      }

      Player player = event.getPlayer();
      this.service.load(player.getUniqueId(), player.getName());
      // Seed star notification baseline so join doesn't spam LEVEL UP for derived stars.
      PlayerStatsMiddleware.get().notifyStarUpsIfNeeded(player.getUniqueId());

      // Joins have no vanilla total — always track in OpenDonut storage.
      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.JOINS, 1.0D);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      Player player = event.getPlayer();
      if (isProgressionEnabled()) {
         // Leaves have no vanilla total — always track before unload persists the row.
         this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.LEAVES, 1.0D);
      }
      this.service.unload(player.getUniqueId());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBlockBreak(BlockBreakEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }
      Player player = event.getPlayer();
      if (!isSurvivalPlayer(player)) {
         return;
      }

      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.BROKEN_BLOCKS, 1.0D);
      SkillType skill = ProgressionSkillMapper.resolveBreakSkill(event.getBlock().getType());
      if (skill != null) {
         this.service.addSkillXp(player.getUniqueId(), player.getName(), skill, 1.0D);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBlockPlace(BlockPlaceEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }
      Player player = event.getPlayer();
      if (!isSurvivalPlayer(player)) {
         return;
      }

      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.PLACED_BLOCKS, 1.0D);
      SkillType skill = ProgressionSkillMapper.resolvePlaceSkill(event.getBlockPlaced().getType());
      if (skill != null) {
         this.service.addSkillXp(player.getUniqueId(), player.getName(), skill, 1.0D);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onEntityDeath(EntityDeathEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }
      LivingEntity entity = event.getEntity();
      Player killer = entity.getKiller();
      if (!isSurvivalPlayer(killer)) {
         return;
      }

      if (entity instanceof Player) {
         this.service.addStat(killer.getUniqueId(), killer.getName(), ProgressionStatType.KILLS, 1.0D);
      } else {
         this.service.addStat(killer.getUniqueId(), killer.getName(), ProgressionStatType.MOB_KILLS, 1.0D);
      }

      if (wasArcheryKill(entity)) {
         this.service.addSkillXp(killer.getUniqueId(), killer.getName(), SkillType.ARCHERY, 1.0D);
      } else {
         this.service.addSkillXp(killer.getUniqueId(), killer.getName(), SkillType.COMBAT, 1.0D);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onPlayerFish(PlayerFishEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }
      if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
         return;
      }

      Player player = event.getPlayer();
      if (!isSurvivalPlayer(player)) {
         return;
      }

      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.FISH_CAUGHT, 1.0D);
      this.service.addSkillXp(player.getUniqueId(), player.getName(), SkillType.FISHING, 1.0D);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onEnchant(EnchantItemEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }
      Player player = event.getEnchanter();
      if (!isSurvivalPlayer(player)) {
         return;
      }

      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.ITEMS_ENCHANTED, 1.0D);
      this.service.addSkillXp(player.getUniqueId(), player.getName(), SkillType.ENCHANTING, 1.0D);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onCraft(CraftItemEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (!isSurvivalPlayer(player)) {
         return;
      }

      ItemStack result = event.getRecipe().getResult();
      if (result == null || result.getType().isAir()) {
         return;
      }

      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.ITEMS_CRAFTED, 1.0D);
      this.service.addSkillXp(player.getUniqueId(), player.getName(), SkillType.CRAFTING, 1.0D);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onLegacyChat(AsyncPlayerChatEvent event) {
      ProgressionChatTracker.record(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onPaperChat(AsyncChatEvent event) {
      ProgressionChatTracker.record(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onMove(PlayerMoveEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }

      Location from = event.getFrom();
      Location to = event.getTo();
      if (to == null || from.getWorld() == null || to.getWorld() == null || !from.getWorld().equals(to.getWorld())) {
         return;
      }
      if (from.getBlockX() == to.getBlockX()
         && from.getBlockY() == to.getBlockY()
         && from.getBlockZ() == to.getBlockZ()) {
         return;
      }

      Player player = event.getPlayer();
      if (!isSurvivalPlayer(player) || player.isInsideVehicle()) {
         return;
      }

      double distance = from.distance(to);
      if (distance <= 0.0D || distance > 50.0D) {
         return;
      }

      if (player.isGliding()) {
         this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.ELYTRA_FLIGHT, distance);
         return;
      }
      if (player.isSwimming() || (player.isInWater() && !player.isOnGround())) {
         this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.SWIMMING, distance);
         return;
      }
      if (player.isFlying()) {
         return;
      }

      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.WALKING, distance);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onPickup(EntityPickupItemEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }
      if (!(event.getEntity() instanceof Player player)) {
         return;
      }
      if (!isSurvivalPlayer(player)) {
         return;
      }

      ItemStack stack = event.getItem().getItemStack();
      int amount = stack == null ? 0 : Math.max(0, stack.getAmount());
      if (amount <= 0) {
         return;
      }
      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.ITEMS_PICKED_UP, amount);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onDrop(PlayerDropItemEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }
      Player player = event.getPlayer();
      if (!isSurvivalPlayer(player)) {
         return;
      }

      ItemStack stack = event.getItemDrop().getItemStack();
      int amount = stack == null ? 0 : Math.max(0, stack.getAmount());
      if (amount <= 0) {
         return;
      }
      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.ITEMS_DROPPED, amount);
   }

   private static boolean isProgressionEnabled() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      return core != null && core.isFeatureEnabled("features.progression-enabled");
   }

   private static boolean isSurvivalPlayer(Player player) {
      if (player == null) {
         return false;
      }
      GameMode mode = player.getGameMode();
      return mode != GameMode.CREATIVE && mode != GameMode.SPECTATOR;
   }

   private static boolean wasArcheryKill(LivingEntity entity) {
      if (!(entity.getLastDamageCause() instanceof EntityDamageByEntityEvent damageEvent)) {
         return false;
      }
      if (!(damageEvent.getDamager() instanceof Projectile projectile)) {
         return false;
      }

      ProjectileSource shooter = projectile.getShooter();
      return shooter instanceof Player;
   }
}
