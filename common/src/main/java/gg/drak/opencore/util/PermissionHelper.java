package gg.drak.opencore.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
 * Permission checks that accept OpenCore's current {@code opencore.*} nodes together with
 * every name the same node had before: its earlier {@code opencore.*} name and the
 * {@code donut*} / {@code opendonut.*} nodes servers granted before that.
 *
 * <p>Current nodes follow {@code agent-docs/permission-docs.md}: {@code opencore.<feature>.<sub>}
 * for features and {@code opencore.commands.<command>.<sub>} (with {@code default} for plain
 * use) for commands. A node in {@link #RENAMED} or under one of the {@link #RENAMED_PREFIXES}
 * had an earlier {@code opencore} name, so {@code opencore.commands.rtp.default} was
 * {@code opencore.rtp.use}. Several current nodes can share one earlier name, as the nine
 * workstation commands share {@code opencore.workbench}.
 *
 * <p>An {@code opencore.<rest>} name, current or earlier, also had these names:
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

    /** Current nodes with an earlier {@code opencore} name, both without the {@code opencore.} root: current to earlier. */
    static final Map<String, String> RENAMED;

    /** Current node prefixes whose nodes had an earlier {@code opencore} prefix: current to earlier. */
    static final Map<String, String> RENAMED_PREFIXES = Map.of(
            "commands.enchant.", "items.enchant.",
            "commands.rename.color.", "items.rename.color.",
            "commands.rename.style.", "items.rename.style.",
            "commands.invsee.", "staff.invsee.");

    /** Earlier names that belong to exactly one current node: earlier to current. */
    private static final Map<String, String> CURRENT;

    static {
        Map<String, String> renamed = new LinkedHashMap<>();
        // Command gates: the plugin.yml permission of each command.
        gate(renamed, "afk", "afk");
        gate(renamed, "staff.air", "air");
        gate(renamed, "alias.admin", "aliaseditor");
        gate(renamed, "back.use.back", "back");
        gate(renamed, "staff.broadcast", "broadcast");
        gate(renamed, "homes.cmi", "cmihomes", "donuthomes");
        gate(renamed, "collections.admin", "collectionsadmin");
        gate(renamed, "collections.shop", "collectionshop");
        gate(renamed, "credits.admin", "creditseditor");
        gate(renamed, "customenchant.admin", "customenchant");
        gate(renamed, "back.use.death", "dback");
        gate(renamed, "crates.admin", "setcrate", "delcrate");
        gate(renamed, "admin", "eco", "setspawn", "setmainspawn", "mainspawnjoin", "donutcorewand",
                "setwarp", "delwarp", "rtpzone", "donutdb", "reload", "version");
        gate(renamed, "guis.admin", "donutguis");
        gate(renamed, "invs.restore", "donutinvs");
        gate(renamed, "staff.down", "down");
        gate(renamed, "items.enchant", "enchant");
        gate(renamed, "enderchest.use", "enderchest");
        gate(renamed, "explosiontoggle", "explosiontoggle");
        gate(renamed, "staff.extinguish", "extinguish");
        gate(renamed, "staff.feed", "feed");
        gate(renamed, "staff.findplayer", "findplayer");
        gate(renamed, "staff.fly", "fly");
        gate(renamed, "staff.flyspeed", "flyspeed");
        gate(renamed, "staff.freeze", "freeze");
        gate(renamed, "staff.gamemode", "gmc", "gms", "gma", "gmsp");
        gate(renamed, "staff.god", "god");
        gate(renamed, "staff.hat", "hat");
        gate(renamed, "staff.head", "head");
        gate(renamed, "staff.heal", "heal");
        gate(renamed, "homes.others", "homeother");
        gate(renamed, "staff.item", "i");
        gate(renamed, "staff.invsee", "invsee");
        gate(renamed, "staff.jump", "jump");
        gate(renamed, "kill", "kill");
        gate(renamed, "maintenance", "maintenance");
        gate(renamed, "staff.near", "near");
        gate(renamed, "nick.use", "nick");
        gate(renamed, "staff.notarget", "notarget");
        gate(renamed, "nv", "nv");
        gate(renamed, "punishments.offend", "offend");
        gate(renamed, "placeholders", "placeholders");
        gate(renamed, "playtime", "playtime", "playtimetop");
        gate(renamed, "progression.admin", "progressionadmin");
        gate(renamed, "recipes", "recipes");
        gate(renamed, "items.rename", "rename");
        gate(renamed, "repair.use", "repair");
        gate(renamed, "rtp.use", "rtp");
        gate(renamed, "seereports", "seereports");
        gate(renamed, "serversettings", "serversettings");
        gate(renamed, "slayer.admin", "slayeradmin");
        gate(renamed, "cc.live.streamer", "streamer");
        gate(renamed, "staff.sudo", "sudo");
        gate(renamed, "tags.admin", "tag");
        gate(renamed, "time.set", "noon", "midnight", "day", "dawn", "morning", "sundown", "dusk");
        gate(renamed, "pacifism.toggle", "togglepvp");
        gate(renamed, "staff.top", "top");
        gate(renamed, "staff.tp", "tp", "tpo");
        gate(renamed, "staff.tphere", "tphere", "tpohere");
        gate(renamed, "staff.tppos", "tppos", "tpopos");
        gate(renamed, "trash.use", "trashcan");
        gate(renamed, "punishments.unban", "unban");
        gate(renamed, "staff.upper", "upper");
        gate(renamed, "admin.wipe", "wipe");
        gate(renamed, "withertoggle", "withertoggle");
        gate(renamed, "workbench", "workbench", "craft", "anvil", "stonecutter", "smith", "grindstone",
                "loom", "cartography", "enchanting");
        // Command gates checked in code, for commands without a plugin.yml permission.
        gate(renamed, "collections", "collections");
        gate(renamed, "slayer", "slayer");
        gate(renamed, "credits.use", "credits", "creditshop");
        gate(renamed, "credits.gift", "gift");
        gate(renamed, "cc.live.go-live", "imlive");
        gate(renamed, "time", "time");
        renamed.put("commands.admin.permissions.default", "permissions.view");
        // Sub-features of one command.
        renamed.put("commands.admin.permissions.gui", "commands.admin.gui");
        renamed.put("commands.back.others", "back.others");
        renamed.put("commands.back.others.teleport", "back.teleportothers");
        renamed.put("commands.bounty.admin", "bounty.admin");
        renamed.put("commands.collectionpoints.admin", "collections.admin");
        renamed.put("commands.collections.others", "collections.others");
        renamed.put("commands.community.admin", "community.admin");
        renamed.put("commands.credits.admin", "credits.admin");
        renamed.put("commands.credits.pay", "credits.pay");
        renamed.put("commands.enderchest.edit", "enderchest.edit");
        renamed.put("commands.enderchest.others", "enderchest.others");
        renamed.put("commands.ffa.admin", "ffa.admin");
        renamed.put("commands.gems.admin", "gems.admin");
        renamed.put("commands.homes.others", "homes.others");
        renamed.put("commands.imlive.others", "cc.live.go-live.others");
        renamed.put("commands.leaderboard.admin", "admin");
        renamed.put("commands.nick.color", "nick.color");
        renamed.put("commands.nick.others", "nick.others");
        renamed.put("commands.order.admin", "orders.admin");
        renamed.put("commands.playtime.others", "playtime.others");
        renamed.put("commands.profile.homes", "profile.homes");
        renamed.put("commands.progression.admin", "progression.admin");
        renamed.put("commands.recipes.refresh", "recipes.refresh");
        renamed.put("commands.repair.all", "repair.all");
        renamed.put("commands.repair.others", "repair.others");
        renamed.put("commands.shards.admin", "shards.admin");
        renamed.put("commands.slayer.others", "slayer.others");
        renamed.put("commands.stats.others", "stats.others");
        renamed.put("commands.time.set", "time.set");
        renamed.put("commands.togglepvp.force", "pacifism.force");
        renamed.put("commands.togglepvp.others", "pacifism.toggle.others");
        renamed.put("commands.votecredits.admin", "votecredits.admin");
        // Features.
        renamed.put("reports.bypass-cooldown", "seereports");
        renamed.put("reports.notify", "seereports");
        renamed.put("rtp.respawn.bypass", "respawnrtp.bypass");
        renamed.put("strictop.notify", "roles.staff.admin");
        RENAMED = Collections.unmodifiableMap(renamed);

        Map<String, String> current = new HashMap<>();
        Set<String> shared = new java.util.HashSet<>();
        renamed.forEach((now, before) -> {
            if (current.putIfAbsent(before, now) != null) {
                shared.add(before);
            }
        });
        shared.forEach(current::remove);
        CURRENT = Collections.unmodifiableMap(current);
    }

    /** Maps {@code opencore.commands.<command>.default} of each command to the earlier gate node. */
    private static void gate(Map<String, String> renamed, String before, String... commands) {
        for (String command : commands) {
            renamed.put("commands." + command + ".default", before);
        }
    }

    /** The earlier {@code opencore} name of {@code rest} (both without the root), or null if it had none. */
    static String earlier(String rest) {
        String before = RENAMED.get(rest);
        if (before != null) {
            return before;
        }
        for (Map.Entry<String, String> prefix : RENAMED_PREFIXES.entrySet()) {
            if (rest.startsWith(prefix.getKey()) && rest.length() > prefix.getKey().length()) {
                return prefix.getValue() + rest.substring(prefix.getKey().length());
            }
        }
        return null;
    }

    /** The current name of the earlier name {@code rest} (both without the root), or {@code rest} if it has none or several. */
    private static String current(String rest) {
        String now = CURRENT.get(rest);
        if (now != null) {
            return now;
        }
        if (RENAMED.containsValue(rest)) {
            return rest;
        }
        for (Map.Entry<String, String> prefix : RENAMED_PREFIXES.entrySet()) {
            if (rest.startsWith(prefix.getValue()) && rest.length() > prefix.getValue().length()) {
                return prefix.getKey() + rest.substring(prefix.getValue().length());
            }
        }
        return rest;
    }

    /**
     * The current {@code opencore} name of {@code node}, lower-cased. A former name is
     * translated; an earlier {@code opencore} name shared by several current nodes, such
     * as {@code opencore.workbench}, stays as it is, since no single current node replaces
     * it. A node that is not OpenCore's is returned unchanged.
     */
    public static String modern(String node) {
        String lower = node.trim().toLowerCase(Locale.ROOT);
        String opencore = opencoreName(lower);
        if (opencore == null) {
            return node;
        }
        return opencore.equals(ROOT) ? ROOT : PREFIX + current(opencore.substring(PREFIX.length()));
    }

    /** {@code lower} under the {@code opencore} root, translating the donut roots, or null if it is not OpenCore's. */
    private static String opencoreName(String lower) {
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
        return null;
    }

    /** Whether {@code node}, in either naming, is one of OpenCore's. */
    public static boolean isOwn(String node) {
        String modern = modern(node);
        return modern.equals(ROOT) || modern.startsWith(PREFIX);
    }

    /**
     * The former names of {@code node} (in any naming), most specific first, without the
     * current name itself: its earlier {@code opencore} name if it was renamed, then the
     * donut names of that earlier name (or of the current name if it was not renamed).
     * Empty for a node that is not OpenCore's.
     */
    public static List<String> legacy(String node) {
        String modern = modern(node);
        if (!modern.startsWith(PREFIX)) {
            return List.of();
        }
        String rest = modern.substring(PREFIX.length());
        String before = earlier(rest);
        List<String> out = new ArrayList<>(FLAT_ROOTS.size() + 2);
        if (before != null) {
            out.add(PREFIX + before);
            rest = before;
        }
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
