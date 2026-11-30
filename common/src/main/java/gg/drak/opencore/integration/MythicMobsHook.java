package gg.drak.opencore.integration;

import gg.drak.opencore.OpenCore;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Reads which MythicMobs mob an entity is. MythicMobs is not published to the repositories
 * OpenCore builds from, so its API is looked up by name:
 * {@code MythicBukkit.inst().getMobManager().getActiveMob(uuid)}, then the active mob's
 * {@code getMobType()}, which is the internal name (or a {@code MythicMob} whose
 * {@code getInternalName()} is). The lookups are cached per plugin instance. If the API no
 * longer matches, a warning is logged once and every entity reads as a plain vanilla mob.
 */
final class MythicMobsHook {
    private static Plugin resolvedFor;
    private static boolean broken;
    private static Method inst;
    private static Method getMobManager;
    private static Method getActiveMob;

    private MythicMobsHook() {
    }

    /** The MythicMobs internal name of {@code entity}, or null when it is not a MythicMobs mob. */
    static String type(Entity entity) {
        if (entity == null || plugin() == null) {
            return null;
        }
        try {
            Object manager = getMobManager.invoke(inst.invoke(null));
            Object found = manager == null ? null : getActiveMob.invoke(manager, entity.getUniqueId());
            Object mob = found instanceof Optional<?> optional ? optional.orElse(null) : found;
            if (mob == null) {
                return null;
            }
            Object type = mob.getClass().getMethod("getMobType").invoke(mob);
            if (type != null && !(type instanceof String)) {
                type = type.getClass().getMethod("getInternalName").invoke(type);
            }
            return type == null ? null : type.toString();
        } catch (InvocationTargetException thrownByMythicMobs) {
            return null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            fail(exception);
            return null;
        }
    }

    private static Plugin plugin() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("MythicMobs");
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
        try {
            Class<?> mythic = Class.forName("io.lumine.mythic.bukkit.MythicBukkit", true, plugin.getClass().getClassLoader());
            inst = mythic.getMethod("inst");
            getMobManager = mythic.getMethod("getMobManager");
            getActiveMob = getMobManager.getReturnType().getMethod("getActiveMob", UUID.class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            fail(exception);
        }
    }

    private static void fail(Throwable cause) {
        if (broken) {
            return;
        }
        broken = true;
        OpenCore.getInstance().logWarning("MythicMobs " + resolvedFor.getDescription().getVersion()
                + " does not match the API OpenCore expects; MythicMobs mobs count as vanilla mobs. (" + cause + ")");
    }
}
