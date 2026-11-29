package gg.drak.opencore.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Permission checks that accept both OpenCore's {@code opencore.*} nodes and the
 * {@code donut*} / {@code opendonut.*} nodes servers granted before the rename.
 *
 * <p>Every OpenCore node has the form {@code opencore.<rest>}. Its former names are:
 * <ul>
 *   <li>{@code donutsmpcore.<rest>}, {@code donutcore.<rest>} and {@code opendonut.<rest>};</li>
 *   <li>{@code donut<group>.<tail>} when {@code <rest>} is {@code <group>.<tail>} for one of
 *       the {@link #GROUPS}, so {@code opencore.homes.5} was {@code donuthomes.5} and
 *       {@code opencore.rtp.use} was {@code donutrtp.use}.</li>
 * </ul>
 *
 * <p>A node granted or denied explicitly wins, the {@code opencore} name first, then the
 * former names in the order {@link #legacy} lists them. Only when none of them is set does
 * the {@code opencore} node's default from {@code plugin.yml} decide, and a former name
 * that is denied turns off a node the player would only get through that default (Bukkit
 * cannot tell a default grant from an explicit one). A former name counts
 * only when it is actually set (directly, through a group or through a wildcard such as
 * {@code donutsmpcore.*}): Bukkit treats an unknown node as {@code default: op}, so a plain
 * {@code hasPermission} on it would hand operators every {@code default: false} node.
 */
@UtilityClass
public class PermissionHelper {
    /** The root of every OpenCore permission node. */
    public static final String ROOT = "opencore";

    /** Former roots whose nodes map straight onto {@code opencore.<rest>}. */
    private static final List<String> FLAT_ROOTS = List.of("donutsmpcore", "donutcore", "opendonut");

    /** Feature groups whose former root was {@code donut<group>}, mapping onto {@code opencore.<group>.<tail>}. */
    public static final List<String> GROUPS = List.of(
            "alias", "back", "cc", "credits", "homes", "invs", "items", "lobby", "punishments", "rtp", "tags");

    private static final String PREFIX = ROOT + ".";
    private static final String GROUP_ROOT = "donut";

    /**
     * The {@code opencore} name of {@code node}. A former name is translated, an
     * {@code opencore} node is returned as it is (lower-cased), and any other node, which
     * is not OpenCore's, is returned unchanged.
     */
    public static String modern(String node) {
        String lower = node.trim().toLowerCase(Locale.ROOT);
        if (lower.equals(ROOT) || lower.startsWith(PREFIX)) {
            return lower;
        }
        int dot = lower.indexOf('.');
        String root = dot < 0 ? lower : lower.substring(0, dot);
        String rest = dot < 0 ? "" : lower.substring(dot + 1);
        if (FLAT_ROOTS.contains(root)) {
            return rest.isEmpty() ? ROOT : PREFIX + rest;
        }
        if (root.startsWith(GROUP_ROOT) && GROUPS.contains(root.substring(GROUP_ROOT.length()))) {
            String group = root.substring(GROUP_ROOT.length());
            return rest.isEmpty() ? PREFIX + group : PREFIX + group + "." + rest;
        }
        return node;
    }

    /** Whether {@code node}, in either naming, is one of OpenCore's. */
    public static boolean isOwn(String node) {
        String modern = modern(node);
        return modern.equals(ROOT) || modern.startsWith(PREFIX);
    }

    /**
     * The former names of {@code node} (in either naming), most specific first, without
     * the {@code opencore} name itself. Empty for a node that is not OpenCore's.
     */
    public static List<String> legacy(String node) {
        String modern = modern(node);
        if (!modern.startsWith(PREFIX)) {
            return List.of();
        }
        String rest = modern.substring(PREFIX.length());
        List<String> out = new ArrayList<>(FLAT_ROOTS.size() + 1);
        int dot = rest.indexOf('.');
        String group = dot < 0 ? rest : rest.substring(0, dot);
        if (GROUPS.contains(group)) {
            out.add(dot < 0 ? GROUP_ROOT + group : GROUP_ROOT + group + rest.substring(dot));
        }
        for (String root : FLAT_ROOTS) {
            out.add(root + "." + rest);
        }
        return out;
    }

    /** The {@code opencore} name of {@code node} followed by its former names. */
    public static List<String> equivalents(String node) {
        Set<String> out = new LinkedHashSet<>();
        out.add(modern(node));
        out.addAll(legacy(node));
        return List.copyOf(out);
    }

    /**
     * Whether {@code who} has {@code node}, which may be given in either naming. A node
     * that is not OpenCore's is checked as it is.
     */
    public static boolean has(Permissible who, String node) {
        if (who == null || node == null || node.isBlank()) {
            return false;
        }
        if (!isOwn(node)) {
            return who.hasPermission(node);
        }
        String modern = modern(node);
        if (who.isPermissionSet(modern)) {
            boolean granted = who.hasPermission(modern);
            // Bukkit and LuckPerms report a node granted by its plugin.yml default as set,
            // so for those a denial under a former name, e.g. a negated donutrtp.use, is
            // the only sign the owner wants it off.
            return granted && !(grantedByDefault(who, modern) && deniedByFormerName(who, modern));
        }
        for (String former : legacy(modern)) {
            if (who.isPermissionSet(former)) {
                return who.hasPermission(former);
            }
        }
        return who.hasPermission(modern);
    }

    /** The default of a registered permission, or null; replaceable so tests run without a server. */
    static Function<String, PermissionDefault> defaults = node -> {
        Permission permission = Bukkit.getServer() == null ? null : Bukkit.getPluginManager().getPermission(node);
        return permission == null ? null : permission.getDefault();
    };

    private static boolean grantedByDefault(Permissible who, String modern) {
        PermissionDefault value = defaults.apply(modern);
        return value != null && value.getValue(who.isOp());
    }

    private static boolean deniedByFormerName(Permissible who, String modern) {
        for (String former : legacy(modern)) {
            if (who.isPermissionSet(former) && !who.hasPermission(former)) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code node}, under its {@code opencore} name or any former name, is explicitly set for {@code who}. */
    public static boolean isSet(Permissible who, String node) {
        if (who == null || node == null || node.isBlank()) {
            return false;
        }
        for (String name : equivalents(node)) {
            if (who.isPermissionSet(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Lets the {@code permission:} of each of {@code plugin}'s commands accept the former
     * names too. Bukkit checks that permission itself before the command runs, accepting
     * any of several nodes separated by {@code ;}, so each command's permission becomes
     * its {@code opencore} node followed by the former names.
     *
     * <p>The former names are registered with {@code default: false} first. Unregistered,
     * Bukkit would treat them as {@code default: op} and let every operator through a
     * command whose {@code opencore} node is {@code default: false}.
     */
    public static void applyToCommands(JavaPlugin plugin) {
        PluginManager manager = Bukkit.getPluginManager();
        for (String name : plugin.getDescription().getCommands().keySet()) {
            PluginCommand command = plugin.getCommand(name);
            if (command == null || command.getPermission() == null || command.getPermission().isBlank()) {
                continue;
            }
            Set<String> nodes = new LinkedHashSet<>();
            for (String node : command.getPermission().split(";")) {
                if (node.isBlank()) {
                    continue;
                }
                nodes.add(modern(node));
                for (String former : legacy(node)) {
                    if (manager.getPermission(former) == null) {
                        manager.addPermission(new Permission(former,
                                "Former name of " + modern(node) + "; still accepted.", PermissionDefault.FALSE));
                    }
                    nodes.add(former);
                }
            }
            command.setPermission(String.join(";", nodes));
        }
    }
}
