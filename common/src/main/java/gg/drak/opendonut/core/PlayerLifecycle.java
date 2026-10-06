package gg.drak.opendonut.core;

import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.OpenDonut;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Loads per-player data before a player finishes logging in and releases it after they
 * leave.
 *
 * <p>Loads run on the database thread while the async pre-login thread waits for them.
 * Because that thread also runs every queued write in order, a player who quits and
 * rejoins at once always reads the data their quit just saved.
 */
public final class PlayerLifecycle implements Listener {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Database database = OpenDonut.getInstance().getDatabase();
    private final List<PlayerData> handlers = new CopyOnWriteArrayList<>();
    private final Set<UUID> loaded = ConcurrentHashMap.newKeySet();

    public void register(PlayerData handler) {
        handlers.add(handler);
    }

    /** Registers {@code handler} ahead of every other, so it loads and unloads first. */
    public void registerFirst(PlayerData handler) {
        handlers.add(0, handler);
    }

    /** Loads everyone already online, for a plugin enable while players are connected. */
    public void loadOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            load(player.getUniqueId(), player.getName());
            joined(player);
        }
    }

    /** Releases everyone online, for plugin disable. */
    public void unloadOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            unload(player);
        }
    }

    public boolean isLoaded(UUID uuid) {
        return loaded.contains(uuid);
    }

    /**
     * Runs last, so a login another plugin refuses (whitelist, maintenance, bans) never
     * loads data that no quit event would ever release.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }
        load(event.getUniqueId(), event.getName());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!loaded.contains(player.getUniqueId())) {
            // Pre-login was skipped (another plugin allowed the login late); load inline.
            load(player.getUniqueId(), player.getName());
        }
        joined(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        unload(event.getPlayer());
    }

    private void load(UUID uuid, String name) {
        try {
            database.supply(() -> {
                for (PlayerData handler : handlers) {
                    try {
                        handler.load(uuid, name);
                    } catch (Throwable throwable) {
                        plugin.logSevere("Failed to load " + handler.getClass().getSimpleName() + " data for " + name, throwable);
                    }
                }
                return null;
            }).join();
        } catch (RuntimeException exception) {
            plugin.logSevere("Failed to load player data for " + name, exception);
        }
        loaded.add(uuid);
    }

    private void joined(Player player) {
        for (PlayerData handler : handlers) {
            try {
                handler.joined(player);
            } catch (Throwable throwable) {
                plugin.logSevere("Join handling failed in " + handler.getClass().getSimpleName(), throwable);
            }
        }
    }

    private void unload(Player player) {
        for (PlayerData handler : handlers) {
            try {
                handler.unload(player);
            } catch (Throwable throwable) {
                plugin.logSevere("Failed to unload " + handler.getClass().getSimpleName() + " data for " + player.getName(), throwable);
            }
        }
        loaded.remove(player.getUniqueId());
    }

    /** A feature's per-player data. */
    public interface PlayerData {
        /** Reads the player's data into memory. Runs on the database thread, so blocking calls are fine. */
        void load(UUID uuid, String name) throws Exception;

        /** The player is now in the world. Runs on the main thread. */
        default void joined(Player player) {
        }

        /** The player left; queue any save and drop the cache. Runs on the main thread. */
        void unload(Player player);
    }
}
