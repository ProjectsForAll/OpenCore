package gg.drak.opencore.display;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.settings.Setting;
import gg.drak.opencore.util.Players;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Nicknames ({@code /nick}), the display name built from {@code display-name.format}
 * (LuckPerms prefix/suffix plus nickname), the tab-list name, and join/quit messages.
 */
public final class DisplayModule implements Module, PlayerLifecycle.PlayerData, Listener {
    private static final String NICK_USE = "opencore.commands.nick.default";
    private static final String NICK_OTHERS = "opencore.commands.nick.others";
    private static final String NICK_COLOR = "opencore.commands.nick.color";

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, String> nicknames = new ConcurrentHashMap<>();
    private final List<Function<Player, String>> tabSuffixes = new CopyOnWriteArrayList<>();
    private String table;

    @Override
    public void enable() {
        table = plugin.getDatabase().table("nicknames");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table
                + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, nickname VARCHAR(128) NOT NULL)");
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
        Integrations.onLuckPermsChange(plugin, uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                TaskManager.runTask(player, () -> refresh(player));
            }
        });
        new NickCommand();
    }

    @Override
    public void load(UUID uuid, String name) {
        plugin.getDatabase().queryOne("SELECT nickname FROM " + table + " WHERE uuid = ?", row -> row.getString(1), uuid)
                .ifPresentOrElse(nick -> nicknames.put(uuid, nick), () -> nicknames.remove(uuid));
    }

    @Override
    public void joined(Player player) {
        refresh(player);
    }

    @Override
    public void unload(Player player) {
        nicknames.remove(player.getUniqueId());
    }

    /** Adds text appended to tab-list names (for example an AFK marker). */
    public void addTabSuffix(Function<Player, String> suffix) {
        tabSuffixes.add(suffix);
    }

    /** The nickname, or the username when none is set. */
    public String nickname(Player player) {
        return nicknames.getOrDefault(player.getUniqueId(), player.getName());
    }

    /** {@code display-name.format} with prefix, suffix and nickname filled in, as raw text. */
    public String displayNameRaw(Player player) {
        return plugin.getConf().string("display-name.format", "%prefix%%nickname%%suffix%")
                .replace("%prefix%", Integrations.prefix(player))
                .replace("%suffix%", Integrations.suffix(player))
                .replace("%nickname%", nickname(player))
                .replace("%player%", player.getName());
    }

    public Component displayName(Player player) {
        return Text.component(displayNameRaw(player));
    }

    /** Re-applies the player's display and tab-list names. */
    public void refresh(Player player) {
        Component name = displayName(player);
        player.setDisplayName(Text.legacy(name));
        StringBuilder suffix = new StringBuilder();
        for (Function<Player, String> provider : tabSuffixes) {
            String part = provider.apply(player);
            if (part != null) {
                suffix.append(part);
            }
        }
        player.setPlayerListName(Text.legacy(suffix.length() == 0 ? name : name.append(Text.component(suffix.toString()))));
    }

    // ---- join / quit messages ----------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getConf().bool("connection-messages.enabled", true)) {
            return;
        }
        event.setJoinMessage(null);
        Player player = event.getPlayer();
        refresh(player);
        announce(plugin.getConf().string("connection-messages.login", "&8[&a+&8] &r%displayname%"), player);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        if (!plugin.getConf().bool("connection-messages.enabled", true)) {
            return;
        }
        event.setQuitMessage(null);
        announce(plugin.getConf().string("connection-messages.logout", "&8[&c-&8] &r%displayname%"), event.getPlayer());
    }

    private void announce(String format, Player subject) {
        if (format == null || format.isBlank()) {
            return;
        }
        String raw = Integrations.placeholders(subject, format
                .replace("%displayname%", displayNameRaw(subject))
                .replace("%player%", subject.getName()));
        Component message = Text.component(raw);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (plugin.getPlayerSettings().is(viewer, Setting.SERVER_MESSAGES)) {
                Text.send(viewer, message);
            }
        }
        Text.send(Bukkit.getConsoleSender(), message);
    }

    // ---- nicknames ---------------------------------------------------------------------

    void setNickname(UUID uuid, String nickname) {
        if (nickname == null) {
            nicknames.remove(uuid);
            plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
        } else {
            nicknames.put(uuid, nickname);
            plugin.getDatabase().run(() -> plugin.getDatabase().update(
                    plugin.getDatabase().upsert(table, new String[]{"uuid"}, new String[]{"nickname"}), uuid, nickname));
        }
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            refresh(online);
        }
    }

    /** Clears a player's nickname (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        setNickname(uuid, null);
    }

    /** {@code /nick <display> (player)} or {@code /nick reset (player)} */
    private final class NickCommand extends OcCommand {
        NickCommand() {
            super("nick");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) == 0) {
                msg(ctx, "nick.usage");
                return;
            }
            boolean reset = List.of("reset", "off", "clear").contains(arg(ctx, 0).toLowerCase(java.util.Locale.ROOT));
            OfflinePlayer target;
            String display;
            if (argCount(ctx) >= 2 && PermissionHelper.has(ctx.getCommandSender(), NICK_OTHERS)) {
                target = Players.known(arg(ctx, argCount(ctx) - 1)).orElse(null);
                if (target == null) {
                    msg(ctx, "general.invalid-player");
                    return;
                }
                display = reset ? null : ctx.concat(0, argCount(ctx) - 2);
            } else {
                Player self = player(ctx);
                if (self == null || !permitted(ctx, NICK_USE)) {
                    return;
                }
                target = self;
                display = reset ? null : joinFrom(ctx, 0);
            }
            if (display != null) {
                if (!PermissionHelper.has(ctx.getCommandSender(), NICK_COLOR)) {
                    display = Text.strip(display);
                }
                String plain = Text.strip(display);
                int max = plugin.getConf().integer("nick.max-length", 16);
                if (plain.isBlank() || plain.length() > max || !plain.matches("[A-Za-z0-9_ .-]+")) {
                    msg(ctx, "nick.invalid", "max", max);
                    return;
                }
                Player other = Players.exact(plain);
                if (other != null && !other.getUniqueId().equals(target.getUniqueId())) {
                    msg(ctx, "nick.taken");
                    return;
                }
            }
            setNickname(target.getUniqueId(), display);
            boolean self = ctx.getCommandSender() instanceof Player player && player.getUniqueId().equals(target.getUniqueId());
            if (display == null) {
                msg(ctx, self ? "nick.cleared" : "nick.cleared-other", "player", target.getName());
            } else {
                msg(ctx, self ? "nick.set" : "nick.set-other", "player", target.getName(), "nick", display);
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                return filter(List.of("reset"), arg(ctx, 0));
            }
            return PermissionHelper.has(ctx.getCommandSender(), NICK_OTHERS) ? onlineNames(arg(ctx, argCount(ctx) - 1)) : List.of();
        }
    }
}
