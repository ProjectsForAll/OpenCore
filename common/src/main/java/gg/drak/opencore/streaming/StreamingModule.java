package gg.drak.opencore.streaming;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.util.Durations;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * Go-live announcements. Staff register streamers with {@code /streamer add <player>};
 * a registered streamer with {@code opencore.cc.live.go-live} runs {@code /imlive <link>} to
 * broadcast a clickable link, at most once per {@code streaming.announce-cooldown-seconds}.
 */
public final class StreamingModule implements Module {
    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, String> streamers = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastAnnounce = new ConcurrentHashMap<>();
    private String table;

    @Override
    public void enable() {
        table = plugin.getDatabase().table("streamers");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table
                + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(16) NOT NULL, added BIGINT NOT NULL)");
        reloadStoredData();
        new ImLiveCommand();
        new StreamerCommand();
    }

    @Override
    public void reloadStoredData() {
        streamers.clear();
        plugin.getDatabase().query("SELECT uuid, name FROM " + table,
                row -> streamers.put(UUID.fromString(row.getString(1)), row.getString(2)));
    }

    private static boolean validLink(String link) {
        try {
            URI uri = URI.create(link);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return (scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /** {@code /imlive <link> (streamer)} */
    private final class ImLiveCommand extends OcCommand {
        ImLiveCommand() {
            super("imlive", "streaming");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) < 1) {
                msg(ctx, "streaming.usage");
                return;
            }
            String link = arg(ctx, 0);
            if (!validLink(link)) {
                msg(ctx, "streaming.invalid-link");
                return;
            }
            UUID streamer;
            String name;
            if (argCount(ctx) >= 2) {
                if (!permitted(ctx, "opencore.commands.imlive.others")) {
                    return;
                }
                OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
                if (target == null) {
                    return;
                }
                streamer = target.getUniqueId();
                name = target.getName();
            } else {
                Player player = player(ctx);
                if (player == null || !permitted(ctx, "opencore.commands.imlive.default")) {
                    return;
                }
                streamer = player.getUniqueId();
                name = player.getName();
                long wait = lastAnnounce.getOrDefault(streamer, 0L)
                        + plugin.getConf().integer("streaming.announce-cooldown-seconds", 600) * 1000L - System.currentTimeMillis();
                if (wait > 0) {
                    msg(player, "streaming.cooldown", "time", Durations.format(wait));
                    return;
                }
            }
            if (!streamers.containsKey(streamer)) {
                msg(ctx, "streaming.not-registered", "player", name);
                return;
            }
            lastAnnounce.put(streamer, System.currentTimeMillis());
            for (String line : plugin.getMessages().lines("streaming.announcement", "player", name, "link", link)) {
                Component component = Text.component(line).clickEvent(ClickEvent.openUrl(link));
                Bukkit.getOnlinePlayers().forEach(online -> Text.send(online, component));
                Text.send(Bukkit.getConsoleSender(), component);
            }
        }
    }

    /** {@code /streamer <add|remove|list> (player)} */
    private final class StreamerCommand extends OcCommand {
        StreamerCommand() {
            super("streamer", "streaming");
        }

        @Override
        protected void execute(CommandContext ctx) {
            String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
            switch (action) {
                case "add", "remove" -> {
                    OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
                    if (target == null) {
                        return;
                    }
                    UUID uuid = target.getUniqueId();
                    if (action.equals("add")) {
                        streamers.put(uuid, target.getName());
                        long now = System.currentTimeMillis();
                        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                                plugin.getDatabase().upsert(table, new String[]{"uuid"}, new String[]{"name", "added"}),
                                uuid, target.getName(), now));
                        msg(ctx, "streaming.added", "player", target.getName());
                    } else {
                        streamers.remove(uuid);
                        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
                        msg(ctx, "streaming.removed", "player", target.getName());
                    }
                }
                case "list" -> msg(ctx, "streaming.list", "streamers",
                        streamers.isEmpty() ? "-" : String.join(", ", new ArrayList<>(streamers.values())));
                default -> msg(ctx, "streaming.usage-streamer");
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                return filter(List.of("add", "remove", "list"), arg(ctx, 0));
            }
            if (argCount(ctx) == 2) {
                return arg(ctx, 0).equalsIgnoreCase("remove")
                        ? filter(new ArrayList<>(streamers.values()), arg(ctx, 1)) : onlineNames(arg(ctx, 1));
            }
            return List.of();
        }
    }
}
