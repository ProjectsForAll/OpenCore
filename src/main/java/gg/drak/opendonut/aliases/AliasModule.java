package gg.drak.opendonut.aliases;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.util.Completions;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

    private final DonutSMPCore plugin;
    private final List<Command> registered = new ArrayList<>();
    private YamlFile file;

    public AliasModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        file = new YamlFile(plugin, "aliases.yml", false);
        registerAll();
        new EditorCommand();
    }

    @Override
    public void disable() {
        unregisterAll();
    }

    @Override
    public void reload() {
        file.reload();
        registerAll();
    }

    private ConfigurationSection aliases() {
        ConfigurationSection section = file.yaml().getConfigurationSection("aliases");
        return section == null ? file.yaml().createSection("aliases") : section;
    }

    private void registerAll() {
        unregisterAll();
        if (!plugin.conf().feature("aliases")) {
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

    private String permissionOf(String name) {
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
                plugin.messages().send(sender, "general.no-permission");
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

    /**
     * {@code /aliaseditor} — {@code list}, {@code info <alias>}, {@code add <alias> <line...>},
     * {@code set <alias> <line#> <line...>}, {@code remove <alias> (line#)},
     * {@code toggle <alias>}, {@code perm <alias> <node|default|none>},
     * {@code tab <alias> <suggestions...|none>}, {@code reload}.
     */
    private final class EditorCommand extends OdCommand {
        EditorCommand() {
            super(AliasModule.this.plugin, "aliaseditor");
        }

        @Override
        protected void execute(CommandContext ctx) {
            String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
            String name = arg(ctx, 1).toLowerCase(Locale.ROOT);
            String path = name;
            switch (action) {
                case "reload" -> {
                    reload();
                    msg(ctx, "aliases.reloaded", "count", registered.size());
                    return;
                }
                case "list", "" -> {
                    List<String> names = new ArrayList<>(aliases().getKeys(false));
                    Collections.sort(names);
                    msg(ctx, "aliases.list", "aliases", names.isEmpty() ? "-" : String.join(", ", names));
                    return;
                }
                default -> {
                    if (!name.matches("[a-z0-9_-]+")) {
                        msg(ctx, "aliases.usage");
                        return;
                    }
                }
            }
            List<String> lines = new ArrayList<>(aliases().getStringList(path + ".commands"));
            switch (action) {
                case "info" -> {
                    if (!aliases().contains(path)) {
                        msg(ctx, "aliases.unknown", "alias", name);
                        return;
                    }
                    msg(ctx, "aliases.info", "alias", name, "enabled", aliases().getBoolean(path + ".enabled", true),
                            "permission", permissionOf(name).isBlank() ? "-" : permissionOf(name));
                    for (int i = 0; i < lines.size(); i++) {
                        msg(ctx, "aliases.info-line", "number", i + 1, "line", lines.get(i));
                    }
                }
                case "add" -> {
                    if (argCount(ctx) < 3) {
                        msg(ctx, "aliases.usage");
                        return;
                    }
                    lines.add(joinFrom(ctx, 2));
                    aliases().set(path + ".commands", lines);
                    if (!aliases().contains(path + ".enabled")) {
                        aliases().set(path + ".enabled", true);
                    }
                    saveAndApply(ctx, "aliases.updated", name);
                }
                case "set" -> {
                    int index = ctx.getIntArg(2).orElse(0) - 1;
                    if (index < 0 || index >= lines.size() || argCount(ctx) < 4) {
                        msg(ctx, "aliases.bad-line");
                        return;
                    }
                    lines.set(index, joinFrom(ctx, 3));
                    aliases().set(path + ".commands", lines);
                    saveAndApply(ctx, "aliases.updated", name);
                }
                case "remove" -> {
                    if (argCount(ctx) >= 3) {
                        int index = ctx.getIntArg(2).orElse(0) - 1;
                        if (index < 0 || index >= lines.size()) {
                            msg(ctx, "aliases.bad-line");
                            return;
                        }
                        lines.remove(index);
                        aliases().set(path + ".commands", lines);
                    } else {
                        aliases().set(path, null);
                    }
                    saveAndApply(ctx, "aliases.updated", name);
                }
                case "toggle" -> {
                    aliases().set(path + ".enabled", !aliases().getBoolean(path + ".enabled", true));
                    saveAndApply(ctx, "aliases.updated", name);
                }
                case "perm" -> {
                    String node = arg(ctx, 2);
                    aliases().set(path + ".permission", node.equalsIgnoreCase("none") ? "" : node);
                    saveAndApply(ctx, "aliases.updated", name);
                }
                case "tab" -> {
                    List<String> suggestions = argCount(ctx) < 3 || arg(ctx, 2).equalsIgnoreCase("none")
                            ? List.of() : List.of(joinFrom(ctx, 2).split(" "));
                    aliases().set(path + ".tab-complete", suggestions);
                    saveAndApply(ctx, "aliases.updated", name);
                }
                default -> msg(ctx, "aliases.usage");
            }
        }

        private void saveAndApply(CommandContext ctx, String path, String name) {
            file.save();
            registerAll();
            msg(ctx, path, "alias", name);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                return filter(List.of("list", "info", "add", "set", "remove", "toggle", "perm", "tab", "reload"), arg(ctx, 0));
            }
            if (argCount(ctx) == 2) {
                return filter(new ArrayList<>(aliases().getKeys(false)), arg(ctx, 1));
            }
            return List.of();
        }
    }
}
