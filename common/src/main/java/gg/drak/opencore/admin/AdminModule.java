package gg.drak.opencore.admin;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.FeaturesConfig;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.database.DonutDbCommand;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.hologram.TextHologram;
import gg.drak.opencore.rules.Rule;
import gg.drak.opencore.server.ServerSetting;
import gg.drak.opencore.server.ServerSettingsModule;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /opencore}, whose subcommands are reload, version and {@link PermissionsAdmin}'s
 * {@code admin permissions}, and {@code /serversettings}, a hub with two menus:
 * the server-wide {@link ServerSetting}s, and the feature toggles, which flip any on/off
 * switch under {@code features:} or {@code commands:} in {@code config.yml} and save it.
 * Features read their switch each time they run, so changes apply at once.
 * {@code /donutguis} resets menu layouts to the bundled copies, and {@code /donutdb} moves
 * the data to the other database type.
 */
public final class AdminModule implements Module {
    private final OpenCore plugin = OpenCore.getInstance();

    @Override
    public void enable() {
        new CoreCommand();
        new ServerSettingsCommand();
        new GuiFilesCommand();
        new DonutDbCommand();
    }

    /**
     * {@code /opencore (reload|version|admin permissions (list (<page>)|gui <luckperms-group|luckperms-player>))}
     * (aliases {@code /donutsmpcore}, {@code /dsc}). The command has no {@code plugin.yml}
     * permission, so each subcommand checks its own: {@code opencore.commands.reload.default},
     * {@code opencore.commands.version.default}, and the {@link PermissionsAdmin} nodes for
     * {@code admin permissions}.
     */
    private final class CoreCommand extends OcCommand {
        private static final String RELOAD = "opencore.commands.reload.default";
        private static final String VERSION = "opencore.commands.version.default";
        private final PermissionsAdmin permissions = new PermissionsAdmin();

        CoreCommand() {
            super("donutsmpcore");
        }

        @Override
        protected void execute(CommandContext ctx) {
            String action = arg(ctx, 0).toLowerCase(java.util.Locale.ROOT);
            if (action.equals("admin")) {
                admin(ctx);
                return;
            }
            switch (action) {
                case "reload" -> {
                    if (!permitted(ctx, RELOAD)) {
                        return;
                    }
                    long start = System.nanoTime();
                    plugin.reloadAll();
                    msg(ctx, "general.reload-success", "ms", (System.nanoTime() - start) / 1_000_000L);
                }
                case "version" -> {
                    if (permitted(ctx, VERSION)) {
                        msg(ctx, "admin.version", "version", plugin.getDescription().getVersion(),
                                "database", plugin.getDatabase().isMysql() ? "MySQL" : "SQLite");
                    }
                }
                default -> {
                    if (gg.drak.opencore.util.PermissionHelper.has(ctx.getCommandSender(), RELOAD)
                            || gg.drak.opencore.util.PermissionHelper.has(ctx.getCommandSender(), VERSION)) {
                        msg(ctx, "admin.usage");
                    } else {
                        msg(ctx, "general.no-permission");
                    }
                }
            }
        }

        /** {@code /opencore admin permissions (list (<page>)|gui <luckperms-group|luckperms-player>)} */
        private void admin(CommandContext ctx) {
            String sub = arg(ctx, 2).toLowerCase(java.util.Locale.ROOT);
            boolean onPermissions = arg(ctx, 1).equalsIgnoreCase("permissions");
            if (onPermissions && sub.equals("list")) {
                if (!PermissionsAdmin.mayList(ctx.getCommandSender())) {
                    msg(ctx, "general.no-permission");
                    return;
                }
                permissions.list(ctx.getCommandSender(), argCount(ctx) >= 4 ? ctx.getIntArg(3).orElse(1) : 1);
                return;
            }
            if (onPermissions && sub.equals("gui")) {
                if (!PermissionsAdmin.mayOpenGui(ctx.getCommandSender())) {
                    msg(ctx, "general.no-permission");
                    return;
                }
                Player player = player(ctx);
                if (player == null) {
                    return;
                }
                if (argCount(ctx) < 4) {
                    msg(ctx, "admin.permissions.usage");
                    return;
                }
                permissions.gui(player, arg(ctx, 3));
                return;
            }
            if (PermissionsAdmin.mayList(ctx.getCommandSender()) || PermissionsAdmin.mayOpenGui(ctx.getCommandSender())) {
                msg(ctx, "admin.permissions.usage");
            } else {
                msg(ctx, "general.no-permission");
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            org.bukkit.command.CommandSender sender = ctx.getCommandSender();
            boolean list = PermissionsAdmin.mayList(sender);
            boolean gui = PermissionsAdmin.mayOpenGui(sender);
            if (argCount(ctx) == 1) {
                List<String> options = new ArrayList<>();
                if (gg.drak.opencore.util.PermissionHelper.has(sender, RELOAD)) {
                    options.add("reload");
                }
                if (gg.drak.opencore.util.PermissionHelper.has(sender, VERSION)) {
                    options.add("version");
                }
                if (list || gui) {
                    options.add("admin");
                }
                return filter(options, arg(ctx, 0));
            }
            if (!arg(ctx, 0).equalsIgnoreCase("admin") || !(list || gui)) {
                return List.of();
            }
            if (argCount(ctx) == 2) {
                return filter(List.of("permissions"), arg(ctx, 1));
            }
            if (!arg(ctx, 1).equalsIgnoreCase("permissions")) {
                return List.of();
            }
            if (argCount(ctx) == 3) {
                List<String> options = new ArrayList<>();
                if (list) {
                    options.add("list");
                }
                if (gui) {
                    options.add("gui");
                }
                return filter(options, arg(ctx, 2));
            }
            if (argCount(ctx) == 4 && gui && arg(ctx, 2).equalsIgnoreCase("gui")) {
                return filter(PermissionsAdmin.targets(), arg(ctx, 3));
            }
            return List.of();
        }
    }

