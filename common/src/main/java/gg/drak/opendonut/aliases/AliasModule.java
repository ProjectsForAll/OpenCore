package gg.drak.opendonut.aliases;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.util.ChatPrompt;
import gg.drak.opendonut.util.Completions;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Custom command aliases from {@code aliases.yml}, managed with {@code /aliaseditor}.
 *
 * <p>Each alias runs its {@code commands} in order. A line starting with {@code console:}
 * runs as the console, {@code msg:} sends a message to the user, anything else runs as
 * the user. Lines may use {@code [playerName]}, {@code [currentX|Y|Z|World]},
 * {@code [randomPlayer]}, {@code $1} (first argument), {@code $2-} (second argument
 * onward) and PlaceholderAPI placeholders. {@code permission} is empty for everyone,
 * {@code default} for {@code donutalias.use.<alias>}, or any node.
 */
public final class AliasModule implements Module {
    private static final String FALLBACK = "opendonutalias";
    private static final Pattern ARG = Pattern.compile("\\$(\\d+)(-?)");

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final List<Command> registered = new ArrayList<>();
    private YamlFile file;

    @Override
    public void enable() {
        file = new YamlFile("aliases.yml", false);
        registerAll();
        new EditorCommand();
    }

    @Override
    public void disable() {
        unregisterAll();
    }

    @Override
    public void reloadStoredData() {
        reload();
    }

    @Override
    public void reload() {
        file.reload();
        registerAll();
    }

    private ConfigurationSection aliases() {
        ConfigurationSection section = file.getYaml().getConfigurationSection("aliases");
        return section == null ? file.getYaml().createSection("aliases") : section;
    }

    private void registerAll() {
        unregisterAll();
        if (!plugin.getConf().feature("aliases")) {
            return;
        }
        CommandMap map = Bukkit.getCommandMap();
        for (String name : aliases().getKeys(false)) {
            ConfigurationSection alias = aliases().getConfigurationSection(name);
            if (alias == null || !alias.getBoolean("enabled", true)) {
                continue;
            }
            AliasCommand command = new AliasCommand(name.toLowerCase(Locale.ROOT));
            map.register(FALLBACK, command);
            registered.add(command);
        }
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
    }

    private void unregisterAll() {
        if (registered.isEmpty()) {
            return;
        }
        CommandMap map = Bukkit.getCommandMap();
        Map<String, Command> known = map.getKnownCommands();
        for (Command command : registered) {
            command.unregister(map);
            known.values().removeIf(existing -> existing == command);
        }
        registered.clear();
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
    }

    String permissionOf(String name) {
        String permission = aliases().getString(name + ".permission", "");
        if (permission.equalsIgnoreCase("default")) {
            return "donutalias.use." + name;
        }
        return permission;
    }

