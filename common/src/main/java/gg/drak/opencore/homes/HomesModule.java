package gg.drak.opencore.homes;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.teams.TeamModule;
import gg.drak.opencore.util.StoredLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.AccessLevel;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Personal homes. Each home sits in a numbered slot (1, 2, ...) and may carry a name.
 * How many slots a player has comes from the highest {@code opencore.homes.<N>} permission
 * they hold; {@code opencore.homes.unlimited} removes the cap.
 */
public final class HomesModule implements Module, PlayerLifecycle.PlayerData {
    public static final int PERMISSION_SCAN_LIMIT = 100;

    private final OpenCore plugin = OpenCore.getInstance();
    @Getter(AccessLevel.PACKAGE)
    private final TeamModule teams = OpenCore.getInstance().getTeams();
    private final Map<UUID, TreeMap<Integer, Home>> cache = new ConcurrentHashMap<>();
    private String table;

    @Override
    public void enable() {
        table = plugin.getDatabase().table("homes");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table + " (uuid VARCHAR(36) NOT NULL, slot INT NOT NULL, "
                + "name VARCHAR(64), location VARCHAR(255) NOT NULL, PRIMARY KEY (uuid, slot))");
        plugin.getLifecycle().register(this);
        new HomesCommand();
        new HomeCommand();
        new HomeOtherCommand();
        new SetHomeCommand();
        new DelHomeCommand();
        new CmiHomesCommand();
        new DonutHomesCommand();
    }

    public record Home(int slot, String name, StoredLocation location) {
        /** {@code 3} or {@code 3 (base)}, for menus and messages. */
        public String label() {
            return name == null || name.isBlank() ? String.valueOf(slot) : slot + " (" + name + ")";
        }

        /** What {@code /home} accepts for this home: its name, or its slot number when unnamed. */
        public String query() {
            return name == null ? String.valueOf(slot) : name;
        }
    }

    @Override
    public void load(UUID uuid, String name) {
        cache.put(uuid, read(uuid));
    }

    @Override
    public void unload(Player player) {
        cache.remove(player.getUniqueId());
    }

    private TreeMap<Integer, Home> read(UUID uuid) {
        TreeMap<Integer, Home> homes = new TreeMap<>();
        plugin.getDatabase().query("SELECT slot, name, location FROM " + table + " WHERE uuid = ?", row -> {
            StoredLocation location = StoredLocation.parse(row.getString(3));
            if (location != null) {
                homes.put(row.getInt(1), new Home(row.getInt(1), row.getString(2), location));
            }
            return null;
        }, uuid);
        return homes;
    }

    /** The player's homes by slot; for an offline player this reads the database (call it off-thread). */
    public TreeMap<Integer, Home> homes(UUID uuid) {
        TreeMap<Integer, Home> cached = cache.get(uuid);
        return cached != null ? new TreeMap<>(cached) : read(uuid);
    }

    public int limit(Player player) {
        if (PermissionHelper.has(player, "opencore.homes.unlimited")) {
            return Integer.MAX_VALUE;
        }
        for (int n = PERMISSION_SCAN_LIMIT; n >= 1; n--) {
            if (PermissionHelper.has(player, "opencore.homes." + n)) {
                return n;
            }
        }
        return 0;
    }

    /** A home by slot number or name (names ignore case). */
    public Home find(UUID uuid, String query) {
        TreeMap<Integer, Home> homes = homes(uuid);
        try {
            Home bySlot = homes.get(Integer.parseInt(query.trim()));
            if (bySlot != null) {
                return bySlot;
            }
        } catch (NumberFormatException ignored) {
            // Not a number; match by name below.
        }
        for (Home home : homes.values()) {
            if (home.name() != null && home.name().equalsIgnoreCase(query.trim())) {
                return home;
            }
        }
        return null;
    }

    /** The lowest slot number the player has not used yet. */
    public int nextFreeSlot(Player player) {
        TreeMap<Integer, Home> homes = homes(player.getUniqueId());
        int slot = 1;
        while (homes.containsKey(slot)) {
            slot++;
        }
        return slot;
    }

    public void set(Player player, int slot, String name, Location location) {
        UUID uuid = player.getUniqueId();
        Home home = new Home(slot, blankToNull(name), StoredLocation.of(location));
        cache.computeIfAbsent(uuid, ignored -> new TreeMap<>()).put(slot, home);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(table, new String[]{"uuid", "slot"}, new String[]{"name", "location"}),
                uuid, slot, home.name(), home.location().serialize()));
    }

    public void rename(Player player, Home home, String name) {
        UUID uuid = player.getUniqueId();
        Home renamed = new Home(home.slot(), blankToNull(name), home.location());
        cache.computeIfAbsent(uuid, ignored -> new TreeMap<>()).put(home.slot(), renamed);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "UPDATE " + table + " SET name = ? WHERE uuid = ? AND slot = ?", renamed.name(), uuid, home.slot()));
    }

    public void delete(UUID uuid, int slot) {
        TreeMap<Integer, Home> homes = cache.get(uuid);
        if (homes != null) {
            homes.remove(slot);
        }
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE uuid = ? AND slot = ?", uuid, slot));
    }

    /** Adds a home for any player, online or not, in the next free slot (used by CMI import). */
    void importHome(UUID uuid, String name, StoredLocation location) {
        TreeMap<Integer, Home> homes = homes(uuid);
        for (Home existing : homes.values()) {
            if (existing.name() != null && existing.name().equalsIgnoreCase(name)) {
                return;
            }
        }
        int slot = 1;
        while (homes.containsKey(slot)) {
            slot++;
        }
        Home home = new Home(slot, blankToNull(name), location);
        TreeMap<Integer, Home> cached = cache.get(uuid);
        if (cached != null) {
            cached.put(slot, home);
        }
        plugin.getDatabase().update(
                plugin.getDatabase().upsert(table, new String[]{"uuid", "slot"}, new String[]{"name", "location"}),
                uuid, slot, home.name(), location.serialize());
    }

    public void teleport(Player player, Home home) {
        if (!home.location().isWorldLoaded()) {
            plugin.getMessages().send(player, "homes.world-not-loaded");
            return;
        }
        plugin.getTeleports().teleport(player, home.location()::toLocation, "teleport.teleported-home", "home", home.label());
    }

    public int maxNameLength() {
        return Math.max(1, plugin.getConf().integer("homes.max-name-length", 30));
    }

    /** Removes every home a player has (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        cache.computeIfPresent(uuid, (key, homes) -> new TreeMap<>());
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
    }

    List<Home> list(UUID uuid) {
        return new ArrayList<>(homes(uuid).values());
    }

    static String blankToNull(String name) {
        return name == null || name.isBlank() ? null : name.trim();
    }

    static boolean validName(String name) {
        return name.matches("[A-Za-z0-9_\\- ]+") && !name.trim().matches("\\d+");
    }

    static String lower(String text) {
        return text.toLowerCase(Locale.ROOT);
    }
}
