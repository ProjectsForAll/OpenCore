package gg.drak.opendonut.settings;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;
import org.bukkit.entity.Player;

/** Stores each player's {@link Setting} values and notifies features when one changes. */
public final class PlayerSettings implements Module, PlayerLifecycle.PlayerData {
    private final DonutSMPCore plugin;
    private final Map<UUID, Map<Setting, Boolean>> cache = new ConcurrentHashMap<>();
    private final List<BiConsumer<Player, Setting>> listeners = new CopyOnWriteArrayList<>();
    private String table;

    public PlayerSettings(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        table = plugin.database().table("player_settings");
        plugin.database().schema("CREATE TABLE IF NOT EXISTS " + table + " ("
                + "uuid VARCHAR(36) NOT NULL, "
                + "setting VARCHAR(48) NOT NULL, "
                + "enabled INT NOT NULL, "
                + "PRIMARY KEY (uuid, setting))");
        plugin.lifecycle().register(this);
        new SettingsCommand(plugin);
    }

    @Override
    public void load(UUID uuid, String name) {
        Map<Setting, Boolean> values = new EnumMap<>(Setting.class);
        plugin.database().query("SELECT setting, enabled FROM " + table + " WHERE uuid = ?", row -> {
            Setting setting = Setting.byId(row.getString("setting"));
            if (setting != null) {
                values.put(setting, row.getInt("enabled") != 0);
            }
            return null;
        }, uuid);
        cache.put(uuid, values);
    }

    @Override
    public void unload(Player player) {
        cache.remove(player.getUniqueId());
    }

    /** The player's value, or the setting's default when they have not changed it. */
    public boolean is(UUID uuid, Setting setting) {
        Map<Setting, Boolean> values = cache.get(uuid);
        if (values == null) {
            return setting.defaultValue();
        }
        return values.getOrDefault(setting, setting.defaultValue());
    }

    public boolean is(Player player, Setting setting) {
        return is(player.getUniqueId(), setting);
    }

    public void set(Player player, Setting setting, boolean value) {
        cache.computeIfAbsent(player.getUniqueId(), ignored -> new EnumMap<>(Setting.class)).put(setting, value);
        UUID uuid = player.getUniqueId();
        plugin.database().run(() -> plugin.database().update(
                plugin.database().upsert(table, new String[]{"uuid", "setting"}, new String[]{"enabled"}),
                uuid, setting.id(), value));
        for (BiConsumer<Player, Setting> listener : listeners) {
            listener.accept(player, setting);
        }
    }

    public boolean toggle(Player player, Setting setting) {
        boolean value = !is(player, setting);
        set(player, setting, value);
        return value;
    }

    /** Called with the player and setting after any change, on the player's thread. */
    public void onChange(BiConsumer<Player, Setting> listener) {
        listeners.add(listener);
    }

    /** Removes every stored preference for a player (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        Map<Setting, Boolean> values = cache.get(uuid);
        if (values != null) {
            values.clear();
        }
        plugin.database().run(() -> plugin.database().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
    }
}
