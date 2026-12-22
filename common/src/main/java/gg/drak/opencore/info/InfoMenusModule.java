package gg.drak.opencore.info;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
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
    private final OpenCore plugin = OpenCore.getInstance();

    @Override
    public void enable() {
        new InfoCommand("help", "guis/helpgui.yml", "cmd:help");
        new InfoCommand("rules", "guis/rulesgui.yml", "cmd:rules");
        new InfoCommand("media", "guis/mediarankgui.yml", "cmd:media");
        new InfoCommand("guide", "guide.yml", "cmd:guide");
        new InfoCommand("store", "store.yml", "cmd:store");
    }

    private final class InfoCommand extends OcCommand {
        private final String file;

        InfoCommand(String name, String file, String toggle) {
            super(name, toggle);
            this.file = file;
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player != null) {
                YamlConfiguration yaml = plugin.getFiles().get(file);
                new InfoMenu(player, yaml, yaml).open();
            }
        }
    }

    private final class InfoMenu extends Menu {
        private final YamlConfiguration root;
        private final ConfigurationSection section;

        InfoMenu(Player player, YamlConfiguration root, ConfigurationSection section) {
            super(player, resolve(player, Layouts.text(section, "title", "")), rows(section));
            this.root = root;
            this.section = section;
        }

        /** Fills OpenCore's own placeholders (%opencore_server_name%, ...) and then PlaceholderAPI's. */
        private static String resolve(Player player, String text) {
            if (text == null || text.indexOf('%') < 0) {
                return text;
            }
            return Integrations.placeholders(player, OpenCore.getInstance().getValues().apply(player, text));
        }

        private static int rows(ConfigurationSection section) {
            if (section.contains("rows")) {
                return section.getInt("rows");
            }
            return Math.max(1, Layouts.number(section, "size", 27) / 9);
        }

        @Override
        protected void draw() {
            ConfigurationSection items = section.getConfigurationSection("items");
            if (items != null) {
                for (String key : items.getKeys(false)) {
                    ConfigurationSection item = items.getConfigurationSection(key);
                    if (item != null) {
                        Player player = getPlayer();
                        List<String> lore = new ArrayList<>();
                        for (String line : Items.apply(item.isList("lore") ? item.getStringList("lore") : item.getStringList("lores"),
                                "player", player.getName())) {
                            lore.add(resolve(player, line));
                        }
                        set(item.getInt("slot"), Items.from(item, "player", player.getName())
                                        .name(resolve(player, Layouts.text(item, "name", "").replace("%player%", player.getName())))
                                        .lore(lore)
                                        .build(),
                                Click.of(() -> act(item)));
                    }
                }
            }
            if (Layouts.flag(section, "fill", true)) {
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
                    String url = item.getString("url", Layouts.text(root, "store-url", ""));
                    if (url.isBlank()) {
                        return;
                    }
                    player.closeInventory();
                    Text.send(player, Text.component(Layouts.text(root, "url-click-text", "&#38C1FCClick here to open the link"))
                            .clickEvent(ClickEvent.openUrl(url))
                            .hoverEvent(HoverEvent.showText(Text.component(Layouts.text(root, "url-hover-text", "&#AAAAAA" + url)))));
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
                        Text.send(player, Text.component(line));
                    }
                }
                default -> {
                    // No action: the item is just information.
                }
            }
        }
    }
}
