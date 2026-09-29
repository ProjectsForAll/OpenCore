package gg.drak.opendonut.info;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/**
 * Information menus defined entirely in YAML: {@code /help}, {@code /rules},
 * {@code /media}, {@code /guide} and {@code /store}.
 *
 * <p>A file has {@code title}, {@code size} and {@code items}; each item has a
 * {@code material}, {@code slot}, {@code name}, {@code lore} and an optional
 * {@code action}: {@code close}, {@code back}, {@code open-menu} (with {@code menu}, a key
 * under {@code menus} in the same file), {@code open-url} (with {@code url}),
 * {@code open-rules}, {@code command} (with {@code command}, run as the player) or
 * {@code message} (with {@code messages}).
 */
public final class InfoMenusModule implements Module {
    private final DonutSMPCore plugin;

    public InfoMenusModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        new InfoCommand("help", "guis/helpgui.yml", "cmd:help");
        new InfoCommand("rules", "guis/rulesgui.yml", "cmd:rules");
        new InfoCommand("media", "guis/mediarankgui.yml", "cmd:media");
        new InfoCommand("guide", "guide.yml", "cmd:guide");
        new InfoCommand("store", "store.yml", "cmd:store");
    }

    private final class InfoCommand extends OdCommand {
        private final String file;

        InfoCommand(String name, String file, String toggle) {
            super(InfoMenusModule.this.plugin, name, toggle);
            this.file = file;
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player != null) {
                YamlConfiguration yaml = plugin.files().get(file);
                new InfoMenu(player, yaml, yaml).open();
            }
        }
    }

    private final class InfoMenu extends Menu {
        private final YamlConfiguration root;
        private final ConfigurationSection section;

        InfoMenu(Player player, YamlConfiguration root, ConfigurationSection section) {
            super(player, section.getString("title", ""), rows(section));
            this.root = root;
            this.section = section;
        }

        private static int rows(ConfigurationSection section) {
            if (section.contains("rows")) {
                return section.getInt("rows");
            }
            return Math.max(1, section.getInt("size", 27) / 9);
        }

        @Override
        protected void draw() {
            ConfigurationSection items = section.getConfigurationSection("items");
            if (items != null) {
                for (String key : items.getKeys(false)) {
                    ConfigurationSection item = items.getConfigurationSection(key);
                    if (item != null) {
                        set(item.getInt("slot"), Items.from(item, "player", getPlayer().getName()).build(),
                                Click.of(() -> act(item)));
                    }
                }
            }
            if (section.getBoolean("fill", true)) {
                fillEmpty(Items.blackPane());
            }
        }

        private void act(ConfigurationSection item) {
            Player player = getPlayer();
            String action = item.getString("action", "none").toLowerCase(Locale.ROOT);
            switch (action) {
                case "close" -> player.closeInventory();
                case "back" -> new InfoMenu(player, root, root).open();
                case "open-menu", "menu" -> {
                    ConfigurationSection target = root.getConfigurationSection("menus." + item.getString("menu", ""));
                    if (target != null) {
                        new InfoMenu(player, root, target).open();
                    }
                }
                case "open-url", "url" -> {
                    String url = item.getString("url", root.getString("store-url", ""));
                    if (url.isBlank()) {
                        return;
                    }
                    player.closeInventory();
                    player.sendMessage(Text.component(root.getString("url-click-text", "#38C1FCClick here to open the link"))
                            .clickEvent(ClickEvent.openUrl(url))
                            .hoverEvent(HoverEvent.showText(Text.component(root.getString("url-hover-text", "#AAAAAA" + url)))));
                }
                case "open-rules", "rules" -> player.performCommand("rules");
                case "command" -> {
                    String command = item.getString("command", "");
                    if (!command.isBlank()) {
                        player.closeInventory();
                        Bukkit.dispatchCommand(player, (command.startsWith("/") ? command.substring(1) : command)
                                .replace("%player%", player.getName()));
                    }
                }
                case "message", "messages" -> {
                    player.closeInventory();
                    List<String> lines = item.isList("messages") ? item.getStringList("messages") : List.of(item.getString("message", ""));
                    for (String line : lines) {
                        player.sendMessage(Text.component(line));
                    }
                }
                default -> {
                    // No action: the item is just information.
                }
            }
        }
    }
}
