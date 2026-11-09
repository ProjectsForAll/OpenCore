package gg.drak.opendonut.ffa;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.rules.Rule;
import gg.drak.opendonut.selection.Cuboid;
import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.util.StoredLocation;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Statistic;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Free-for-all arenas: a list of spawn points {@code /ffa} sends players to at random, and
 * regions with their own rules for blocks, items, experience, flight and gamemode.
 *
 * <p>Everything is stored in the database. A player's gamemode and flight are saved when
 * they enter a region that changes them and put back when they leave it, quit, or the
 * plugin disables; the saved row survives a crash, so the next join still restores it.
 * Creative and spectator players are left as they are.
 * Where regions overlap, the one with the alphabetically first id applies.
 *
 * <p>Deaths in a region follow one rule: a player kill drops the victim's inventory, any
 * other death keeps it. A kill is a death from damage a player caused, or a fall while
 * combat-tagged with another player, who then gets the kill. FFA kills go to the
 * {@code ffa_kills} stat instead of vanilla's player kills. Anyone at or below the void-y
 * ({@code /ffa region set-void-y}) while in a region, under one, or still falling after
 * leaving one through its side, dies at once.
 */
public final class FfaModule implements Module, Listener {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private final List<StoredLocation> spawns = new CopyOnWriteArrayList<>();
    private final Map<String, FfaRegion> regions = new ConcurrentSkipListMap<>();
    /** The region each online player is standing in. */
    private final Map<UUID, String> inside = new ConcurrentHashMap<>();
    /**
     * The region a player walked or was knocked out of while airborne, until they land,
     * teleport, respawn or quit. Their fall still counts as in that region.
     */
    private final Map<UUID, String> fellFrom = new ConcurrentHashMap<>();
    /** Gamemode and flight from before a player entered a region, until they leave it. */
    private final Map<UUID, SavedState> saved = new ConcurrentHashMap<>();
    private String spawnTable;
    private String regionTable;
    private String settingTable;
    private String playerTable;
    private String optionTable;
    /** Players at or below this height in or under a region die; null when unset. */
    private volatile Integer voidY;

    record SavedState(GameMode gamemode, boolean allowFlight, boolean flying) {
    }