    private String fill(String line, CommandSender sender, String[] args) {
        String out = line;
        if (sender instanceof Player player) {
            out = out.replace("[playerName]", player.getName()).replace("[playername]", player.getName())
                    .replace("[currentX]", String.valueOf(player.getLocation().getBlockX()))
                    .replace("[currentY]", String.valueOf(player.getLocation().getBlockY()))
                    .replace("[currentZ]", String.valueOf(player.getLocation().getBlockZ()))
                    .replace("[currentWorld]", player.getWorld().getName());
        } else {
            out = out.replace("[playerName]", "Console").replace("[playername]", "Console");
        }
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        if (out.contains("[randomPlayer]") && !online.isEmpty()) {
            out = out.replace("[randomPlayer]", online.get(ThreadLocalRandom.current().nextInt(online.size())).getName());
        }
        Matcher matcher = ARG.matcher(out);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1)) - 1;
            String replacement;
            if (!matcher.group(2).isEmpty()) {
                replacement = index < args.length && index >= 0 ? String.join(" ", List.of(args).subList(index, args.length)) : "";
            } else {
                replacement = index >= 0 && index < args.length ? args[index] : "";
            }
            matcher.appendReplacement(builder, Matcher.quoteReplacement(replacement));
        }
        out = matcher.appendTail(builder).toString();
        return sender instanceof Player player ? Integrations.placeholders(player, out) : out;
    }

    /** One alias, registered straight into the server's command map. */
    private final class AliasCommand extends Command {
        AliasCommand(String name) {
            super(name);
            setDescription("OpenDonut alias");
        }

        @Override
        public boolean execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
            String permission = permissionOf(getName());
            if (!permission.isBlank() && !sender.hasPermission(permission)) {
                plugin.getMessages().send(sender, "general.no-permission");
                return true;
            }
            for (String line : aliases().getStringList(getName() + ".commands")) {
                String filled = fill(line, sender, args);
                if (filled.regionMatches(true, 0, "console:", 0, 8)) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), strip(filled.substring(8)));
                } else if (filled.regionMatches(true, 0, "msg:", 0, 4)) {
                    sender.sendMessage(Text.component(filled.substring(4).trim()));
                } else {
                    Bukkit.dispatchCommand(sender, strip(filled));
                }
            }
            return true;
        }

        @Override
        public @NotNull List<String> tabComplete(@NotNull CommandSender sender, @NotNull String alias, @NotNull String[] args) {
            if (args.length != 1) {
                return Collections.emptyList();
            }
            return Completions.filter(aliases().getStringList(getName() + ".tab-complete"), args[0]);
        }

        private String strip(String command) {
            String trimmed = command.trim();
            return trimmed.startsWith("/") ? trimmed.substring(1) : trimmed;
        }
    }

    Set<String> names() {
        return aliases().getKeys(false);
    }

    List<String> lines(String name) {
        return aliases().getStringList(name + ".commands");
    }

    List<String> tabs(String name) {
        return aliases().getStringList(name + ".tab-complete");
    }

    boolean enabled(String name) {
        return aliases().getBoolean(name + ".enabled", true);
    }

    /**
     * {@code /aliaseditor} — {@code list (page)}, {@code info <alias>}, {@code add <alias> <line...>},
     * {@code set <alias> <line#> <line...>}, {@code remove <alias> (line#)},
     * {@code toggle <alias>}, {@code perm <alias> <node|default|none>},
     * {@code tab <alias> <suggestions...|none>}, {@code reload}. A player without arguments
     * gets the clickable editor ({@link AliasEditorChat}); its buttons use the remaining
     * subcommands, which are left out of tab completion.
     */
    private final class EditorCommand extends OdCommand {
        private static final List<String> TYPED = List.of("list", "info", "add", "set", "remove", "toggle", "perm", "tab", "reload");

        private final AliasEditorChat chat = new AliasEditorChat(AliasModule.this);

        EditorCommand() {
            super("aliaseditor");
        }

        @Override
        protected void execute(CommandContext ctx) {
            String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
            String name = arg(ctx, 1).toLowerCase(Locale.ROOT);
            Player viewer = ctx.getCommandSender() instanceof Player player ? player : null;
            switch (action) {
                case "reload" -> {
                    reload();
                    msg(ctx, "aliases.reloaded", "count", registered.size());
                    return;
                }
                case "list", "" -> {
                    if (viewer != null) {
                        chat.showList(viewer, Math.max(1, ctx.getIntArg(1).orElse(1)));
                        return;
                    }
                    List<String> sorted = new ArrayList<>(names());
                    Collections.sort(sorted);
                    msg(ctx, "aliases.list", "aliases", sorted.isEmpty() ? "-" : String.join(", ", sorted));
                    return;
                }
                case "new" -> {
                    if (viewer != null) {
                        ChatPrompt.ask(viewer, plugin.getMessages().raw("aliases.editor.prompt-name"), typed -> create(viewer, typed));
                    }
                    return;
                }
                default -> {
                    if (!name.matches("[a-z0-9_-]+")) {
                        msg(ctx, "aliases.usage");
                        return;
                    }
                }
            }
            if (!action.equals("add") && !aliases().contains(name)) {
                msg(ctx, "aliases.unknown", "alias", name);
                return;
            }
            List<String> lines = new ArrayList<>(lines(name));
            List<String> tabs = new ArrayList<>(tabs(name));
            switch (action) {
                case "info" -> {
                    if (viewer != null) {
                        chat.showAlias(viewer, name);
                        return;
                    }
                    msg(ctx, "aliases.info", "alias", name, "enabled", enabled(name),
                            "permission", permissionOf(name).isBlank() ? "-" : permissionOf(name));
                    for (int i = 0; i < lines.size(); i++) {
                        msg(ctx, "aliases.info-line", "number", i + 1, "line", lines.get(i));
                    }
                }
                case "tabs" -> {
                    if (viewer != null) {
                        chat.showTabs(viewer, name);
                    }
                }
                case "add" -> {
                    if (argCount(ctx) < 3) {
                        msg(ctx, "aliases.usage");
                        return;
                    }
                    lines.add(joinFrom(ctx, 2));
                    aliases().set(name + ".commands", lines);
                    if (!aliases().contains(name + ".enabled")) {
                        aliases().set(name + ".enabled", true);
                    }
                    saveAndApply(ctx, name, false);
                }
                case "addline" -> {
                    if (viewer != null) {
                        ChatPrompt.ask(viewer, plugin.getMessages().raw("aliases.editor.prompt-line", "alias", name), typed -> {
                            List<String> updated = new ArrayList<>(lines(name));
                            updated.add(typed);
                            aliases().set(name + ".commands", updated);
                            saveAndApply(viewer, name, false);
                        });
                    }
                }
                case "editline" -> {
                    int index = ctx.getIntArg(2).orElse(0) - 1;
                    if (viewer == null || index < 0 || index >= lines.size()) {
                        msg(ctx, "aliases.bad-line");
                        return;
                    }
                    ChatPrompt.ask(viewer, plugin.getMessages().raw("aliases.editor.prompt-edit", "alias", name, "number", index + 1), typed -> {
                        List<String> updated = new ArrayList<>(lines(name));
                        if (index >= updated.size()) {
                            msg(viewer, "aliases.bad-line");
                            return;
                        }
                        if (typed.equalsIgnoreCase("remove")) {
                            updated.remove(index);
                        } else {
                            updated.set(index, typed);
                        }
                        aliases().set(name + ".commands", updated);
                        saveAndApply(viewer, name, false);
                    });
                    chat.paste(viewer, lines.get(index));
                }
                case "set" -> {
                    int index = ctx.getIntArg(2).orElse(0) - 1;
                    if (index < 0 || index >= lines.size() || argCount(ctx) < 4) {
                        msg(ctx, "aliases.bad-line");
                        return;
                    }
                    lines.set(index, joinFrom(ctx, 3));
                    aliases().set(name + ".commands", lines);
                    saveAndApply(ctx, name, false);
                }
                case "moveup", "movedown" -> {
                    int index = ctx.getIntArg(2).orElse(0) - 1;
                    int other = action.equals("moveup") ? index - 1 : index + 1;
                    if (index < 0 || index >= lines.size()) {
                        msg(ctx, "aliases.bad-line");
                        return;
                    }
                    if (other >= 0 && other < lines.size()) {
                        Collections.swap(lines, index, other);
                        aliases().set(name + ".commands", lines);
                    }
                    saveAndApply(ctx, name, false);
                }
                case "confirmdelete" -> {
                    if (viewer == null) {
                        return;
                    }
                    if (argCount(ctx) >= 3) {
                        int number = ctx.getIntArg(2).orElse(0);
                        chat.confirm(viewer, String.valueOf(number), "/aliaseditor remove " + name + " " + number);
                    } else {
                        chat.confirm(viewer, "/" + name, "/aliaseditor remove " + name);
                    }
                }
                case "remove" -> {
                    if (argCount(ctx) >= 3) {
                        int index = ctx.getIntArg(2).orElse(0) - 1;
                        if (index < 0 || index >= lines.size()) {
                            msg(ctx, "aliases.bad-line");
                            return;
                        }
                        lines.remove(index);
                        aliases().set(name + ".commands", lines);
                        saveAndApply(ctx, name, false);
                    } else {
                        aliases().set(name, null);
                        file.save();
                        registerAll();
                        msg(ctx, "aliases.removed", "alias", name);
                        if (viewer != null) {
                            chat.showList(viewer, 1);
                        }
                    }
                }
                case "toggle" -> {
                    aliases().set(name + ".enabled", !enabled(name));
                    saveAndApply(ctx, name, false);
                }
                case "toggleperm" -> {
                    aliases().set(name + ".permission", permissionOf(name).isBlank() ? "default" : "");
                    saveAndApply(ctx, name, false);
                }
                case "perm" -> {
                    String node = arg(ctx, 2);
                    aliases().set(name + ".permission", node.equalsIgnoreCase("none") ? "" : node);
                    saveAndApply(ctx, name, false);
                }
                case "tab" -> {
                    List<String> suggestions = argCount(ctx) < 3 || arg(ctx, 2).equalsIgnoreCase("none")
                            ? List.of() : List.of(joinFrom(ctx, 2).split(" "));
                    aliases().set(name + ".tab-complete", suggestions);
                    saveAndApply(ctx, name, true);
                }
                case "addtab" -> {
                    if (viewer != null) {
                        ChatPrompt.ask(viewer, plugin.getMessages().raw("aliases.editor.prompt-tab", "alias", name), typed -> {
                            List<String> updated = new ArrayList<>(tabs(name));
                            updated.addAll(List.of(typed.split(" ")));
                            aliases().set(name + ".tab-complete", updated);
                            saveAndApply(viewer, name, true);
                        });
                    }
                }
                case "confirmdeletetab" -> {
                    int index = ctx.getIntArg(2).orElse(0) - 1;
                    if (viewer != null && index >= 0 && index < tabs.size()) {
                        chat.confirm(viewer, tabs.get(index), "/aliaseditor removetab " + name + " " + (index + 1));
                    }
                }
                case "removetab" -> {
                    int index = ctx.getIntArg(2).orElse(0) - 1;
                    if (index < 0 || index >= tabs.size()) {
                        msg(ctx, "aliases.bad-line");
                        return;
                    }
                    tabs.remove(index);
                    aliases().set(name + ".tab-complete", tabs);
                    saveAndApply(ctx, name, true);
                }
                default -> msg(ctx, "aliases.usage");
            }
        }

        /** Creates the alias {@code typed} names, with no commands yet, and opens it. */
        private void create(Player player, String typed) {
            String name = typed.toLowerCase(Locale.ROOT);
            if (name.startsWith("/")) {
                name = name.substring(1);
            }
            if (!name.matches("[a-z0-9_-]+")) {
                msg(player, "aliases.editor.bad-name");
                return;
            }
            if (aliases().contains(name)) {
                msg(player, "aliases.editor.exists", "alias", name);
                return;
            }
            aliases().set(name + ".enabled", true);
            aliases().set(name + ".commands", List.of());
            saveAndApply(player, name, false);
        }

        private void saveAndApply(CommandContext ctx, String name, boolean tabsView) {
            saveAndApply(ctx.getCommandSender(), name, tabsView);
        }

        /** Saves and re-registers, then shows a player the view they were in, or tells anyone else. */
        private void saveAndApply(CommandSender sender, String name, boolean tabsView) {
            file.save();
            registerAll();
            if (!(sender instanceof Player player)) {
                msg(sender, "aliases.updated", "alias", name);
            } else if (tabsView) {
                chat.showTabs(player, name);
            } else {
                chat.showAlias(player, name);
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                return filter(TYPED, arg(ctx, 0));
            }
            if (argCount(ctx) == 2) {
                return filter(new ArrayList<>(names()), arg(ctx, 1));
            }
            return List.of();
        }
    }
}
