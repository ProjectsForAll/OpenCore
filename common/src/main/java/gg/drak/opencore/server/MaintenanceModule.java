package gg.drak.opencore.server;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.YamlFile;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

/**
 * Maintenance mode, kept in {@code maintenance.yml} so it survives a restart. While on,
 * only players on {@code users.allow} (by name or UUID) and server operators can join;
 * turning it on kicks everyone else online, except holders of
 * {@code opencore.maintenance.bypass}. Permissions can't be checked before a player
 * has joined, so the bypass permission only spares players already online.
 */
public final class MaintenanceModule implements Module, Listener {
    public static final String BYPASS = "opencore.maintenance.bypass";

    private final OpenCore plugin = OpenCore.getInstance();
    private YamlFile file;

    @Override
    public void enable() {
        file = new YamlFile("maintenance.yml", true);
        plugin.registerListener(this);
        new MaintenanceCommand();
    }

    @Override
    public void reload() {
        file.reload();
    }

    public boolean isEnabled() {
        return file.getYaml().getBoolean("enabled", false);
    }

    /**
     * Switches maintenance mode. Turning it on kicks every online player it doesn't allow,
     * with {@code kickMessage} or, when that is null, {@code message.kick}.
     */
    public void setEnabled(boolean on, String kickMessage) {
        file.getYaml().set("enabled", on);
        file.save();
        if (!on) {
            return;
        }
        Component screen = kickMessage == null || kickMessage.isBlank()
                ? screen("message.kick")
                : Text.component(plugin.getValues().apply(null, kickMessage));
        for (Player player : List.copyOf(Bukkit.getOnlinePlayers())) {
            if (!PermissionHelper.has(player, BYPASS) && !allowed(player.getUniqueId(), player.getName())) {
                player.kickPlayer(Text.legacy(screen));
            }
        }
    }

    public List<String> users() {
        return file.getYaml().getStringList("users.allow");
    }

    /** Whether the player is on the allow list or is a server operator. */
    public boolean allowed(UUID uuid, String name) {
        for (String entry : users()) {
            if (entry.equalsIgnoreCase(name) || entry.equalsIgnoreCase(uuid.toString())) {
                return true;
            }
        }
        return Bukkit.getOfflinePlayer(uuid).isOp();
    }

    /** Adds a name or UUID to the allow list; false when it is already there. */
    public boolean addUser(String entry) {
        List<String> list = new ArrayList<>(users());
        if (list.stream().anyMatch(existing -> existing.equalsIgnoreCase(entry))) {
            return false;
        }
        list.add(entry);
        file.getYaml().set("users.allow", list);
        file.save();
        return true;
    }

    /** Removes a name or UUID from the allow list; false when it wasn't there. */
    public boolean removeUser(String entry) {
        List<String> list = new ArrayList<>(users());
        if (!list.removeIf(existing -> existing.equalsIgnoreCase(entry))) {
            return false;
        }
        file.getYaml().set("users.allow", list);
        file.save();
        return true;
    }

    /** The lines at {@code path} with {@code %opencore_...%} placeholders applied, one per line. */
    private Component screen(String path) {
        List<String> lines = file.getYaml().isList(path) ? file.getYaml().getStringList(path)
                : List.of(file.getYaml().getString(path, ""));
        Component out = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out = out.append(Component.newline());
            }
            out = out.append(Text.component(plugin.getValues().apply(null, lines.get(i))));
        }
        return out;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED || !isEnabled()
                || allowed(event.getUniqueId(), event.getName())) {
            return;
        }
        event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Text.legacy(screen("message.join")));
    }

    /** {@code /maintenance <on (kick message)|off|status>} and {@code /maintenance users <add|remove> <player-name|player-uuid>} */
    private final class MaintenanceCommand extends OcCommand {
        MaintenanceCommand() {
            super("maintenance");
        }

        @Override
        protected void execute(CommandContext ctx) {
            switch (arg(ctx, 0).toLowerCase(Locale.ROOT)) {
                case "on" -> {
                    setEnabled(true, argCount(ctx) >= 2 ? joinFrom(ctx, 1) : null);
                    msg(ctx, "maintenance.turned-on");
                }
                case "off" -> {
                    setEnabled(false, null);
                    msg(ctx, "maintenance.turned-off");
                }
                case "status" -> msg(ctx, "maintenance.status", "state", isEnabled() ? "on" : "off",
                        "users", users().isEmpty() ? "-" : String.join(", ", users()));
                case "users" -> {
                    String action = arg(ctx, 1).toLowerCase(Locale.ROOT);
                    String entry = arg(ctx, 2);
                    if (entry.isEmpty() || !(action.equals("add") || action.equals("remove"))) {
                        msg(ctx, "maintenance.users-usage");
                        return;
                    }
                    if (action.equals("add")) {
                        msg(ctx, addUser(entry) ? "maintenance.user-added" : "maintenance.user-already", "user", entry);
                    } else {
                        msg(ctx, removeUser(entry) ? "maintenance.user-removed" : "maintenance.user-unknown", "user", entry);
                    }
                }
                default -> msg(ctx, "maintenance.usage");
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return switch (argCount(ctx)) {
                case 1 -> filter(List.of("on", "off", "status", "users"), arg(ctx, 0));
                case 2 -> arg(ctx, 0).equalsIgnoreCase("users") ? filter(List.of("add", "remove"), arg(ctx, 1)) : List.of();
                case 3 -> !arg(ctx, 0).equalsIgnoreCase("users") ? List.of()
                        : arg(ctx, 1).equalsIgnoreCase("remove") ? filter(users(), arg(ctx, 2)) : onlineNames(arg(ctx, 2));
                default -> List.of();
            };
        }
    }
}
