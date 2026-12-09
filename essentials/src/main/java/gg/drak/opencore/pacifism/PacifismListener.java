package gg.drak.opencore.pacifism;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.util.Compat;
import host.plas.bou.scheduling.TaskManager;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Cancellable;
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
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;

/**
 * Enforces pacifism. Direct hits, projectiles and splash potions between players are
 * blocked when either side has PVP off. Explosions (TNT, crystals, beds, anchors,
 * fireballs) are cancelled within {@code pacifism.explosions.radius} of a pacifist, fire
 * can't be lit within {@code pacifism.fire.radius} of one, and wind charges still burst
 * but don't knock back pacifists within {@code pacifism.wind-charge.radius}.
 */
final class PacifismListener implements Listener {
    private static final long NOTIFY_MILLIS = 1_500L;

    private final OpenCore plugin = OpenCore.getInstance();
    private final PacifismModule pacifism;
    private final PlacerTracker placers;
    private final Map<UUID, Long> lastNotified = new ConcurrentHashMap<>();

    PacifismListener() {
        this.pacifism = OpenCoreEssentials.get().getPacifism();
        this.placers = pacifism.getPlacers();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastNotified.remove(event.getPlayer().getUniqueId());
    }

    // ---- damage ------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !pacifism.active(victim.getWorld())) {
            return;
        }
        Player attacker = attacker(event.getDamager());
        if (attacker == null) {
            // An explosive nobody can be traced to still can't hurt a pacifist.
            if (isExplosive(event.getDamager()) && pacifism.isPacifist(victim)) {
                event.setCancelled(true);
            }
            return;
        }
        if (!attacker.equals(victim) && blockAndNotify(attacker, victim)) {
            event.setCancelled(true);
        }
    }

    /**
     * Lands tags both fighters from its own damage listener, which can run before the hit is
     * blocked here, so a pacifist's Lands tag is removed once the hit is through, and again a
     * tick later for a tag Lands sets after this listener.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onLandsCombatTag(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !Integrations.lands()) {
            return;
        }
        Player attacker = attacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        for (Player player : new Player[]{victim, attacker}) {
            if (pacifism.isPacifist(player)) {
                Integrations.clearLandsCombatTag(player);
                TaskManager.runTaskLater(player, () -> {
                    if (player.isOnline()) {
                        Integrations.clearLandsCombatTag(player);
                    }
                }, 1L);
            }
        }
    }

    /** Bed and anchor blasts and dropped hazards reach players without a damaging entity. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHazardDamage(EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        EntityDamageEvent.DamageCause cause = event.getCause();
        if ((cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION || cause == EntityDamageEvent.DamageCause.FALLING_BLOCK)
                && pacifism.isPacifist(victim)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {
        if (!(event.getPotion().getShooter() instanceof Player attacker) || !pacifism.active(attacker.getWorld())) {
            return;
        }
        boolean notified = false;
        for (LivingEntity entity : event.getAffectedEntities()) {
            if (entity instanceof Player victim && !victim.equals(attacker) && pacifism.blocks(attacker, victim)) {
                event.setIntensity(victim, 0.0);
                if (!notified) {
                    notify(attacker);
                    notified = true;
                }
            }
        }
    }

    /** Snowballs and eggs deal no damage, so their knockback is stopped here instead. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Player attacker) || !(event.getHitEntity() instanceof Player victim)
                || attacker.equals(victim)) {
            return;
        }
        String type = projectile.getType().name();
        if ((type.equals("SNOWBALL") || type.equals("EGG")) && blockAndNotify(attacker, victim)) {
            event.setCancelled(true);
            victim.setVelocity(new Vector(0, 0, 0));
        }
    }

    // ---- explosions --------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPrime(ExplosionPrimeEvent event) {
        Entity entity = event.getEntity();
        if (isExplosive(entity) && !isWindCharge(entity)
                && pacifism.pacifistNear(entity.getLocation(), pacifism.radius("explosions", 15), null)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        Entity entity = event.getEntity();
        if (!pacifism.active(event.getLocation().getWorld())) {
            return;
        }
        if (isWindCharge(entity)) {
            holdBackWindCharge(event.getLocation(), attacker(entity));
            return;
        }
        if (isExplosive(entity) && pacifism.pacifistNear(event.getLocation(), pacifism.radius("explosions", 15), null)) {
            event.setCancelled(true);
            event.blockList().clear();
        }
    }

    /** Only beds and respawn anchors explode as blocks in vanilla. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (pacifism.pacifistNear(event.getBlock().getLocation(), pacifism.radius("explosions", 15), null)) {
            event.setCancelled(true);
            event.blockList().clear();
        }
    }

    /**
     * Flint and steel also lights candles, campfires and TNT; only ignition that puts a
     * fire block into air is held back.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        BlockIgniteEvent.IgniteCause cause = event.getCause();
        if ((cause != BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL && cause != BlockIgniteEvent.IgniteCause.FIREBALL)
                || !event.getBlock().getType().isAir()) {
            return;
        }
        Player igniter = event.getPlayer();
        if (!pacifism.pacifistNear(event.getBlock().getLocation(), pacifism.radius("fire", 3),
                igniter == null ? null : igniter.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        if (igniter != null) {
            plugin.getMessages().send(igniter, "pacifism.ignite-blocked");
        }
    }

    // ---- placer tracking ---------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (isHazardBlock(event.getBlockPlaced().getType())) {
            placers.trackBlock(event.getBlockPlaced(), event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityPlace(EntityPlaceEvent event) {
        if (event.getPlayer() != null && isExplosive(event.getEntity())) {
            placers.trackEntity(event.getEntity(), event.getPlayer().getUniqueId());
        }
    }

    /** Primed TNT and the like take over the placer of the block they came from. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntitySpawn(EntitySpawnEvent event) {
        Entity entity = event.getEntity();
        if (!isExplosive(entity)) {
            return;
        }
        UUID placer = placers.placerAt(entity.getLocation());
        if (placer != null) {
            placers.trackEntity(entity, placer);
        }
    }

    // ---- wind charges ------------------------------------------------------------------

    /**
     * Registers {@link #onKnockback} on servers with Paper's knockback event. Wind charges
     * only exist from 1.21, so older servers have nothing to hold back.
     */
    void registerKnockback() {
        Compat.registerOptional("io.papermc.paper.event.entity.EntityKnockbackEvent", this, EventPriority.HIGH, true,
                this::onKnockback);
    }

    /** Explosion knockback names no source, so the wind charge is found by looking around the player. */
    private void onKnockback(Event event) {
        Object cause = Compat.call(event, "getCause");
        Object entity = Compat.call(event, "getEntity");
        if (cause == null || !"EXPLOSION".equals(cause.toString()) || !(entity instanceof Player victim)
                || !pacifism.active(victim.getWorld())) {
            return;
        }
        double radius = pacifism.radius("wind-charge", 4.5);
        for (Entity nearby : victim.getNearbyEntities(radius, radius, radius)) {
            if (isWindCharge(nearby) && holdsBack(attacker(nearby), victim)) {
                ((Cancellable) event).setCancelled(true);
                return;
            }
        }
    }

    /** Backs up the knockback handler for bursts whose knockback lands after the charge is gone. */
    private void holdBackWindCharge(Location location, Player attacker) {
        double radius = pacifism.radius("wind-charge", 4.5);
        for (Entity entity : location.getWorld().getNearbyEntities(location, radius, radius, radius)) {
            if (entity instanceof Player player && holdsBack(attacker, player)) {
                TaskManager.runTaskLater(player, () -> {
                    if (player.isOnline()) {
                        player.setVelocity(new Vector(0, 0, 0));
                    }
                }, 1L);
            }
        }
    }

    private boolean holdsBack(Player attacker, Player victim) {
        if (attacker == null) {
            return pacifism.isPacifist(victim);
        }
        return !attacker.equals(victim) && pacifism.blocks(attacker, victim);
    }

    // ---- helpers -----------------------------------------------------------------------

    private boolean blockAndNotify(Player attacker, Player victim) {
        if (!pacifism.blocks(attacker, victim)) {
            return false;
        }
        notify(attacker);
        return true;
    }

    private void notify(Player attacker) {
        long now = System.currentTimeMillis();
        Long last = lastNotified.get(attacker.getUniqueId());
        if (last != null && now - last < NOTIFY_MILLIS) {
            return;
        }
        lastNotified.put(attacker.getUniqueId(), now);
        plugin.getMessages().send(attacker, pacifism.isPvpEnabled(attacker.getUniqueId())
                ? "pacifism.target-protected" : "pacifism.self-protected");
    }

    /** The player behind a damaging entity: a shooter, a TNT lighter, a cloud's thrower or a tracked placer. */
    private Player attacker(Entity damager) {
        if (damager == null) {
            return null;
        }
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            return source instanceof Player player ? player : null;
        }
        if (damager instanceof TNTPrimed tnt && tnt.getSource() != null && !tnt.getSource().equals(tnt)) {
            Player lighter = attacker(tnt.getSource());
            if (lighter != null) {
                return lighter;
            }
        }
        if (damager instanceof AreaEffectCloud cloud) {
            return cloud.getSource() instanceof Player player ? player : null;
        }
        if (damager instanceof FallingBlock falling) {
            if (!isHazardBlock(falling.getBlockData().getMaterial())) {
                return null;
            }
            UUID placer = placers.placerOf(falling);
            if (placer == null) {
                placer = placers.placerAt(falling.getLocation().getBlock().getRelative(BlockFace.UP).getLocation());
            }
            return placer == null ? null : Bukkit.getPlayer(placer);
        }
        UUID placer = placers.placerOf(damager);
        return placer == null ? null : Bukkit.getPlayer(placer);
    }

    static boolean isWindCharge(Entity entity) {
        if (entity == null) {
            return false;
        }
        String type = entity.getType().name();
        return type.equals("WIND_CHARGE") || type.equals("BREEZE_WIND_CHARGE");
    }

    static boolean isExplosive(Entity entity) {
        if (entity == null) {
            return false;
        }
        return switch (entity.getType().name()) {
            case "TNT", "TNT_MINECART", "END_CRYSTAL", "WIND_CHARGE", "BREEZE_WIND_CHARGE", "FIREBALL",
                 "SMALL_FIREBALL", "WITHER_SKULL", "DRAGON_FIREBALL" -> true;
            default -> false;
        };
    }

    static boolean isHazardBlock(Material material) {
        String name = material.name().toUpperCase(Locale.ROOT);
        return name.endsWith("_BED") || name.equals("RESPAWN_ANCHOR") || name.equals("TNT")
                || name.contains("DRIPSTONE") || name.contains("STALACTITE") || name.contains("SULFUR")
                || name.contains("SULPHUR");
    }
}
