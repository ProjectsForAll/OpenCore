package gg.drak.opencore.integration;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * Optional plugins. Each check happens at call time, and the classes that touch a soft
 * dependency's API are only loaded when that plugin is present.
 */
@UtilityClass
public class Integrations {
    public static boolean placeholderApi() {
        return Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
    }

    public static boolean luckPerms() {
        return Bukkit.getPluginManager().isPluginEnabled("LuckPerms");
    }

    public static boolean worldGuard() {
        return Bukkit.getPluginManager().isPluginEnabled("WorldGuard");
    }

    public static boolean worldEdit() {
        return Bukkit.getPluginManager().isPluginEnabled("WorldEdit")
                || Bukkit.getPluginManager().isPluginEnabled("FastAsyncWorldEdit");
    }

    public static boolean fancyHolograms() {
        return Bukkit.getPluginManager().isPluginEnabled("FancyHolograms");
    }

    public static boolean openDungeons() {
        return OpenDungeonsHook.enabled();
    }

    public static boolean mythicMobs() {
        return Bukkit.getPluginManager().isPluginEnabled("MythicMobs");
    }

    /** NuVotifier and its forks all register under the original plugin's name. */
    public static boolean votifier() {
        return Bukkit.getPluginManager().isPluginEnabled("Votifier");
    }

    public static boolean lands() {
        return Bukkit.getPluginManager().isPluginEnabled("Lands");
    }

    /** Ends the player's Lands combat tag, if Lands is installed and has one on them. */
    public static void clearLandsCombatTag(Player player) {
        if (player == null || !lands()) {
            return;
        }
        try {
            LandsHook.clearCombatTag(player);
        } catch (Throwable throwable) {
            // An unexpected Lands version; its tag then stays as Lands set it.
        }
    }

    /** The MythicMobs internal name of {@code entity}, or null when it is a plain vanilla mob. */
    public static String mythicMobType(Entity entity) {
        return entity != null && mythicMobs() ? MythicMobsHook.type(entity) : null;
    }

    /**
     * Whether the player is inside an OpenDungeons run: in a run and inside the dungeons world
     * (playing, dead there or spectating after running out of lives), or watching a run there
     * as a spectator. Players whose party is still waiting for the map to load are standing
     * where they were and still count as playing survival. A run is played under its own
     * rules, so survival features leave everyone inside it alone meanwhile.
     */
    public static boolean inDungeon(Player player) {
        if (player == null || !openDungeons()) {
            return false;
        }
        UUID uuid = player.getUniqueId();
        return (OpenDungeonsHook.run(uuid) != null || OpenDungeonsHook.spectating(uuid) != null)
                && OpenDungeonsHook.isDungeonWorld(player.getWorld());
    }

    /**
     * Whether the player is playing an OpenDungeons run that set their inventory to a kit.
     * OpenDungeons gives back their own inventory and ender chest afterwards, so nothing held
     * meanwhile may be stored or backed up.
     */
    public static boolean inDungeonKit(Player player) {
        if (player == null || !openDungeons() || !OpenDungeonsHook.isDungeonWorld(player.getWorld())) {
            return false;
        }
        return OpenDungeonsHook.hasKit(OpenDungeonsHook.run(player.getUniqueId()));
    }

    /** Whether a location is in OpenDungeons' dungeons world, which holds every run and edit instance. */
    public static boolean inDungeonWorld(Location location) {
        return location != null && openDungeons() && OpenDungeonsHook.isDungeonWorld(location.getWorld());
    }

    /** Applies PlaceholderAPI placeholders when it is installed; otherwise returns the text unchanged. */
    public static String placeholders(OfflinePlayer player, String text) {
        if (text == null || text.indexOf('%') < 0 || !placeholderApi()) {
            return text;
        }
        try {
            return PapiHook.apply(player, text);
        } catch (Throwable throwable) {
            return text;
        }
    }

    public static String prefix(Player player) {
        return luckPerms() ? LuckPermsHook.prefix(player.getUniqueId()) : "";
    }

    public static String suffix(Player player) {
        return luckPerms() ? LuckPermsHook.suffix(player.getUniqueId()) : "";
    }

    public static String primaryGroup(Player player) {
        return luckPerms() ? LuckPermsHook.primaryGroup(player.getUniqueId()) : "";
    }

    /**
     * Whether an online player is in a LuckPerms group, directly or through inheritance.
     * Unlike checking {@code group.<name>}, ops and {@code *} holders are not counted as members.
     */
    public static boolean inGroup(UUID uuid, String group) {
        return luckPerms() && LuckPermsHook.inGroup(uuid, group);
    }

    /** Adds or removes a LuckPerms group for any player (offline players are loaded by LuckPerms). */
    public static void setGroup(UUID uuid, String group, boolean member) {
        if (luckPerms()) {
            LuckPermsHook.setGroup(uuid, group, member);
        }
    }

    /** Adds a LuckPerms group to any player for {@code millis}; LuckPerms removes it when it expires. */
    public static void addTemporaryGroup(UUID uuid, String group, long millis) {
        if (luckPerms()) {
            LuckPermsHook.addTemporaryGroup(uuid, group, millis);
        }
    }

    /** Runs {@code listener} with a player's UUID whenever LuckPerms recalculates their data. */
    public static void onLuckPermsChange(Object plugin, Consumer<UUID> listener) {
        if (luckPerms()) {
            LuckPermsHook.subscribe(plugin, listener);
        }
    }

    /** The names of every LuckPerms group, sorted; empty without LuckPerms. */
    public static List<String> luckPermsGroups() {
        return luckPerms() ? LuckPermsHook.groupNames() : List.of();
    }

    /**
     * The LuckPerms group named {@code name}, or failing that the player, with the permission
     * nodes set on it directly. Completes off the main thread, with null when there is no
     * such group or player or LuckPerms is not installed.
     */
    public static CompletableFuture<PermissionTarget> permissionTarget(String name) {
        return luckPerms() ? LuckPermsHook.findTarget(name) : CompletableFuture.completedFuture(null);
    }

    /**
     * Sets a permission node on a LuckPerms group or player to {@code value}, or unsets it
     * when {@code value} is null. Completes off the main thread once saved.
     */
    public static CompletableFuture<Void> setPermission(PermissionTarget target, String permission, Boolean value) {
        if (!luckPerms()) {
            return CompletableFuture.failedFuture(new IllegalStateException("LuckPerms is not installed"));
        }
        return LuckPermsHook.setPermission(target, permission, value);
    }
}
