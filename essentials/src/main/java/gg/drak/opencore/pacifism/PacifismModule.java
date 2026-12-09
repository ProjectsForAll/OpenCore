package gg.drak.opencore.pacifism;

import org.bukkit.Material;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.integration.Integrations;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * Pacifism: players switch their own PVP off with {@code /togglepvp}. While either side has
 * PVP off, players can't hurt each other directly, with projectiles, potions or tracked
 * explosives, and explosions, fire and wind-charge knockback are held back near a pacifist.
 *
 * <p>Only players who have toggled have a stored preference; everyone else follows
 * {@code pacifism.default-pvp-enabled}. With the feature off, or in a world the
 * {@code pacifism.worlds} filter excludes, everyone can fight.
 *
 * <p>Pacifists are never combat-tagged, by OpenCore or by Lands.
 */
public final class PacifismModule implements Module, PlayerLifecycle.PlayerData {
    public static final String TOGGLE = "opencore.commands.togglepvp.default";
    public static final String TOGGLE_OTHERS = "opencore.commands.togglepvp.others";
    public static final String FORCE = "opencore.commands.togglepvp.force";

    private final OpenCore plugin = OpenCore.getInstance();
    /** Stored preferences of online players who have one. */
    private final Map<UUID, Boolean> pvp = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastToggle = new ConcurrentHashMap<>();
    @Getter
    private final PlacerTracker placers = new PlacerTracker();
    private String table;
    private boolean whitelist;
    private Set<String> worlds = Set.of();

    public enum ToggleResult { ENABLED, DISABLED, COOLDOWN, IN_COMBAT }

    @Override
    public void enable() {
        table = plugin.getDatabase().table("pacifism");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "pvp_enabled INTEGER NOT NULL DEFAULT 1, last_toggle BIGINT NOT NULL DEFAULT 0)");
        reload();
        plugin.getLifecycle().register(this);
        PacifismListener listener = new PacifismListener();
        plugin.registerListener(listener);
        listener.registerKnockback();
        new TogglePvpCommand();
        if (plugin.getCombat() != null) {
            plugin.getCombat().addExemption(this::isPacifist);
        }
        plugin.getValues().addResolver(() -> List.of("pvp"), (player, key) -> key.equals("pvp")
                ? player == null ? "true" : String.valueOf(isPvpEnabled(player.getUniqueId())) : null);
        plugin.getStaff().addWipePart(Material.SHIELD, "pvp-toggle", player -> wipe(player.getUniqueId()));
    }

    @Override
    public void reload() {
        whitelist = plugin.getConf().bool("pacifism.worlds.whitelist", false);
        worlds = plugin.getConf().yaml().getStringList("pacifism.worlds.list").stream()
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .filter(name -> !name.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void load(UUID uuid, String name) {
        plugin.getDatabase().queryOne("SELECT pvp_enabled, last_toggle FROM " + table + " WHERE uuid = ?", row -> {
            pvp.put(uuid, row.getInt(1) != 0);
            lastToggle.put(uuid, row.getLong(2));
            return null;
        }, uuid);
    }

    @Override
    public void unload(Player player) {
        pvp.remove(player.getUniqueId());
        lastToggle.remove(player.getUniqueId());
    }

    // ---- state -------------------------------------------------------------------------

    /** Whether pacifism applies in {@code world} at all. */
    public boolean active(World world) {
        if (world == null || !plugin.getConf().feature("pacifism")) {
            return false;
        }
        boolean listed = worlds.contains(world.getName().toLowerCase(Locale.ROOT));
        return whitelist == listed;
    }

    /** The player's own PVP preference, whatever world they are in. */
    public boolean isPvpEnabled(UUID uuid) {
        return pvp.getOrDefault(uuid, plugin.getConf().bool("pacifism.default-pvp-enabled", true));
    }

    /** Whether the player is protected right now: pacifism is on in their world and their PVP is off. */
    public boolean isPacifist(Player player) {
        return player != null && active(player.getWorld()) && !isPvpEnabled(player.getUniqueId());
    }

    /** Whether a fight between the two is blocked: either side is a pacifist. */
    public boolean blocks(Player attacker, Player victim) {
        return active(victim.getWorld()) && (!isPvpEnabled(attacker.getUniqueId()) || !isPvpEnabled(victim.getUniqueId()));
    }

    public long cooldownLeft(UUID uuid) {
        if (!plugin.getConf().bool("pacifism.toggle.cooldown.enabled", true)) {
            return 0;
        }
        long cooldown = Math.max(0, plugin.getConf().number("pacifism.toggle.cooldown.ticks", 600)) * 50L;
        long last = lastToggle.getOrDefault(uuid, 0L);
        return last <= 0 ? 0 : Math.max(0, cooldown - (System.currentTimeMillis() - last));
    }

    /** Flips the player's PVP; {@code force} skips the combat and cooldown checks. */
    public ToggleResult toggle(Player player, boolean force) {
        UUID uuid = player.getUniqueId();
        if (!force) {
            if (plugin.getConf().bool("pacifism.toggle.block-in-combat", true)
                    && plugin.getCombat() != null && plugin.getCombat().isTagged(player)) {
                return ToggleResult.IN_COMBAT;
            }
            if (cooldownLeft(uuid) > 0) {
                return ToggleResult.COOLDOWN;
            }
        }
        boolean enabled = !isPvpEnabled(uuid);
        long now = System.currentTimeMillis();
        pvp.put(uuid, enabled);
        lastToggle.put(uuid, now);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(table, new String[]{"uuid"}, new String[]{"pvp_enabled", "last_toggle"}),
                uuid, enabled ? 1 : 0, now));
        if (isPacifist(player)) {
            clearCombatTags(player);
        }
        return enabled ? ToggleResult.ENABLED : ToggleResult.DISABLED;
    }

    /** Ends the player's OpenCore and Lands combat tags; pacifists are never in combat. */
    public void clearCombatTags(Player player) {
        if (plugin.getCombat() != null) {
            plugin.getCombat().clear(player);
        }
        Integrations.clearLandsCombatTag(player);
    }

    /** Whether a pacifist other than {@code exclude} stands within {@code radius} of {@code location}. */
    public boolean pacifistNear(Location location, double radius, UUID exclude) {
        if (location == null || radius <= 0 || !active(location.getWorld())) {
            return false;
        }
        for (Entity entity : location.getWorld().getNearbyEntities(location, radius, radius, radius)) {
            if (entity instanceof Player player && !player.getUniqueId().equals(exclude)
                    && !isPvpEnabled(player.getUniqueId())) {
                return true;
            }
        }
        return false;
    }

    public double radius(String key, double fallback) {
        return Math.max(0, plugin.getConf().decimal("pacifism." + key + ".radius", fallback));
    }

    /** Clears a player's stored preference (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        pvp.remove(uuid);
        lastToggle.remove(uuid);
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
    }
}
