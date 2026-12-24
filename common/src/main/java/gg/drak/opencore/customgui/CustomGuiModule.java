package gg.drak.opencore.customgui;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.command.RuntimeCommands;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.util.Completions;
import gg.drak.opencore.util.PermissionHelper;
import host.plas.bou.commands.CommandContext;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Menus server owners make themselves, one per file in {@code custom-guis/}, managed with
 * {@code /customgui}. The bundled {@code example.yml} documents the format. It is only
 * written when the folder does not exist, so deleting it is permanent.
 *
 * <p>Buttons run alias lines through {@link gg.drak.opencore.aliases.AliasModule#run}, which
 * works whether or not the {@code aliases} feature is on. A file that is not valid YAML is
 * skipped and reported in the console.
 */
public final class CustomGuiModule implements Module {
    private static final String FEATURE = "custom-guis";
    private static final String FOLDER = "custom-guis";
    private static final String TEMPLATE = FOLDER + "/example.yml";
    private static final String NAME = "[a-z0-9_-]+";

    private final OpenCore plugin = OpenCore.getInstance();
    private final RuntimeCommands commands = new RuntimeCommands("opencoregui");
    private final Map<String, CustomGui> guis = new TreeMap<>();
    /** How many problems the last load wrote to the console. */
    private int problems;

    @Override
    public void enable() {
        if (!folder().exists()) {
            plugin.saveResource(TEMPLATE, false);
        }
        load();
        new CustomGuiCommand();
    }

    @Override
    public void disable() {
        commands.unregisterAll();
        commands.sync();
        guis.clear();
    }

    @Override
    public void reload() {
        load();
    }

    private File folder() {
        return new File(plugin.getDataFolder(), FOLDER);
    }

    private void load() {
        guis.clear();
        commands.unregisterAll();
        problems = 0;
        File[] files = folder().listFiles((folder, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files != null) {
            Arrays.sort(files);
            for (File file : files) {
                load(file);
            }
        }
        for (CustomGui gui : guis.values()) {
            for (String name : gui.commands()) {
                if (!name.matches(NAME)) {
                    warn(gui.id(), "'" + name + "' is not a command name");
                } else if (!commands.register(new OpenCommand(name, gui.id()))) {
                    warn(gui.id(), "/" + name + " is already another command, so only /opencoregui:" + name + " opens it");
                }
            }
            for (CustomGui.Button button : gui.buttons()) {
                String next = button.item().getString("open-gui", "");
                if (!next.isBlank() && !guis.containsKey(next.toLowerCase(Locale.ROOT))) {
                    warn(gui.id(), "item " + button.key() + ": there is no custom GUI called '" + next + "'");
                }
            }
        }
        commands.sync();
    }

    private void load(File file) {
        String id = file.getName().substring(0, file.getName().length() - ".yml".length()).toLowerCase(Locale.ROOT);
        if (!id.matches(NAME)) {
            warn(id, "the file name may only hold letters, numbers, - and _");
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException exception) {
            warn(id, "it could not be read: " + exception.getMessage());
            return;
        }
        List<String> found = new ArrayList<>();
        guis.put(id, CustomGui.read(id, yaml, found));
        found.forEach(problem -> warn(id, problem));
    }

    private void warn(String id, String problem) {
        problems++;
        plugin.logWarning(FOLDER + "/" + id + ".yml: " + problem);
    }

    /**
     * Opens a custom GUI for {@code player}, telling them when it does not exist, the feature
     * is off or they may not see it. {@code force} skips the GUI's own permission.
     */
    public void open(Player player, String id, boolean force) {
        CustomGui gui = guis.get(id.toLowerCase(Locale.ROOT));
        if (!plugin.getConf().feature(FEATURE)) {
            plugin.getMessages().send(player, "general.command-disabled");
        } else if (gui == null) {
            plugin.getMessages().send(player, "custom-guis.unknown", "gui", id);
        } else if (!force && !gui.permission().isEmpty() && !PermissionHelper.has(player, gui.permission())) {
            plugin.getMessages().send(player, "general.no-permission");
        } else {
            new CustomGuiMenu(player, gui).open();
        }
    }

    /** A command from a GUI's {@code commands} list, which opens it for the player who runs it. */
    private final class OpenCommand extends Command {
        private final String id;

        OpenCommand(String name, String id) {
            super(name);
            this.id = id;
            setDescription("Open the " + id + " menu");
        }

        @Override
        public boolean execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
            if (sender instanceof Player player) {
                open(player, id, false);
            } else {
                plugin.getMessages().send(sender, "general.players-only");
            }
            return true;
        }

        @Override
        public @NotNull List<String> tabComplete(@NotNull CommandSender sender, @NotNull String alias, @NotNull String[] args) {
            return List.of();
        }
    }

    /**
     * {@code /customgui <list|reload|create <gui>|open <gui> (player)>}. {@code open} ignores
     * the GUI's own permission, so the console, NPCs and other menus can open any GUI for a
     * player.
     */
    private final class CustomGuiCommand extends OcCommand {
        CustomGuiCommand() {
            super("customgui", FEATURE);
        }

        @Override
        protected void execute(CommandContext ctx) {
            String id = arg(ctx, 1).toLowerCase(Locale.ROOT);
            switch (arg(ctx, 0).toLowerCase(Locale.ROOT)) {
                case "list" -> msg(ctx, "custom-guis.list", "guis", guis.isEmpty() ? "-" : String.join(", ", guis.keySet()));
                case "reload" -> {
                    load();
                    msg(ctx, "custom-guis.reloaded", "count", guis.size());
                    if (problems > 0) {
                        msg(ctx, "custom-guis.problems", "count", problems);
                    }
                }
                case "create" -> create(ctx, id);
                case "open" -> {
                    if (id.isEmpty()) {
                        msg(ctx, "custom-guis.usage");
                        return;
                    }
                    if (!guis.containsKey(id)) {
                        msg(ctx, "custom-guis.unknown", "gui", id);
                        return;
                    }
                    Player target = argCount(ctx) > 2 ? online(ctx, arg(ctx, 2)) : player(ctx);
                    if (target != null) {
                        open(target, id, true);
                    }
                }
                default -> msg(ctx, "custom-guis.usage");
            }
        }

        /** Writes a new GUI file from the bundled example and loads it. */
        private void create(CommandContext ctx, String id) {
            if (!id.matches(NAME)) {
                msg(ctx, "custom-guis.bad-name");
                return;
            }
            File file = new File(folder(), id + ".yml");
            if (file.exists()) {
                msg(ctx, "custom-guis.exists", "gui", id);
                return;
            }
            try (InputStream template = plugin.getResource(TEMPLATE)) {
                Files.createDirectories(folder().toPath());
                Files.copy(template, file.toPath());
            } catch (IOException exception) {
                plugin.logSevere("Could not create " + FOLDER + "/" + id + ".yml", exception);
                msg(ctx, "general.error");
                return;
            }
            load();
            msg(ctx, "custom-guis.created", "gui", id, "file", FOLDER + "/" + id + ".yml");
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (!PermissionHelper.has(ctx.getCommandSender(), "opencore.commands.customgui.default")) {
                return List.of();
            }
            if (argCount(ctx) == 1) {
                return filter(List.of("list", "reload", "create", "open"), arg(ctx, 0));
            }
            if (arg(ctx, 0).equalsIgnoreCase("open")) {
                return switch (argCount(ctx)) {
                    case 2 -> Completions.filter(new ArrayList<>(guis.keySet()), arg(ctx, 1));
                    case 3 -> onlineNames(arg(ctx, 2));
                    default -> List.of();
                };
            }
            return List.of();
        }
    }
}