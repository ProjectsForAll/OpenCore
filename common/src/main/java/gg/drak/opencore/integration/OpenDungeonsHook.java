package gg.drak.opencore.integration;

import gg.drak.opencore.OpenCore;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

/**
 * Reads OpenDungeons' runs and dungeon world. OpenDungeons is not published to any
 * repository, so its public getters are looked up by name: {@code getRuns().runOf(uuid)}
 * (with the run's {@code getKit()}), {@code getRuns().spectatedBy(uuid)} and
 * {@code getDungeonWorld().contains(world)}. The plugin is found under its name
 * {@code OpenDungeons}, or {@code DungeonQuest}, the name its older builds load under; those
 * builds have no {@code spectatedBy}, so nobody counts as spectating there. The lookups are
 * cached per plugin instance, so a reloaded OpenDungeons is resolved again. If its API no
 * longer matches, a warning is logged once and every query answers as if OpenDungeons were
 * absent. An exception thrown inside OpenDungeons only fails that one query.
 */
final class OpenDungeonsHook {
    static final String NAME = "OpenDungeons";
    static final String OLD_NAME = "DungeonQuest";

    private static Plugin resolvedFor;
    private static boolean broken;
    private static Method getRuns;
    private static Method runOf;
    private static Method spectatedBy;
    private static Method getDungeonWorld;
    private static Method worldContains;
    private static Method getKit;

    private OpenDungeonsHook() {
    }

    /** Whether OpenDungeons is installed and enabled, under its current or its old name. */
    static boolean enabled() {
        return Bukkit.getPluginManager().isPluginEnabled(NAME) || Bukkit.getPluginManager().isPluginEnabled(OLD_NAME);
    }

    /** The player's {@code RunInstance}, or null when they are in no run. */
    static Object run(UUID uuid) {
        return query(false, uuid);
    }

    /** The {@code RunInstance} the player is watching as a spectator, or null when they watch none. */
    static Object spectating(UUID uuid) {
        return query(true, uuid);
    }

    /** Whether {@code run} hands its players a kit instead of letting them keep their inventory. */
    static boolean hasKit(Object run) {
        if (run == null || plugin() == null) {
            return false;
        }
        try {
            if (getKit == null) {
                getKit = run.getClass().getMethod("getKit");
            }
            return getKit.invoke(run) != null;
        } catch (InvocationTargetException thrownByOpenDungeons) {
            return false;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            fail(exception);
            return false;
        }
    }

    /** Whether {@code world} is OpenDungeons' dungeons world, where every run and edit instance lives. */
    static boolean isDungeonWorld(World world) {
        Plugin plugin = plugin();
        if (plugin == null || world == null) {
            return false;
        }
        try {
            Object dungeonWorld = getDungeonWorld.invoke(plugin);
            return dungeonWorld != null && Boolean.TRUE.equals(worldContains.invoke(dungeonWorld, world));
        } catch (InvocationTargetException thrownByOpenDungeons) {
            return false;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            fail(exception);
            return false;
        }
    }

    /** Calls {@code runOf} or {@code spectatedBy} for a player; null when that lookup does not exist. */
    private static Object query(boolean spectating, UUID uuid) {
        Plugin plugin = plugin();
        if (plugin == null || uuid == null) {
            return null;
        }
        // Read only after plugin(), which resolves the methods of the instance loaded now.
        Method method = spectating ? spectatedBy : runOf;
        if (method == null) {
            return null;
        }
        try {
            Object runs = getRuns.invoke(plugin);
            return runs == null ? null : method.invoke(runs, uuid);
        } catch (InvocationTargetException thrownByOpenDungeons) {
            return null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            fail(exception);
            return null;
        }
    }

    private static Plugin plugin() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin(NAME);
        if (plugin == null) {
            plugin = Bukkit.getPluginManager().getPlugin(OLD_NAME);
        }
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
        getKit = null;
        spectatedBy = null;
        try {
            getRuns = plugin.getClass().getMethod("getRuns");
            runOf = getRuns.getReturnType().getMethod("runOf", UUID.class);
            getDungeonWorld = plugin.getClass().getMethod("getDungeonWorld");
            worldContains = getDungeonWorld.getReturnType().getMethod("contains", World.class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            fail(exception);
            return;
        }
        try {
            spectatedBy = getRuns.getReturnType().getMethod("spectatedBy", UUID.class);
        } catch (NoSuchMethodException olderBuild) {
            // Builds without spectators: nobody is ever spectating a run.
        } catch (RuntimeException | LinkageError exception) {
            fail(exception);
        }
    }

    private static void fail(Throwable cause) {
        if (broken) {
            return;
        }
        broken = true;
        OpenCore.getInstance().logWarning(resolvedFor.getName() + " " + resolvedFor.getDescription().getVersion()
                + " does not match the API OpenCore expects; dungeon-aware features are off. (" + cause + ")");
    }
}