    @Override
    public void enable() {
        Database db = plugin.getDatabase();
        spawnTable = db.table("ffa_spawns");
        regionTable = db.table("ffa_regions");
        settingTable = db.table("ffa_region_settings");
        playerTable = db.table("ffa_players");
        optionTable = db.table("ffa_options");
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + spawnTable + " (position INTEGER NOT NULL PRIMARY KEY, location VARCHAR(255) NOT NULL)",
                "CREATE TABLE IF NOT EXISTS " + regionTable + " (region_id VARCHAR(64) NOT NULL PRIMARY KEY, area VARCHAR(255) NOT NULL)",
                "CREATE TABLE IF NOT EXISTS " + settingTable + " (region_id VARCHAR(64) NOT NULL, setting VARCHAR(64) NOT NULL, "
                        + "setting_value VARCHAR(32) NOT NULL, PRIMARY KEY (region_id, setting))",
                "CREATE TABLE IF NOT EXISTS " + playerTable + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, gamemode VARCHAR(16) NOT NULL, "
                        + "allow_flight INTEGER NOT NULL DEFAULT 0, flying INTEGER NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS " + optionTable + " (option_key VARCHAR(64) NOT NULL PRIMARY KEY, "
                        + "option_value VARCHAR(255) NOT NULL)");
        load();
        plugin.registerListener(this);
        registerExpPickup();
        new FfaCommand(this);
        Bukkit.getOnlinePlayers().forEach(player -> update(player, player.getLocation()));
    }

    @Override
    public void disable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            leave(player);
        }
        inside.clear();
        fellFrom.clear();
    }

    @Override
    public void reloadStoredData() {
        load();
    }

    private void load() {
        Database db = plugin.getDatabase();
        try {
            spawns.clear();
            spawns.addAll(db.query("SELECT location FROM " + spawnTable + " ORDER BY position", row -> StoredLocation.parse(row.getString(1)))
                    .stream().filter(java.util.Objects::nonNull).toList());
            Map<String, FfaRegion> loaded = new ConcurrentSkipListMap<>();
            db.query("SELECT region_id, area FROM " + regionTable, row -> {
                Cuboid area = Cuboid.parse(row.getString(2));
                if (area != null) {
                    loaded.put(row.getString(1), new FfaRegion(row.getString(1), area));
                }
                return null;
            });
            db.query("SELECT region_id, setting, setting_value FROM " + settingTable, row -> {
                FfaRegion region = loaded.get(row.getString(1));
                RegionSetting setting = RegionSetting.byKey(row.getString(2));
                String value = setting == null ? null : setting.normalize(row.getString(3));
                if (region != null && value != null) {
                    region.set(setting, value);
                }
                return null;
            });
            regions.clear();
            regions.putAll(loaded);
            voidY = db.queryOne("SELECT option_value FROM " + optionTable + " WHERE option_key = ?",
                    row -> Integer.valueOf(row.getString(1)), "void-y").orElse(null);
            saved.clear();
            db.query("SELECT uuid, gamemode, allow_flight, flying FROM " + playerTable, row -> {
                saved.put(UUID.fromString(row.getString(1)), new SavedState(GameMode.valueOf(row.getString(2)),
                        row.getInt(3) != 0, row.getInt(4) != 0));
                return null;
            });
        } catch (RuntimeException exception) {
            plugin.logSevere("Could not load FFA spawns and regions", exception);
        }
    }

    private boolean active() {
        return plugin.getConf().feature("ffa");
    }

    // ---- spawns --------------------------------------------------------------------------

    List<StoredLocation> spawns() {
        return List.copyOf(spawns);
    }

    /** A random loaded spawn, or null when none is set or loaded. */
    StoredLocation randomSpawn() {
        List<StoredLocation> loaded = spawns.stream().filter(StoredLocation::isWorldLoaded).toList();
        return loaded.isEmpty() ? null : loaded.get(ThreadLocalRandom.current().nextInt(loaded.size()));
    }

    /** Replaces spawn {@code id} (1-based), or appends when {@code id} is past the end; returns the id used. */
    int setSpawn(int id, Location location) {
        StoredLocation stored = StoredLocation.of(location);
        int used;
        if (id <= spawns.size()) {
            spawns.set(id - 1, stored);
            used = id;
        } else {
            spawns.add(stored);
            used = spawns.size();
        }
        saveSpawns();
        return used;
    }

    /** Removes spawn {@code id} (1-based); the spawns after it move down one. */
    boolean removeSpawn(int id) {
        if (id < 1 || id > spawns.size()) {
            return false;
        }
        spawns.remove(id - 1);
        saveSpawns();
        return true;
    }

    private void saveSpawns() {
        List<StoredLocation> snapshot = List.copyOf(spawns);
        Database db = plugin.getDatabase();
        db.run(() -> {
            List<Database.Write> writes = new ArrayList<>();
            writes.add(new Database.Write("DELETE FROM " + spawnTable));
            for (int i = 0; i < snapshot.size(); i++) {
                writes.add(new Database.Write("INSERT INTO " + spawnTable + " (position, location) VALUES (?, ?)",
                        i + 1, snapshot.get(i).serialize()));
            }
            db.transaction(writes);
        });
    }

    // ---- void -----------------------------------------------------------------------------

    Integer voidY() {
        return voidY;
    }

    /** Sets the void-y, or clears it when {@code y} is null. */
    void setVoidY(Integer y) {
        voidY = y;
        Database db = plugin.getDatabase();
        if (y == null) {
            db.run(() -> db.update("DELETE FROM " + optionTable + " WHERE option_key = ?", "void-y"));
        } else {
            db.run(() -> db.update(db.upsert(optionTable, new String[]{"option_key"}, new String[]{"option_value"}),
                    "void-y", String.valueOf(y)));
        }
    }

    /** The region whose column (any height) holds {@code location}, or null. */
    private FfaRegion columnAt(Location location) {
        if (location == null || !active()) {
            return null;
        }
        for (FfaRegion region : regions.values()) {
            if (region.getArea().containsColumn(location)) {
                return region;
            }
        }
        return null;
    }

    /**
     * Kills a player at or below the void-y who is in a region or under one. Out-of-world
     * damage gets past armour, invulnerability and totems, and the death reads as a void
     * death rather than as whatever hit the player last.
     */
    private boolean voidKill(Player player, Location to) {
        Integer y = voidY;
        if (y == null || to.getY() > y || exempt(player) || player.isDead()) {
            return false;
        }
        UUID uuid = player.getUniqueId();
        if (!inside.containsKey(uuid) && !fellFrom.containsKey(uuid) && columnAt(to) == null) {
            return false;
        }
        Compat.voidKill(player);
        return true;
    }

    // ---- regions -------------------------------------------------------------------------

    List<FfaRegion> regions() {
        return List.copyOf(regions.values());
    }

    FfaRegion region(String id) {
        return regions.get(id);
    }

    /** Creates a region or moves an existing one to {@code area}. */
    void defineRegion(String id, Cuboid area) {
        FfaRegion region = regions.get(id);
        if (region == null) {
            regions.put(id, new FfaRegion(id, area));
        } else {
            region.setArea(area);
        }
        Database db = plugin.getDatabase();
        db.run(() -> db.update(db.upsert(regionTable, new String[]{"region_id"}, new String[]{"area"}), id, area.serialize()));
        refreshAll();
    }

    void deleteRegion(String id) {
        if (regions.remove(id) == null) {
            return;
        }
        Database db = plugin.getDatabase();
        db.run(() -> db.transaction(List.of(
                new Database.Write("DELETE FROM " + settingTable + " WHERE region_id = ?", id),
                new Database.Write("DELETE FROM " + regionTable + " WHERE region_id = ?", id))));
        refreshAll();
    }

    void setSetting(FfaRegion region, RegionSetting setting, String value) {
        region.set(setting, value);
        Database db = plugin.getDatabase();
        String id = region.getId();
        if (region.isSet(setting)) {
            db.run(() -> db.update(db.upsert(settingTable, new String[]{"region_id", "setting"}, new String[]{"setting_value"}),
                    id, setting.key(), value));
        } else {
            db.run(() -> db.update("DELETE FROM " + settingTable + " WHERE region_id = ? AND setting = ?", id, setting.key()));
        }
        // Players already inside get the new gamemode or flight rule straight away.
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (id.equals(inside.get(player.getUniqueId()))) {
                applyState(player, region);
            }
        }
    }

    /** The region at {@code location}, or null when there is none or FFA is switched off. */
    FfaRegion regionAt(Location location) {
        if (location == null || !active()) {
            return null;
        }
        for (FfaRegion region : regions.values()) {
            if (region.getArea().contains(location)) {
                return region;
            }
        }
        return null;
    }

    /**
     * Whether a region currently sets this player's flight, in which case double jump
     * leaves their {@code allowFlight} flag alone.
     */
    public boolean controlsFlight(Player player) {
        String id = inside.get(player.getUniqueId());
        FfaRegion region = id == null ? null : regions.get(id);
        return region != null && region.rule(RegionSetting.FLYABLE_FLIGHT) != Rule.UNSET;
    }

    // ---- entering and leaving ------------------------------------------------------------

    private void refreshAll() {
        Bukkit.getOnlinePlayers().forEach(player -> update(player, player.getLocation()));
    }

    private void update(Player player, Location location) {
        FfaRegion region = regionAt(location);
        String previous = inside.get(player.getUniqueId());
        String now = region == null ? null : region.getId();
        if (java.util.Objects.equals(previous, now)) {
            return;
        }
        if (region == null) {
            inside.remove(player.getUniqueId());
            restore(player);
            return;
        }
        inside.put(player.getUniqueId(), now);
        applyState(player, region);
    }

    /**
     * Creative and spectator players keep their gamemode and flight in every region, so
     * staff can build arenas and spectate through walls without being switched.
     */
    private static boolean exempt(Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR;
    }

    /** Puts the player into the region's gamemode and flight rule, saving what they had first. */
    private void applyState(Player player, FfaRegion region) {
        if (!region.changesPlayerState()) {
            restore(player);
            return;
        }
        if (exempt(player)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (!saved.containsKey(uuid)) {
            SavedState state = new SavedState(player.getGameMode(), player.getAllowFlight(), player.isFlying());
            saved.put(uuid, state);
            Database db = plugin.getDatabase();
            db.run(() -> db.update(db.upsert(playerTable, new String[]{"uuid"}, new String[]{"gamemode", "allow_flight", "flying"}),
                    uuid, state.gamemode().name(), state.allowFlight(), state.flying()));
        }
        SavedState original = saved.get(uuid);
        GameMode mode = region.gamemode();
        player.setGameMode(mode == null ? original.gamemode() : mode);
        if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
            switch (region.rule(RegionSetting.FLYABLE_FLIGHT)) {
                case ALLOW -> player.setAllowFlight(true);
                case DENY -> {
                    player.setFlying(false);
                    player.setAllowFlight(false);
                }
                case UNSET -> {
                    player.setAllowFlight(original.allowFlight());
                    player.setFlying(original.allowFlight() && original.flying());
                }
            }
        }
        if (region.rule(RegionSetting.ELYTRA_FLIGHT) == Rule.DENY && player.isGliding()) {
            player.setGliding(false);
        }
    }

    /**
     * Gives back the gamemode and flight saved when the player entered, if any. A player
     * staff switched to creative or spectator inside the region keeps that mode instead.
     */
    private void restore(Player player) {
        SavedState state = saved.remove(player.getUniqueId());
        if (state == null) {
            return;
        }
        if (!exempt(player)) {
            player.setGameMode(state.gamemode());
            player.setAllowFlight(state.allowFlight() || exempt(player));
            player.setFlying(player.getAllowFlight() && state.flying());
        }
        UUID uuid = player.getUniqueId();
        Database db = plugin.getDatabase();
        db.run(() -> db.update("DELETE FROM " + playerTable + " WHERE uuid = ?", uuid));
    }

    private void leave(Player player) {
        inside.remove(player.getUniqueId());
        fellFrom.remove(player.getUniqueId());
        restore(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (fellFrom.containsKey(uuid) && !airborne(event.getTo())) {
            fellFrom.remove(uuid);
        }
        if (!Compat.changedBlock(event) || voidKill(player, event.getTo())) {
            return;
        }
        String previous = inside.get(uuid);
        update(player, event.getTo());
        String now = inside.get(uuid);
        if (now != null) {
            fellFrom.remove(uuid);
        } else if (previous != null && airborne(event.getTo())) {
            fellFrom.put(uuid, previous);
        }
    }

    /** Whether nothing solid is under {@code location}; read server-side, unlike the client's on-ground flag. */
    private static boolean airborne(Location location) {
        return location.clone().subtract(0, 0.05, 0).getBlock().isPassable();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        fellFrom.remove(event.getPlayer().getUniqueId());
        update(event.getPlayer(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        fellFrom.remove(event.getPlayer().getUniqueId());
        update(event.getPlayer(), event.getPlayer().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        fellFrom.remove(player.getUniqueId());
        // The respawn gamemode is applied after this event; settle the region a tick later.
        TaskManager.runTaskLater(player, () -> update(player, player.getLocation()), 1L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // Restores a state saved before a crash, then re-enters the region the player logged in inside.
        restore(player);
        update(player, player.getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        leave(event.getPlayer());
    }

    // ---- rules ---------------------------------------------------------------------------

    private Rule rule(Location location, RegionSetting setting) {
        FfaRegion region = regionAt(location);
        return region == null ? Rule.UNSET : region.rule(setting);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent event) {
        rule(event.getBlock().getLocation(), RegionSetting.BREAK_BLOCKS).apply(event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBucketFill(PlayerBucketFillEvent event) {
        rule(event.getBlock().getLocation(), RegionSetting.BREAK_BLOCKS).apply(event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent event) {
        rule(event.getBlock().getLocation(), RegionSetting.PLACE_BLOCKS).apply(event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        rule(event.getBlock().getLocation(), RegionSetting.PLACE_BLOCKS).apply(event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrop(PlayerDropItemEvent event) {
        rule(event.getPlayer().getLocation(), RegionSetting.ITEM_DROP).apply(event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            rule(player.getLocation(), RegionSetting.ITEM_PICKUP).apply(event);
        }
    }

    /**
     * The experience pickup rule. Paper has an orb pickup event, which the rule cancels or
     * allows; it is registered by name since the 1.20.1 API lacks it. Elsewhere a denied
     * pickup still takes the orb but gives no experience.
     */
    private void registerExpPickup() {
        Class<? extends Event> pickup = eventClass("com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent");
        if (pickup != null) {
            Bukkit.getPluginManager().registerEvent(pickup, this, EventPriority.HIGH, (listener, event) -> {
                if (pickup.isInstance(event)) {
                    rule(((PlayerEvent) event).getPlayer().getLocation(), RegionSetting.EXP_PICKUP).apply((Cancellable) event);
                }
            }, plugin);
            return;
        }
        Bukkit.getPluginManager().registerEvent(PlayerExpChangeEvent.class, this, EventPriority.HIGH, (listener, event) -> {
            if (event instanceof PlayerExpChangeEvent change
                    && rule(change.getPlayer().getLocation(), RegionSetting.EXP_PICKUP) == Rule.DENY) {
                change.setAmount(0);
            }
        }, plugin);
    }

    private static Class<? extends Event> eventClass(String name) {
        try {
            return Class.forName(name).asSubclass(Event.class);
        } catch (ClassNotFoundException | ClassCastException | LinkageError missing) {
            return null;
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDurability(PlayerItemDamageEvent event) {
        FfaRegion region = regionAt(event.getPlayer().getLocation());
        if (region != null && !region.bool(RegionSetting.ITEM_DURABILITY)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onGlide(EntityToggleGlideEvent event) {
        if (event.isGliding() && event.getEntity() instanceof Player player) {
            rule(player.getLocation(), RegionSetting.ELYTRA_FLIGHT).apply(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onFly(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (event.isFlying() && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)) {
            rule(player.getLocation(), RegionSetting.FLYABLE_FLIGHT).apply(event);
        }
    }

    /** Players are handled in {@link #onPlayerDeath}, where keep-inventory decides their experience too. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Player) && rule(event.getEntity().getLocation(), RegionSetting.EXP_DROP) == Rule.DENY) {
            event.setDroppedExp(0);
        }
    }

    /**
     * The region a dying player counts as in: the one they stand in, else the one they were
     * last inside or fell out of the side of, else, for a void death, the one above them.
     */
    private FfaRegion deathRegion(Player player, EntityDamageEvent source) {
        FfaRegion region = regionAt(player.getLocation());
        if (region != null) {
            return region;
        }
        String id = inside.get(player.getUniqueId());
        if (id == null) {
            id = fellFrom.get(player.getUniqueId());
        }
        if (id != null && active()) {
            region = regions.get(id);
        }
        if (region == null && source != null && source.getCause() == EntityDamageEvent.DamageCause.VOID) {
            region = columnAt(player.getLocation());
        }
        return region;
    }

    /**
     * The player credited with an FFA death, or null when it was not a player kill. Damage a
     * player caused (projectiles included) is theirs; a fall is the combat opponent's. Other
     * causes, the void among them, are not kills even though vanilla credits whoever hit the
     * victim last.
     */
    private Player ffaKiller(Player victim, EntityDamageEvent source) {
        if (source == null) {
            return null;
        }
        Entity damager = source instanceof EntityDamageByEntityEvent byEntity ? byEntity.getDamager() : null;
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            damager = shooter;
        }
        if (damager instanceof Player killer && !killer.equals(victim)) {
            return killer;
        }
        if (source.getCause() == EntityDamageEvent.DamageCause.FALL && plugin.getCombat() != null) {
            return plugin.getCombat().opponent(victim);
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        FfaRegion region = deathRegion(victim, victim.getLastDamageCause());
        fellFrom.remove(victim.getUniqueId());
        if (region == null) {
            return;
        }
        uncountVanillaKill(victim.getKiller());
        Player killer = ffaKiller(victim, victim.getLastDamageCause());
        if (killer == null) {
            event.setKeepInventory(true);
            event.getDrops().clear();
            event.setKeepLevel(true);
            event.setDroppedExp(0);
            return;
        }
        if (plugin.getStats() != null) {
            plugin.getStats().add(killer.getUniqueId(), "ffa_kills", 1);
        }
        if (event.getKeepInventory() && event.getDrops().isEmpty()) {
            // With the keepInventory gamerule on, the drops list starts empty.
            for (ItemStack item : victim.getInventory().getContents()) {
                if (item != null && !Compat.isEmpty(item)) {
                    event.getDrops().add(item);
                }
            }
        }
        event.setKeepInventory(false);
        event.setKeepLevel(false);
        if (region.rule(RegionSetting.EXP_DROP) == Rule.DENY) {
            event.setDroppedExp(0);
        }
    }

    /**
     * Takes back the player kill vanilla awards {@code credited} for this death, so FFA kills
     * stay out of the {@code kills} stat. Vanilla adds it after the death event, so the
     * difference is taken a tick later.
     */
    private void uncountVanillaKill(Player credited) {
        if (credited == null) {
            return;
        }
        int before = credited.getStatistic(Statistic.PLAYER_KILLS);
        TaskManager.runTaskLater(credited, () -> {
            int gained = credited.getStatistic(Statistic.PLAYER_KILLS) - before;
            if (gained > 0) {
                credited.decrementStatistic(Statistic.PLAYER_KILLS, gained);
            }
        }, 1L);
    }
}
