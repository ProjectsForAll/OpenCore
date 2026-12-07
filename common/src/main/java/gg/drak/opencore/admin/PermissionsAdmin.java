package gg.drak.opencore.admin;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.integration.PermissionTarget;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Players;
import gg.drak.opencore.util.Text;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.Permission;

/**
 * {@code /opencore admin permissions (list (<page>)|gui <luckperms-group|luckperms-player>)}.
 *
 * <p>{@code list} prints every node from {@link PermissionCatalog} a page at a time.
 * {@code gui} opens a menu of the same nodes for one LuckPerms group or player, where
 * each node can be set to true or false, or unset, on that group or player directly.
 * Unsetting a {@code default: true} node does not take it away, so the menu sets nodes
 * to an explicit {@code false} to turn them off.
 */
final class PermissionsAdmin {
    static final String VIEW = "opencore.commands.admin.permissions.default";
    static final String LIST = "opencore.commands.admin.permissions.list";
    static final String GUI = "opencore.commands.admin.permissions.gui";
    private static final int PAGE_SIZE = 10;

    private final OpenCore plugin = OpenCore.getInstance();

    /**
     * Whether {@code sender} may run {@code list}. The console always may: the nodes are
     * {@code default: false}, which Bukkit leaves false for the console too.
     */
    static boolean mayList(CommandSender sender) {
        return sender instanceof ConsoleCommandSender
                || PermissionHelper.has(sender, VIEW) && PermissionHelper.has(sender, LIST);
    }

    /** Whether {@code sender} may run {@code gui}. */
    static boolean mayOpenGui(CommandSender sender) {
        return sender instanceof ConsoleCommandSender
                || PermissionHelper.has(sender, VIEW) && PermissionHelper.has(sender, GUI);
    }

    /** {@code /opencore admin permissions list (<page>)} */
    void list(CommandSender sender, int page) {
        List<PermissionCatalog.Entry> entries = PermissionCatalog.all();
        int pages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int current = Compat.clamp(page, 1, pages);
        msg(sender, "admin.permissions.list-header", "page", current, "pages", pages, "count", entries.size());
        int start = (current - 1) * PAGE_SIZE;
        for (PermissionCatalog.Entry entry : entries.subList(start, Math.min(entries.size(), start + PAGE_SIZE))) {
            Component hover = plugin.getMessages().component("admin.permissions.list-hover",
                    "description", entry.description(), "default", PermissionCatalog.defaultName(entry.fallback()));
            Text.send(sender, plugin.getMessages().component("admin.permissions.list-line", "permission", entry.node(),
                            "default", PermissionCatalog.defaultName(entry.fallback()), "description", entry.description())
                    .hoverEvent(HoverEvent.showText(hover))
                    .clickEvent(ClickEvent.copyToClipboard(entry.node())));
        }
        if (pages > 1) {
            String root = "/opencore admin permissions list ";
            Text.send(sender, plugin.getMessages().component("admin.permissions.list-prev")
                    .clickEvent(ClickEvent.runCommand(root + Math.max(1, current - 1)))
                    .append(plugin.getMessages().component("admin.permissions.list-page", "page", current, "pages", pages))
                    .append(plugin.getMessages().component("admin.permissions.list-next")
                            .clickEvent(ClickEvent.runCommand(root + Math.min(pages, current + 1)))));
        }
    }

