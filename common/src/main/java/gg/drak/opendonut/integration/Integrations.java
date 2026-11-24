package gg.drak.opendonut.integration;

import java.util.UUID;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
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

    public static boolean openDuels() {
        return Bukkit.getPluginManager().isPluginEnabled("OpenDuels");
    }

    /**
     * Whether OpenDuels has taken the player out of survival: fighting, waiting out a match's
     * countdown or end, spectating, or in a kit editor. Their survival state is stashed and
     * restored by OpenDuels, so survival features leave them alone meanwhile. Players waiting
     * in a queue are still playing survival and do not count.
     */
    public static boolean inDuels(Player player) {
        if (player == null || !openDuels()) {
            return false;
        }
        String state = OpenDuelsHook.state(player.getUniqueId());
        return "MATCH".equals(state) || "SPECTATING".equals(state) || "EDITING".equals(state);
    }

    /** Whether the player is a fighter in an OpenDuels match, including its countdown and end. */
    public static boolean inDuelMatch(Player player) {
        return player != null && openDuels() && "MATCH".equals(OpenDuelsHook.state(player.getUniqueId()));
    }

    /** Whether a location is inside an OpenDuels arena region. */
    public static boolean inDuelArena(Location location) {
        return location != null && openDuels() && OpenDuelsHook.inArena(location);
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

    /** Runs {@code listener} with a player's UUID whenever LuckPerms recalculates their data. */
    public static void onLuckPermsChange(Object plugin, Consumer<UUID> listener) {
        if (luckPerms()) {
            LuckPermsHook.subscribe(plugin, listener);
        }
    }
}
