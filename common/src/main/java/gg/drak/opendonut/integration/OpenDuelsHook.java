package gg.drak.opendonut.integration;

import gg.drak.opendonut.OpenDonut;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;

/**
 * Reads OpenDuels' player states and arena regions. OpenDuels is not published to any
 * repository, so its public getters are looked up by name: {@code getProfiles().get(uuid)
 * .getState()} and {@code getArenas().arenaAt(location)}. The lookups are cached per plugin
 * instance, so a reloaded OpenDuels is resolved again. If its API no longer matches, a
 * warning is logged once and every query answers as if OpenDuels were absent. An exception
 * thrown inside OpenDuels only fails that one query.
 */
final class OpenDuelsHook {
    private static Plugin resolvedFor;
    private static boolean broken;
    private static Method getProfiles;
    private static Method profileGet;
    private static Method getState;
    private static Method getArenas;
    private static Method arenaAt;

    private OpenDuelsHook() {
    }

    /** The name of the player's {@code ProfileState} (FREE, QUEUED, MATCH, SPECTATING, EDITING), or null. */
    static String state(UUID uuid) {
        Plugin plugin = plugin();
        if (plugin == null || uuid == null) {
            return null;
        }
        try {
            Object profiles = getProfiles.invoke(plugin);
            Object profile = profiles == null ? null : profileGet.invoke(profiles, uuid);
            if (profile == null) {
                return null;
            }
            if (getState == null) {
                getState = profile.getClass().getMethod("getState");
            }
            Object state = getState.invoke(profile);
            return state instanceof Enum<?> value ? value.name() : null;
        } catch (InvocationTargetException thrownByOpenDuels) {
            return null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            fail(exception);
            return null;
        }
    }

    /** Whether {@code location} is inside an OpenDuels arena region. */
    static boolean inArena(Location location) {
        Plugin plugin = plugin();
        if (plugin == null || location == null || location.getWorld() == null) {
            return false;
        }
        try {
            Object arenas = getArenas.invoke(plugin);
            return arenas != null && arenaAt.invoke(arenas, location) != null;
        } catch (InvocationTargetException thrownByOpenDuels) {
            return false;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            fail(exception);
            return false;
        }
    }

    private static Plugin plugin() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("OpenDuels");
        if (plugin == null || !plugin.isEnabled()) {
            return null;
        }
        if (plugin != resolvedFor) {
            resolve(plugin);
        }
        return broken ? null : plugin;
    }

    private static void resolve(Plugin plugin) {
        resolvedFor = plugin;
        broken = false;
        getState = null;
        try {
            getProfiles = plugin.getClass().getMethod("getProfiles");
            profileGet = getProfiles.getReturnType().getMethod("get", UUID.class);
            getArenas = plugin.getClass().getMethod("getArenas");
            arenaAt = getArenas.getReturnType().getMethod("arenaAt", Location.class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            fail(exception);
        }
    }

    private static void fail(Throwable cause) {
        if (broken) {
            return;
        }
        broken = true;
        OpenDonut.getInstance().logWarning("OpenDuels " + resolvedFor.getDescription().getVersion()
                + " does not match the API OpenDonut expects; duel-aware features are off. (" + cause + ")");
    }
}
