package gg.drak.opencore.settings;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/**
 * {@code /settings}. Each entry in {@code guis/settings.yml} either toggles a built-in
 * {@link Setting} ({@code usage: built-in}, keyed by the setting id) or runs a command
 * ({@code usage: command} with {@code execute-command}).
 */
final class SettingsMenu extends Menu {
    private final OpenCore plugin = OpenCore.getInstance();
    private final YamlConfiguration layout;

    SettingsMenu(Player player) {
        super(player, Layouts.text(OpenCore.getInstance().getFiles().get("guis/settings.yml"), "title", "ѕᴇᴛᴛɪɴɢѕ"),
                Layouts.number(OpenCore.getInstance().getFiles().get("guis/settings.yml"), "rows", 5));
        this.layout = plugin.getFiles().get("guis/settings.yml");
    }

    @Override
    protected void draw() {
        ConfigurationSection items = layout.getConfigurationSection("items");
        if (items == null) {
            return;
        }
        String enabled = Layouts.text(layout, "status-enabled", "&#00FC88Enabled");
        String disabled = Layouts.text(layout, "status-disabled", "&#FF5555Disabled");
        for (String key : items.getKeys(false)) {
            ConfigurationSection entry = items.getConfigurationSection(key);
            if (entry == null) {
                continue;
            }
            int slot = entry.getInt("slot", -1);
            String usage = entry.getString("usage", "built-in");
            if (usage.equalsIgnoreCase("command")) {
                String command = entry.getString("execute-command", "");
                set(slot, Items.from(entry, "status", "").build(), Click.of(() -> {
                    if (!command.isBlank()) {
                        getPlayer().closeInventory();
                        Bukkit.dispatchCommand(getPlayer(), command.replace("%player%", getPlayer().getName()));
                    }
                }));
                continue;
            }
            Setting setting = Setting.byId(key);
            if (setting == null) {
                continue;
            }
            boolean on = plugin.getPlayerSettings().is(getPlayer(), setting);
            set(slot, Items.from(entry, "status", on ? enabled : disabled).build(), Click.of(() -> {
                plugin.getPlayerSettings().toggle(getPlayer(), setting);
                refresh();
            }));
        }
        fillEmpty(Items.blackPane());
    }
}
