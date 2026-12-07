package gg.drak.opencore.admin;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.util.PermissionHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginDescriptionFile;

/**
 * Every permission node OpenCore declares: the {@code permissions:} section of
 * {@code plugin.yml} and the {@code permission:} of each command, under their
 * {@code opencore} names. Nodes built at run time, such as {@code opencore.homes.<n>},
 * have no fixed list and are not included.
 */
final class PermissionCatalog {
    /** A permission node, its description and its {@code plugin.yml} default. */
    record Entry(String node, String description, PermissionDefault fallback) {
    }

    private PermissionCatalog() {
    }

    /** Every declared node, sorted by name. */
    static List<Entry> all() {
        PluginDescriptionFile description = OpenCore.getInstance().getDescription();
        Map<String, Entry> out = new TreeMap<>();
        for (Permission permission : description.getPermissions()) {
            add(out, permission.getName(), permission.getDescription(), permission.getDefault());
        }
        for (Map.Entry<String, Map<String, Object>> command : description.getCommands().entrySet()) {
            Object permission = command.getValue().get("permission");
            if (permission == null) {
                continue;
            }
            for (String node : permission.toString().split(";")) {
                add(out, node, "/" + command.getKey(), Permission.DEFAULT_PERMISSION);
            }
        }
        return new ArrayList<>(out.values());
    }

    /** Adds a node unless an entry for it is already there; the {@code permissions:} section is read first and wins. */
    private static void add(Map<String, Entry> out, String node, String description, PermissionDefault fallback) {
        if (node == null || node.isBlank() || !PermissionHelper.isOwn(node)) {
            return;
        }
        String modern = PermissionHelper.modern(node);
        out.putIfAbsent(modern, new Entry(modern, description == null ? "" : description, fallback));
    }

    /** The node's {@code plugin.yml} default as written there: {@code true}, {@code false}, {@code op} or {@code not op}. */
    static String defaultName(PermissionDefault fallback) {
        return switch (fallback) {
            case TRUE -> "true";
            case FALSE -> "false";
            case OP -> "op";
            case NOT_OP -> "not op";
        };
    }
}