    /** {@code /opencore admin permissions gui <luckperms-group|luckperms-player>} */
    void gui(Player player, String name) {
        if (!Integrations.luckPerms()) {
            msg(player, "admin.permissions.no-luckperms");
            return;
        }
        msg(player, "admin.permissions.loading", "target", name);
        Integrations.permissionTarget(name).whenComplete((target, error) -> TaskManager.runTask(player, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (error != null) {
                plugin.logSevere("Could not load LuckPerms group or player " + name, error);
                msg(player, "general.error");
            } else if (target == null) {
                msg(player, "admin.permissions.unknown-target", "target", name);
            } else {
                new PermissionsMenu(player, target).open();
            }
        }));
    }

    /** LuckPerms group names and online player names, for tab completion. */
    static List<String> targets() {
        Set<String> out = new TreeSet<>(Integrations.luckPermsGroups());
        out.addAll(Players.onlineNames(""));
        return new ArrayList<>(out);
    }

    private void msg(CommandSender to, String path, Object... placeholders) {
        plugin.getMessages().send(to, path, placeholders);
    }

    /** The permission menu for one LuckPerms group or player. */
    private final class PermissionsMenu extends PagedMenu<PermissionCatalog.Entry> {
        private final PermissionTarget target;
        /** The target's own nodes as last saved, plus changes still being saved. */
        private final Map<String, Boolean> values;

        PermissionsMenu(Player player, PermissionTarget target) {
            super(player, Lang.text(target.group() ? "menus.permissions.title-group" : "menus.permissions.title-player",
                    "target", target.name()), 6);
            this.target = target;
            this.values = new HashMap<>(target.permissions());
        }

        @Override
        protected List<PermissionCatalog.Entry> entries() {
            List<PermissionCatalog.Entry> entries = PermissionCatalog.all();
            Set<String> listed = new TreeSet<>();
            entries.forEach(entry -> listed.add(entry.node()));
            // Nodes with no fixed list, such as opencore.homes.5, still show when the target has one set.
            new TreeSet<>(values.keySet()).stream()
                    .filter(node -> PermissionHelper.isOwn(node) && !node.contains("*") && !listed.contains(node))
                    .forEach(node -> entries.add(new PermissionCatalog.Entry(node,
                            Lang.text("menus.permissions.unlisted"), Permission.DEFAULT_PERMISSION)));
            return entries;
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected ItemStack render(PermissionCatalog.Entry entry) {
            Boolean value = values.get(entry.node());
            Material icon = value == null ? Material.GRAY_DYE : value ? Material.LIME_DYE : Material.RED_DYE;
            String state = value == null ? "menus.permissions.state-unset"
                    : value ? "menus.permissions.state-true" : "menus.permissions.state-false";
            return Items.of(icon)
                    .name(Lang.text("menus.permissions.entry.name", "permission", entry.node()))
                    .lore(Lang.lines("menus.permissions.entry.lore", "description", entry.description(),
                            "default", PermissionCatalog.defaultName(entry.fallback()), "state", Lang.text(state)))
                    .build();
        }

        @Override
        protected void onClick(PermissionCatalog.Entry entry, InventoryClickEvent event) {
            if (!mayOpenGui(getPlayer())) {
                plugin.getMessages().send(getPlayer(), "general.no-permission");
                getPlayer().closeInventory();
                return;
            }
            String node = entry.node();
            boolean clear = event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT;
            Boolean next = clear ? null : !Boolean.TRUE.equals(values.get(node));
            if (clear && !values.containsKey(node)) {
                return;
            }
            Boolean before = values.get(node);
            put(node, next);
            refresh();
            Player player = getPlayer();
            Integrations.setPermission(target, node, next).whenComplete((ignored, error) -> TaskManager.runTask(player, () -> {
                if (error != null) {
                    plugin.logSevere("Could not set " + node + " on LuckPerms " + target.name(), error);
                    put(node, before);
                    plugin.getMessages().send(player, "general.error");
                } else {
                    plugin.getMessages().send(player, "admin.permissions.set", "permission", node,
                            "target", target.name(), "state", next == null ? "unset" : next.toString());
                }
                if (player.isOnline() && getInventory() != null
                        && java.util.Objects.equals(Compat.topInventory(player), getInventory())) {
                    refresh();
                }
            }));
        }

        private void put(String node, Boolean value) {
            if (value == null) {
                values.remove(node);
            } else {
                values.put(node.toLowerCase(Locale.ROOT), value);
            }
        }
    }
}
