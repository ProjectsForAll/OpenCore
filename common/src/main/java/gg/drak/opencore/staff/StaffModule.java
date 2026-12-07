package gg.drak.opencore.staff;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.gameplay.StaffFlight;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.Getter;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;

/**
 * Staff tools. Changes aimed at an offline player are stored as pending actions and
 * applied when they next join; god mode, no-target, staff flight and freeze are remembered
 * across sessions. Mobs never target a player in god mode or with no-target on.
 */
public final class StaffModule implements Module, PlayerLifecycle.PlayerData, Listener {
    public static final String OTHERS = "opencore.staff.others";
    public static final String FLY = "opencore.commands.fly.default";

    /** Changes that wait for an offline player's next join. */
    enum Pending { HEAL, FEED, EXTINGUISH, AIR, FLY, FLYSPEED, GOD, NOTARGET, GAMEMODE }

    private final OpenCore plugin = OpenCore.getInstance();
    private final Set<UUID> god = ConcurrentHashMap.newKeySet();
    private final Set<UUID> frozen = ConcurrentHashMap.newKeySet();
    private final Set<UUID> noTarget = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Map<Pending, String>> pending = new ConcurrentHashMap<>();
    /** {@code /wipe} choices other features add after the built-in ones, in the order added. */
    @Getter(AccessLevel.PACKAGE)
    private final List<WipeCommand.Part> extraWipeParts = new CopyOnWriteArrayList<>();
    private String stateTable;
    private String pendingTable;
    @Getter(AccessLevel.PACKAGE)
    private InvSee invSee;

    /** Adds a choice to the {@code /wipe} menu that resets data kept outside the built-in features. */
    /** Adds a {@code /wipe} choice named by {@code menus.wipe.parts.<id>} in {@code messages.yml}. */
    public void addWipePart(Material icon, String id, Consumer<OfflinePlayer> wipe) {
        extraWipeParts.add(new WipeCommand.Part(icon, id, wipe));
    }

    @Override
    public void enable() {
        stateTable = plugin.getDatabase().table("staff_state");
        pendingTable = plugin.getDatabase().table("staff_pending");
        plugin.getDatabase().schema(
                "CREATE TABLE IF NOT EXISTS " + stateTable + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                        + "god INT NOT NULL DEFAULT 0, fly INT NOT NULL DEFAULT 0, frozen INT NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS " + pendingTable + " (uuid VARCHAR(36) NOT NULL, action VARCHAR(16) NOT NULL, "
                        + "value VARCHAR(64), PRIMARY KEY (uuid, action))");
        // Tables created before no-target existed lack the column.
        plugin.getDatabase().tryStatement("ALTER TABLE " + stateTable + " ADD COLUMN notarget INT NOT NULL DEFAULT 0");
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
        plugin.registerListener(new FreezeListener());
        invSee = new InvSee();
        plugin.registerListener(invSee);
        StaffCommands.register();
        GodCommandClaim.schedule();
    }

    // ---- lifecycle ---------------------------------------------------------------------

    @Override
    public void load(UUID uuid, String name) {
        plugin.getDatabase().queryOne("SELECT god, fly, frozen, notarget FROM " + stateTable + " WHERE uuid = ?", row -> {
            setFlag(god, uuid, row.getInt(1) != 0);
            StaffFlight.set(uuid, row.getInt(2) != 0);
            setFlag(frozen, uuid, row.getInt(3) != 0);
            setFlag(noTarget, uuid, row.getInt(4) != 0);
            return null;
        }, uuid);
        Map<Pending, String> actions = new EnumMap<>(Pending.class);
        plugin.getDatabase().query("SELECT action, value FROM " + pendingTable + " WHERE uuid = ?", row -> {
            try {
                actions.put(Pending.valueOf(row.getString(1)), row.getString(2));
            } catch (IllegalArgumentException ignored) {
                // An action this version does not know; drop it.
            }
            return null;
        }, uuid);
        if (!actions.isEmpty()) {
            pending.put(uuid, actions);
        }
    }

