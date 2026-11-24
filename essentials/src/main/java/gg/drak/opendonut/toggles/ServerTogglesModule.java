package gg.drak.opendonut.toggles;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.integration.Integrations;
import java.util.List;
import lombok.Getter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;

/**
 * Server-wide switches staff flip with a command: {@code /withertoggle} blocks building
 * withers, and {@code /explosiontoggle} blocks every explosion and its damage. Firework
 * rockets are never touched, so elytra boosting keeps working while explosions are off.
 */
public final class ServerTogglesModule implements Module, Listener {
    private final OpenDonut plugin = OpenDonut.getInstance();
    @Getter
    private ServerToggle wither;
    @Getter
    private ServerToggle explosions;

    @Override
    public void enable() {
        String table = plugin.getDatabase().table("server_toggles");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table + " (toggle_id VARCHAR(32) NOT NULL PRIMARY KEY, "
                + "enabled INTEGER NOT NULL DEFAULT 0, expires_at BIGINT NOT NULL DEFAULT 0)");
        wither = new ServerToggle("wither toggle", table);
        explosions = new ServerToggle("explosion toggle", table);
        wither.load();
        explosions.load();
        plugin.registerListener(this);
        new ToggleCommand("withertoggle", wither, "toggles.wither");
        new ToggleCommand("explosiontoggle", explosions, "toggles.explosion");
        plugin.getValues().addResolver(() -> List.of("status_withertoggle", "status_explosiontoggle"), (player, key) -> switch (key) {
            case "status_withertoggle" -> wither.statusLabel();
            case "status_explosiontoggle" -> explosions.statusLabel();
            default -> null;
        });
    }

    @Override
    public void reloadStoredData() {
        wither.load();
        explosions.load();
    }

    // ---- wither ------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWitherBuild(BlockPlaceEvent event) {
        if (!wither.isEnabled() || !WitherStructure.isWitherPart(event.getBlockPlaced().getType())
                || !WitherStructure.isCompleteNear(event.getBlockPlaced())) {
            return;
        }
        event.setCancelled(true);
        plugin.getMessages().send(event.getPlayer(), "toggles.wither.blocked");
    }

    /** Catches builds finished some other way (a dispenser, another plugin placing the skull). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWitherSpawn(CreatureSpawnEvent event) {
        if (event.getEntityType() != EntityType.WITHER || event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.BUILD_WITHER
                || !wither.isEnabled()) {
            return;
        }
        event.setCancelled(true);
        Player nearest = null;
        double best = 64.0;
        for (Player player : event.getLocation().getWorld().getPlayers()) {
            double distance = player.getLocation().distanceSquared(event.getLocation());
            if (distance <= best) {
                best = distance;
                nearest = player;
            }
        }
        if (nearest != null) {
            plugin.getMessages().send(nearest, "toggles.wither.blocked");
        }
    }

    // ---- explosions --------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPrime(ExplosionPrimeEvent event) {
        Entity entity = event.getEntity();
        // OpenDuels kits fight with crystals, beds, anchors and TNT, and arenas restore their
        // blocks, so the toggle leaves arenas and duel fighters alone here and below.
        if (isFirework(entity) || !explosions.isEnabled() || Integrations.inDuelArena(entity.getLocation())) {
            return;
        }
        event.setCancelled(true);
        String type = entity.getType().name();
        // A cancelled prime leaves primed TNT and explosive projectiles behind, still live.
        if (type.contains("TNT") || type.contains("FIREBALL") || type.contains("WITHER_SKULL") || type.contains("WIND_CHARGE")) {
            entity.remove();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (isFirework(event.getEntity()) || !explosions.isEnabled() || Integrations.inDuelArena(event.getLocation())) {
            return;
        }
        event.setCancelled(true);
        event.blockList().clear();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (!explosions.isEnabled() || Integrations.inDuelArena(event.getBlock().getLocation())) {
            return;
        }
        event.setCancelled(true);
        event.blockList().clear();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplosionDamage(EntityDamageEvent event) {
        EntityDamageEvent.DamageCause cause = event.getCause();
        if ((cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION || cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION)
                && explosions.isEnabled() && !(event.getEntity() instanceof Player player && Integrations.inDuelMatch(player))) {
            event.setCancelled(true);
        }
    }

    private static boolean isFirework(Entity entity) {
        return entity instanceof Firework || (entity != null && entity.getType().name().contains("FIREWORK"));
    }
}