    /**
     * A switch in {@code /serversettings}: a feature of {@code features.yml} by its dotted
     * name, or a {@code commands.<name>} key of {@code config.yml}.
     */
    private record Toggle(String name, boolean feature) {
        String path() {
            return feature ? FeaturesConfig.ROOT + "." + name + ".enabled" : "commands." + name;
        }

        String label() {
            return feature ? name.replace(".", " > ") : "/" + name;
        }
    }

    private List<Toggle> toggles() {
        List<Toggle> out = new ArrayList<>();
        for (String name : plugin.getConf().features().names()) {
            out.add(new Toggle(name, true));
        }
        ConfigurationSection commands = plugin.getConf().yaml().getConfigurationSection("commands");
        if (commands != null) {
            for (String key : commands.getKeys(false)) {
                if (commands.isBoolean(key)) {
                    out.add(new Toggle(key, false));
                }
            }
        }
        return out;
    }

    /** The toggle's own switch; a sub-feature shows its own value even while a parent is off. */
    private boolean isOn(Toggle toggle) {
        return toggle.feature()
                ? plugin.getConf().features().own(toggle.name())
                : plugin.getConf().yaml().getBoolean(toggle.path());
    }

    /** {@code /serversettings} */
    private final class ServerSettingsCommand extends OcCommand {
        ServerSettingsCommand() {
            super("serversettings");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player != null) {
                new HubMenu(player).open();
            }
        }
    }

    private final class HubMenu extends Menu {
        HubMenu(Player player) {
            super(player, Lang.text("menus.server-settings.hub-title"), 3);
        }

        @Override
        protected void draw() {
            set(11, Items.of(Material.COMPARATOR).name(Lang.text("menus.server-settings.hub-settings.name"))
                    .lore(Lang.lines("menus.server-settings.hub-settings.lore")).build(),
                    Click.of(() -> new ServerSettingsMenu(getPlayer()).open()));
            set(15, Items.of(Material.LEVER).name(Lang.text("menus.server-settings.hub-toggles.name"))
                    .lore(Lang.lines("menus.server-settings.hub-toggles.lore")).build(),
                    Click.of(() -> new SettingsMenu(getPlayer()).open()));
        }
    }

    private final class ServerSettingsMenu extends PagedMenu<ServerSetting> {
        private final ServerSettingsModule settings = plugin.getServerSettings();

        ServerSettingsMenu(Player player) {
            super(player, Lang.text("menus.server-settings.settings-title"), 6);
        }

        @Override
        protected List<ServerSetting> entries() {
            return settings.listed();
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.back(), Click.of(() -> new HubMenu(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(ServerSetting setting) {
            if (setting.isRule()) {
                Rule rule = settings.rule(setting);
                return Items.of(setting.icon()).name(Lang.text("menus.server-settings.rule.name", "setting", setting.key()))
                        .lore(Lang.lines("menus.server-settings.rule.lore", "description", setting.description(),
                                "value", rule.colored(), "default", setting.defaultRule().colored()))
                        .build();
            }
            boolean on = settings.enabled(setting);
            return Items.of(setting.icon())
                    .name(Lang.either(on, "menus.server-settings.switch.name-on", "menus.server-settings.switch.name-off",
                            "setting", setting.key()))
                    .lore(Lang.lines("menus.server-settings.switch.lore", "description", setting.description(),
                            "state", Lang.either(on, "menus.common.enabled", "menus.common.disabled")))
                    .build();
        }

        @Override
        protected void onClick(ServerSetting setting, InventoryClickEvent event) {
            String state;
            if (setting.isRule()) {
                Rule current = settings.rule(setting);
                boolean back = event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT;
                Rule next = back ? current.previous() : current.next();
                settings.setRule(setting, next);
                state = next.name().toLowerCase(java.util.Locale.ROOT);
            } else {
                boolean next = !settings.enabled(setting);
                settings.setEnabled(setting, next);
                state = next ? "on" : "off";
            }
            plugin.getMessages().send(getPlayer(), "admin.toggled", "setting", setting.key(), "state", state);
            refresh();
        }
    }

    private final class SettingsMenu extends PagedMenu<Toggle> {
        SettingsMenu(Player player) {
            super(player, Lang.text("menus.server-settings.toggles-title"), 6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.back(), Click.of(() -> new HubMenu(getPlayer()).open()));
        }

        @Override
        protected List<Toggle> entries() {
            return toggles();
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected ItemStack render(Toggle toggle) {
            boolean on = isOn(toggle);
            return Items.of(on ? Material.LIME_DYE : Material.GRAY_DYE)
                    .name(Lang.either(on, "menus.server-settings.toggle.name-on", "menus.server-settings.toggle.name-off",
                            "toggle", toggle.label()))
                    .lore(Lang.lines("menus.server-settings.toggle.lore", "path", toggle.path(),
                            "state", Lang.either(on, "menus.common.enabled", "menus.common.disabled")))
                    .build();
        }

        @Override
        protected void onClick(Toggle toggle, InventoryClickEvent event) {
            boolean next = !isOn(toggle);
            if (toggle.feature()) {
                plugin.getConf().setFeature(toggle.name(), next);
            } else {
                plugin.getConf().yaml().set(toggle.path(), next);
                plugin.getConf().save();
            }
            if (toggle.feature() && toggle.name().equals(TextHologram.TRANSPARENT_TOGGLE)) {
                TextHologram.refreshBackgrounds();
            }
            plugin.getMessages().send(getPlayer(), "admin.toggled", "setting", toggle.path(), "state", next ? "on" : "off");
            refresh();
        }
    }
}