    @Override
    public void joined(Player player) {
        Map<Pending, String> actions = pending.remove(player.getUniqueId());
        if (actions != null) {
            UUID uuid = player.getUniqueId();
            plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + pendingTable + " WHERE uuid = ?", uuid));
            actions.forEach((action, value) -> apply(player, action, value));
        }
        reconcileFlight(player);
    }

    @Override
    public void unload(Player player) {
        UUID uuid = player.getUniqueId();
        god.remove(uuid);
        frozen.remove(uuid);
        noTarget.remove(uuid);
        StaffFlight.set(uuid, false);
    }

    private static void setFlag(Set<UUID> set, UUID uuid, boolean value) {
        if (value) {
            set.add(uuid);
        } else {
            set.remove(uuid);
        }
    }

    private void saveState(UUID uuid) {
        boolean g = god.contains(uuid);
        boolean f = StaffFlight.has(uuid);
        boolean z = frozen.contains(uuid);
        boolean n = noTarget.contains(uuid);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(plugin.getDatabase().upsert(stateTable,
                new String[]{"uuid"}, new String[]{"god", "fly", "frozen", "notarget"}), uuid, g, f, z, n));
    }

    // ---- offline actions ---------------------------------------------------------------

    /** Queues {@code action} for an offline player's next join. */
    void queue(UUID uuid, Pending action, String value) {
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(pendingTable, new String[]{"uuid", "action"}, new String[]{"value"}),
                uuid, action.name(), value));
    }

    /**
     * An offline player's god, fly or no-target state as it will be at their next join: a
     * queued change wins over the saved state. The in-memory sets only hold online players.
     */
    CompletableFuture<Boolean> offlineFlag(UUID uuid, Pending action) {
        String column = switch (action) {
            case GOD -> "god";
            case FLY -> "fly";
            case NOTARGET -> "notarget";
            default -> throw new IllegalArgumentException("Not a toggle: " + action);
        };
        return plugin.getDatabase().supply(() -> {
            Optional<String> queued = plugin.getDatabase().queryOne(
                    "SELECT value FROM " + pendingTable + " WHERE uuid = ? AND action = ?",
                    row -> row.getString(1), uuid, action.name());
            if (queued.isPresent()) {
                return Boolean.parseBoolean(queued.get());
            }
            return plugin.getDatabase().queryOne("SELECT " + column + " FROM " + stateTable + " WHERE uuid = ?",
                    row -> row.getInt(1) != 0, uuid).orElse(false);
        });
    }

    /** Applies {@code action} to an online player now. */
    void apply(Player player, Pending action, String value) {
        switch (action) {
            case HEAL -> heal(player);
            case FEED -> feed(player);
            case EXTINGUISH -> player.setFireTicks(0);
            case AIR -> player.setRemainingAir(player.getMaximumAir());
            case FLY -> {
                // A change queued while offline is kept even when the player joins in
                // creative or a dungeon run, so it applies once they can fly.
                boolean enabled = Boolean.parseBoolean(value);
                rememberFlight(player.getUniqueId(), enabled);
                setFlying(player, enabled);
            }
            case FLYSPEED -> player.setFlySpeed(Math.max(0.1F, Math.min(1F, Float.parseFloat(value))));
            case GOD -> setGod(player.getUniqueId(), Boolean.parseBoolean(value));
            case NOTARGET -> setNoTarget(player.getUniqueId(), Boolean.parseBoolean(value));
            case GAMEMODE -> {
                try {
                    player.setGameMode(GameMode.valueOf(value));
                } catch (IllegalArgumentException ignored) {
                    // Unknown mode name; leave the game mode alone.
                }
            }
        }
    }

    static void heal(Player player) {
        AttributeInstance max = player.getAttribute(Compat.maxHealth());
        player.setHealth(max == null ? 20 : max.getValue());
        player.setFireTicks(0);
        player.getActivePotionEffects().stream()
                .filter(effect -> Compat.harmful(effect.getType()))
                .forEach(effect -> player.removePotionEffect(effect.getType()));
        feed(player);
    }

    static void feed(Player player) {
        player.setFoodLevel(20);
        player.setSaturation(20F);
        player.setExhaustion(0F);
    }

    // ---- god ---------------------------------------------------------------------------

    public boolean isGod(UUID uuid) {
        return god.contains(uuid);
    }

    void setGod(UUID uuid, boolean enabled) {
        setFlag(god, uuid, enabled);
        saveState(uuid);
        if (enabled) {
            dropTargets(uuid);
        }
    }

    // ---- no-target ---------------------------------------------------------------------

    public boolean isNoTarget(UUID uuid) {
        return noTarget.contains(uuid);
    }

    void setNoTarget(UUID uuid, boolean enabled) {
        setFlag(noTarget, uuid, enabled);
        saveState(uuid);
        if (enabled) {
            dropTargets(uuid);
        }
    }

    /** Whether mobs leave this player alone: god mode or no-target. */
    public boolean untargetable(UUID uuid) {
        return god.contains(uuid) || noTarget.contains(uuid);
    }

    /** Makes mobs already chasing the player give up; the target event only stops new targets. */
    private void dropTargets(UUID uuid) {
        Player player = plugin.getServer().getPlayer(uuid);
        if (player == null) {
            return;
        }
        for (Entity nearby : player.getWorld().getNearbyEntities(player.getLocation(), 128, 128, 128, entity -> entity instanceof Mob)) {
            Mob mob = (Mob) nearby;
            if (player.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        // Dungeon mobs hunt every runner; god mode and no-target only shield survival players.
        if (event.getTarget() instanceof Player player && untargetable(player.getUniqueId())
                && !Integrations.inDungeon(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        // God mode is a survival protection; a dungeon run is played out under its own rules.
        if (event.getEntity() instanceof Player player && god.contains(player.getUniqueId())
                && !Integrations.inDungeon(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && god.contains(player.getUniqueId())
                && event.getFoodLevel() < player.getFoodLevel() && !Integrations.inDungeon(player)) {
            event.setCancelled(true);
        }
    }

    // ---- flight ------------------------------------------------------------------------

    /*
     * /fly CONTRACT. Keep it exactly like this; see "/fly" in AGENTS.md.
     *
     *   hasFlying(player)        = player.getAllowFlight(), the live flag and nothing else.
     *   setFlying(player, true)  = setAllowFlight(true). Never setFlying(true): the player
     *                              starts flying themselves by double-tapping jump.
     *   setFlying(player, false) = setAllowFlight(false) and setFlying(false).
     *   setFlying(player, value) when value == hasFlying(player) changes nothing and
     *                              returns ALREADY_SET.
     *   toggleFlying(player)     = setFlying(player, !hasFlying(player)).
     *
     * /fly toggles from hasFlying(), never from StaffFlight. StaffFlight only remembers the
     * last value staff asked for, so it can be saved, given back on join, world change and
     * leaving a dungeon run, and kept clear of double jump.
     */

    /** What {@link #setFlying(Player, boolean)} did. */
    public enum FlightResult {
        ENABLED,
        DISABLED,
        /** The player's flight was already what was asked for; nothing changed. */
        ALREADY_SET,
        /** Creative or spectator: the game mode owns flight. Nothing changed. */
        GAME_MODE,
        /** In a dungeon run, where nobody flies. Nothing changed. */
        IN_DUNGEON;

        public boolean worked() {
            return this == ENABLED || this == DISABLED;
        }
    }

    /** Whether the player may fly right now: their live {@code allowFlight} flag. */
    public static boolean hasFlying(Player player) {
        return player != null && player.isOnline() && player.getAllowFlight();
    }

    /** Allows or stops the player's flight. See the /fly contract above. */
    FlightResult setFlying(Player player, boolean enabled) {
        if (selfFlying(player)) {
            return FlightResult.GAME_MODE;
        }
        if (Integrations.inDungeon(player)) {
            return FlightResult.IN_DUNGEON;
        }
        rememberFlight(player.getUniqueId(), enabled);
        if (enabled == hasFlying(player)) {
            return FlightResult.ALREADY_SET;
        }
        if (enabled) {
            player.setAllowFlight(true);
            return FlightResult.ENABLED;
        }
        player.setAllowFlight(false);
        player.setFlying(false);
        return FlightResult.DISABLED;
    }

    FlightResult toggleFlying(Player player) {
        return setFlying(player, !hasFlying(player));
    }

    /** Records and saves the flight staff asked for, so it is given back later. */
    private void rememberFlight(UUID uuid, boolean enabled) {
        StaffFlight.set(uuid, enabled);
        saveState(uuid);
    }

    /**
     * Re-applies remembered flight after join, world change or game mode change, and
     * drops it for a player who lost the permission. Players without staff flight are
     * left alone: double jump manages their flight flags. Staff flight is held back for a
     * dungeon run (entering one changes world) and comes back when they leave it.
     */
    void reconcileFlight(Player player) {
        UUID uuid = player.getUniqueId();
        if (selfFlying(player) || !StaffFlight.has(uuid)) {
            return;
        }
        if (Integrations.inDungeon(player)) {
            player.setFlying(false);
            player.setAllowFlight(false);
            return;
        }
        if (PermissionHelper.has(player, FLY)) {
            player.setAllowFlight(true);
            return;
        }
        StaffFlight.set(uuid, false);
        saveState(uuid);
        player.setFlying(false);
        player.setAllowFlight(false);
    }

    private static boolean selfFlying(Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        reconcileFlight(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        Player player = event.getPlayer();
        host.plas.bou.scheduling.TaskManager.runTask(player, () -> reconcileFlight(player));
    }

    // ---- freeze ------------------------------------------------------------------------

    public boolean isFrozen(UUID uuid) {
        return frozen.contains(uuid);
    }

    void setFrozen(UUID uuid, boolean value) {
        setFlag(frozen, uuid, value);
        saveState(uuid);
    }

    /** Clears god, no-target, flight, freeze and queued actions (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        god.remove(uuid);
        frozen.remove(uuid);
        noTarget.remove(uuid);
        StaffFlight.set(uuid, false);
        pending.remove(uuid);
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + stateTable + " WHERE uuid = ?", uuid);
            plugin.getDatabase().update("DELETE FROM " + pendingTable + " WHERE uuid = ?", uuid);
        });
    }
}
