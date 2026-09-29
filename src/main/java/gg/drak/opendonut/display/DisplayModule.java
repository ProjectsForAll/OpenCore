package gg.drak.opendonut.display;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.util.Players;
import gg.drak.opendonut.util.Text;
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
    private static final String NICK_USE = "donutsmpcore.nick.use";
    private static final String NICK_OTHERS = "donutsmpcore.nick.others";
    private static final String NICK_COLOR = "donutsmpcore.nick.color";

    private final DonutSMPCore plugin;
    private final Map<UUID, String> nicknames = new ConcurrentHashMap<>();
    private final List<Function<Player, String>> tabSuffixes = new CopyOnWriteArrayList<>();
    private String table;

    public DisplayModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        table = plugin.database().table("nicknames");
        plugin.database().schema("CREATE TABLE IF NOT EXISTS " + table
                + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, nickname VARCHAR(128) NOT NULL)");
        plugin.lifecycle().register(this);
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
        plugin.database().queryOne("SELECT nickname FROM " + table + " WHERE uuid = ?", row -> row.getString(1), uuid)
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
        return plugin.conf().string("display-name.format", "%prefix%%nickname%%suffix%")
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
        player.displayName(name);
        StringBuilder suffix = new StringBuilder();
        for (Function<Player, String> provider : tabSuffixes) {
            String part = provider.apply(player);
            if (part != null) {
                suffix.append(part);
            }
        }
        player.playerListName(suffix.isEmpty() ? name : name.append(Text.component(suffix.toString())));
    }

    // ---- join / quit messages ----------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.conf().bool("connection-messages.enabled", true)) {
            return;
        }
        event.joinMessage(null);
        Player player = event.getPlayer();
        refresh(player);
        announce(plugin.conf().string("connection-messages.login", "&8[&a+&8] &r%displayname%"), player);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        if (!plugin.conf().bool("connection-messages.enabled", true)) {
            return;
        }
        event.quitMessage(null);
        announce(plugin.conf().string("connection-messages.logout", "&8[&c-&8] &r%displayname%"), event.getPlayer());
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
            if (plugin.playerSettings().is(viewer, Setting.SERVER_MESSAGES)) {
                viewer.sendMessage(message);
            }
        }
        Bukkit.getConsoleSender().sendMessage(message);
    }

    // ---- nicknames ---------------------------------------------------------------------

    void setNickname(UUID uuid, String nickname) {
        if (nickname == null) {
            nicknames.remove(uuid);
            plugin.database().run(() -> plugin.database().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
        } else {
            nicknames.put(uuid, nickname);
            plugin.database().run(() -> plugin.database().update(
                    plugin.database().upsert(table, new String[]{"uuid"}, new String[]{"nickname"}), uuid, nickname));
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
    private final class NickCommand extends OdCommand {
        NickCommand() {
            super(DisplayModule.this.plugin, "nick");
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
            if (argCount(ctx) >= 2 && ctx.getCommandSender().hasPermission(NICK_OTHERS)) {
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
                if (!ctx.getCommandSender().hasPermission(NICK_COLOR)) {
                    display = Text.strip(display);
                }
                String plain = Text.strip(display);
                int max = plugin.conf().integer("nick.max-length", 16);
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
            return ctx.getCommandSender().hasPermission(NICK_OTHERS) ? onlineNames(arg(ctx, argCount(ctx) - 1)) : List.of();
        }
    }
}
