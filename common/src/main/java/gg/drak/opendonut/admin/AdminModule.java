package gg.drak.opendonut.admin;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.hologram.TextHologram;
import gg.drak.opendonut.rules.Rule;
import gg.drak.opendonut.server.ServerSetting;
import gg.drak.opendonut.server.ServerSettingsModule;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /opendonut <reload|version>} and {@code /serversettings}, a hub with two menus:
 * the server-wide {@link ServerSetting}s, and the feature toggles, which flip any on/off
 * switch under {@code features:} or {@code commands:} in {@code config.yml} and save it.
 * Features read their switch each time they run, so changes apply at once.
 * {@code /donutguis} resets menu layouts to the bundled copies.
 */
public final class AdminModule implements Module {
    private final OpenDonut plugin = OpenDonut.getInstance();

    @Override
    public void enable() {
        new CoreCommand();
        new ServerSettingsCommand();
        new GuiFilesCommand();
    }

    /** {@code /opendonut} (aliases {@code /donutsmpcore}, {@code /dsc}) */
    private final class CoreCommand extends OdCommand {
        CoreCommand() {
            super("donutsmpcore");
        }

        @Override
        protected void execute(CommandContext ctx) {
            switch (arg(ctx, 0).toLowerCase(java.util.Locale.ROOT)) {
                case "reload" -> {
                    plugin.reloadAll();
                    msg(ctx, "general.reload-success");
                }
                case "version" -> msg(ctx, "admin.version", "version", plugin.getPluginMeta().getVersion(),
                        "database", plugin.getDatabase().isMysql() ? "MySQL" : "SQLite");
                default -> msg(ctx, "admin.usage");
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? filter(List.of("reload", "version"), arg(ctx, 0)) : List.of();
        }
    }

    private record Toggle(String path, String label) {
    }

    private List<Toggle> toggles() {
        List<Toggle> out = new ArrayList<>();
        for (String root : List.of("features", "commands")) {
            ConfigurationSection section = plugin.getConf().yaml().getConfigurationSection(root);
            if (section == null) {
                continue;
            }
            for (String key : section.getKeys(false)) {
                if (section.isBoolean(key)) {
                    out.add(new Toggle(root + "." + key, (root.equals("commands") ? "/" : "") + key.replace("-enabled", "")));
                }
            }
        }
        return out;
    }

    /** {@code /serversettings} */
    private final class ServerSettingsCommand extends OdCommand {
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
            super(player, "#FFD700ѕᴇʀᴠᴇʀ ѕᴇᴛᴛɪɴɢѕ", 3);
        }

        @Override
        protected void draw() {
            set(11, Items.of(Material.COMPARATOR).name("#FFD700ѕᴇʀᴠᴇʀ ѕᴇᴛᴛɪɴɢѕ")
                    .lore("#AAAAAATrampling, withers, explosions,", "#AAAAAAfire, whitelist and maintenance", "",
                            "#FFFFFFClick to open").build(),
                    Click.of(() -> new ServerSettingsMenu(getPlayer()).open()));
            set(15, Items.of(Material.LEVER).name("#FFD700ꜰᴇᴀᴛᴜʀᴇ ᴛᴏɢɢʟᴇѕ")
                    .lore("#AAAAAAEvery on/off switch under", "#AAAAAAfeatures: and commands: in config.yml", "",
                            "#FFFFFFClick to open").build(),
                    Click.of(() -> new SettingsMenu(getPlayer()).open()));
        }
    }

    private final class ServerSettingsMenu extends PagedMenu<ServerSetting> {
        private final ServerSettingsModule settings = plugin.getServerSettings();

        ServerSettingsMenu(Player player) {
            super(player, "#FFD700ѕᴇʀᴠᴇʀ ѕᴇᴛᴛɪɴɢѕ", 6);
        }

        @Override
        protected List<ServerSetting> entries() {
            return Arrays.asList(ServerSetting.values());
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
                return Items.of(setting.icon()).name("#FFD700" + setting.key())
                        .lore("#AAAAAA" + setting.description(), "#AAAAAAValue: " + rule.colored(),
                                "#AAAAAADefault: " + setting.defaultRule().colored(), "",
                                "#FFFFFFLeft-click: next #AAAAAA(allow → deny → unset)", "#FFFFFFRight-click: previous")
                        .build();
            }
            boolean on = settings.enabled(setting);
            return Items.of(setting.icon()).name((on ? "#00FC88" : "#FF5555") + setting.key())
                    .lore("#AAAAAA" + setting.description(), on ? "#00FC88Enabled" : "#FF5555Disabled", "", "#FFFFFFClick to toggle")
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
            super(player, "#FFD700ꜰᴇᴀᴛᴜʀᴇ ᴛᴏɢɢʟᴇѕ", 6);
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
            boolean on = plugin.getConf().yaml().getBoolean(toggle.path());
            return Items.of(on ? Material.LIME_DYE : Material.GRAY_DYE)
                    .name((on ? "#00FC88" : "#FF5555") + toggle.label())
                    .lore("#AAAAAA" + toggle.path(), on ? "#00FC88Enabled" : "#FF5555Disabled", "", "#FFFFFFClick to toggle")
                    .build();
        }

        @Override
        protected void onClick(Toggle toggle, InventoryClickEvent event) {
            boolean next = !plugin.getConf().yaml().getBoolean(toggle.path());
            plugin.getConf().yaml().set(toggle.path(), next);
            plugin.getConf().save();
            if (toggle.path().equals(TextHologram.TRANSPARENT_TOGGLE)) {
                TextHologram.refreshBackgrounds();
            }
            plugin.getMessages().send(getPlayer(), "admin.toggled", "setting", toggle.path(), "state", next ? "on" : "off");
            refresh();
        }
    }
}
