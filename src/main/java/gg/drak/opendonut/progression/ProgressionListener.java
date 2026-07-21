package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.stats.VanillaProgressionSync;
import gg.drak.opendonut.stats.VanillaStatsConfig;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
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
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;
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

      if (VanillaStatsConfig.useProgressionVanillaStats()) {
         Bukkit.getScheduler().runTaskAsynchronously(DonutSMPCore.getInstance(), () -> {
            var values = VanillaProgressionSync.compute(player);
            Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () -> {
               if (!player.isOnline()) {
                  return;
               }
               VanillaProgressionSync.SyncResult result = VanillaProgressionSync.apply(player, values);
               if (!result.success()) {
                  DonutSMPCore.getInstance().getLogger().warning(
                     "[Progression] Vanilla sync failed for " + player.getName() + ": " + result.message()
                  );
               }
            });
         });
         return;
      }

      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.JOINS, 1.0D);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      this.service.unload(event.getPlayer().getUniqueId());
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
   public void onChat(AsyncPlayerChatEvent event) {
      if (!isProgressionEnabled() || VanillaStatsConfig.useProgressionVanillaStats()) {
         return;
      }
      Player player = event.getPlayer();
      this.service.addStat(player.getUniqueId(), player.getName(), ProgressionStatType.CHAT_MESSAGES, 1.0D);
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
