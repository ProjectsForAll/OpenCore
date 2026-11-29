package gg.drak.opencore.gameplay;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.integration.Integrations;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.GameMode;
import org.bukkit.Registry;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.util.Vector;

/**
 * Lobby double jump: pressing jump again in mid-air launches the player forward.
 * Works where the {@code double-jump-allowed} WorldGuard flag allows it, or in the listed
 * worlds when {@code double-jump.require-worldguard-region} is off. How many air jumps a
 * player gets comes from {@code opencore.lobby.doublejump.max.<N>}.
 */
public final class DoubleJumpModule implements Module, Listener {
    private static final int MAX_LOOKUP = 10;

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, Integer> used = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastJump = new ConcurrentHashMap<>();
    /** Players whose {@code allowFlight} flag double jump set; any other true flag belongs to another plugin. */
    private final Set<UUID> granted = ConcurrentHashMap.newKeySet();
    /** Players whose granted flag another plugin turned off mid-air; double jump waits for them to land. */
    private final Set<UUID> revoked = ConcurrentHashMap.newKeySet();

    /** Registers the WorldGuard flag; call from the plugin's load phase. */
    public static void registerFlag() {
        if (org.bukkit.Bukkit.getPluginManager().getPlugin("WorldGuard") != null) {
            try {
                DoubleJumpFlag.register();
            } catch (Throwable ignored) {
                // An unexpected WorldGuard version; double jump then only works outside region mode.
            }
        }
    }

    @Override
    public void enable() {
        plugin.registerListener(this);
    }

    private boolean eligible(Player player) {
        if (!plugin.getConf().feature("double-jump") || StaffFlight.has(player.getUniqueId()) || ffaFlight(player)
                || Integrations.inDungeon(player)) {
            return false;
        }
        GameMode mode = player.getGameMode();
        if (mode != GameMode.SURVIVAL && mode != GameMode.ADVENTURE || maxJumps(player) <= 0) {
            return false;
        }
        if (plugin.getConf().bool("double-jump.require-worldguard-region", true)) {
            if (!Integrations.worldGuard()) {
                return false;
            }
            try {
                return DoubleJumpFlag.allows(player);
            } catch (Throwable throwable) {
                return false;
            }
        }
        List<String> worlds = plugin.getConf().yaml().getStringList("double-jump.worlds");
        return worlds.isEmpty() || worlds.contains(player.getWorld().getName());
    }

    /** Whether an FFA region's flight rule owns the player's {@code allowFlight} flag. */
    private boolean ffaFlight(Player player) {
        return plugin.getFfa() != null && plugin.getFfa().controlsFlight(player);
    }

    private static int maxJumps(Player player) {
        for (int n = MAX_LOOKUP; n >= 1; n--) {
            if (PermissionHelper.has(player, "opencore.lobby.doublejump.max." + n)) {
                return n;
            }
        }
        return 0;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (StaffFlight.has(player.getUniqueId()) || ffaFlight(player) || player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR) {
            // Staff flight, FFA rules or the game mode own the flag now.
            granted.remove(player.getUniqueId());
            return;
        }
        UUID uuid = player.getUniqueId();
        boolean standing = standing(player);
        if (granted.contains(uuid) && !player.getAllowFlight()) {
            // Another plugin revoked the flag; it stays off until the player is back on the ground.
            granted.remove(uuid);
            revoked.add(uuid);
        }
        if (standing) {
            used.remove(uuid);
            revoked.remove(uuid);
        }
        if (player.getAllowFlight() && !granted.contains(uuid)) {
            // Another plugin granted flight; double jump stays out of its way.
            return;
        }
        if (eligible(player)) {
            if (!player.getAllowFlight() && !revoked.contains(uuid) && used.getOrDefault(uuid, 0) < maxJumps(player)) {
                player.setAllowFlight(true);
                granted.add(uuid);
            }
        } else if (granted.remove(uuid) && !player.isFlying()) {
            player.setAllowFlight(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (!event.isFlying() || !granted.contains(player.getUniqueId()) || !eligible(player)) {
            return;
        }
        event.setCancelled(true);
        player.setFlying(false);
        long now = System.currentTimeMillis();
        long cooldown = plugin.getConf().integer("double-jump.cooldown-ms", 1500);
        if (now - lastJump.getOrDefault(player.getUniqueId(), 0L) < Math.min(cooldown, 250)) {
            return;
        }
        int jumps = used.merge(player.getUniqueId(), 1, Integer::sum);
        lastJump.put(player.getUniqueId(), now);
        if (jumps >= maxJumps(player)) {
            granted.remove(player.getUniqueId());
            player.setAllowFlight(false);
        }

        Vector forward = player.getLocation().getDirection().setY(0);
        if (forward.lengthSquared() > 0) {
            forward.normalize();
        }
        Vector velocity = forward.multiply(plugin.getConf().decimal("double-jump.forward", 1.9))
                .setY(plugin.getConf().decimal("double-jump.up", 0.7));
        player.setVelocity(velocity);
        player.setFallDistance(0F);
        Sound sound = sound(plugin.getConf().string("double-jump.sound", "ENTITY_FIREWORK_ROCKET_LAUNCH"));
        if (sound != null) {
            player.playSound(player.getLocation(), sound, 0.7F, 1.35F);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        used.remove(event.getPlayer().getUniqueId());
        lastJump.remove(event.getPlayer().getUniqueId());
        granted.remove(event.getPlayer().getUniqueId());
        revoked.remove(event.getPlayer().getUniqueId());
    }

    /** Whether the block under the player's feet is solid; the client's own on-ground flag can be spoofed. */
    private static boolean standing(Player player) {
        return player.getLocation().subtract(0, 0.05, 0).getBlock().getType().isSolid();
    }

    /** A sound by constant name ({@code ENTITY_FIREWORK_ROCKET_LAUNCH}) or key ({@code entity.firework_rocket.launch}). */
    private static Sound sound(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        try {
            Object constant = Sound.class.getField(name.toUpperCase(Locale.ROOT)).get(null);
            if (constant instanceof Sound sound) {
                return sound;
            }
        } catch (ReflectiveOperationException ignored) {
            // Not a constant name; try it as a registry key below.
        }
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return key == null ? null : Registry.SOUNDS.get(key);
    }
}
