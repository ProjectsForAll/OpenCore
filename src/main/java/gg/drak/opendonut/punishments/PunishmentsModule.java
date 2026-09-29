package gg.drak.opendonut.punishments;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.config.Messages;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.util.Durations;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.scheduling.TaskManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

/**
 * Bans: {@code /offend <player> <reason...> (time)} and {@code /unban <player|ban-id>}.
 * Bans are checked while the player logs in, before the server loads them.
 */
public final class PunishmentsModule implements Module, Listener {
    private static final String ID_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final DonutSMPCore plugin;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private String table;

    public PunishmentsModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    record Ban(String id, UUID uuid, String name, String reason, String staff, long created, long expires) {
        boolean permanent() {
            return expires <= 0;
        }
    }

    @Override
    public void enable() {
        table = plugin.database().table("bans");
        plugin.database().schema("CREATE TABLE IF NOT EXISTS " + table + " (ban_id VARCHAR(32) NOT NULL PRIMARY KEY, "
                + "uuid VARCHAR(36) NOT NULL, name VARCHAR(16), reason TEXT NOT NULL, staff VARCHAR(16) NOT NULL, "
                + "created BIGINT NOT NULL, expires BIGINT NOT NULL, active INT NOT NULL DEFAULT 1, "
                + "unbanned_by VARCHAR(16), unbanned_at BIGINT)");
        plugin.database().tryStatement("CREATE INDEX " + table + "_uuid ON " + table + " (uuid)");
        plugin.registerListener(this);
        new OffendCommand();
        new UnbanCommand();
    }

    /** The active ban for a player, if any. Database thread. */
    Optional<Ban> activeBan(UUID uuid) {
        long now = System.currentTimeMillis();
        return plugin.database().queryOne("SELECT ban_id, uuid, name, reason, staff, created, expires FROM " + table
                        + " WHERE uuid = ? AND active = 1 AND (expires <= 0 OR expires > ?) ORDER BY created DESC",
                row -> new Ban(row.getString(1), UUID.fromString(row.getString(2)), row.getString(3), row.getString(4),
                        row.getString(5), row.getLong(6), row.getLong(7)), uuid, now);
    }

    private Component screen(Ban ban) {
        List<String> lines = plugin.conf().yaml().getStringList(ban.permanent()
                ? "punishments.banned-message-permanent" : "punishments.banned-message");
        String timeLeft = ban.permanent() ? "∞" : Durations.format(ban.expires() - System.currentTimeMillis());
        Component out = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out = out.append(Component.newline());
            }
            out = out.append(Text.splice(Messages.apply(lines.get(i), "banid", ban.id(), "timeleft", timeLeft,
                    "appeal", plugin.conf().string("punishments.appeal-url", "")), "%reason%", Component.text(ban.reason())));
        }
        return out;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onLogin(AsyncPlayerPreLoginEvent event) {
        if (!plugin.conf().feature("punishments") || event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }
        try {
            plugin.database().supply(() -> activeBan(event.getUniqueId())).join()
                    .ifPresent(ban -> event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, screen(ban)));
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Could not check bans for " + event.getName() + ": " + exception.getMessage());
        }
    }

    private String newId() {
        StringBuilder id = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            id.append(ID_CHARS.charAt(RANDOM.nextInt(ID_CHARS.length())));
        }
        return plugin.conf().string("punishments.ban-id-format", "DS-{id}").replace("{id}", id);
    }

    private void webhook(String title, String description) {
        if (!plugin.conf().bool("punishments.webhook.enabled", false)) {
            return;
        }
        String url = plugin.conf().string("punishments.webhook.url", "");
        if (url.isBlank()) {
            return;
        }
        int color;
        try {
            color = Integer.parseInt(plugin.conf().string("punishments.webhook.color", "#2399FF").replace("#", ""), 16);
        } catch (NumberFormatException exception) {
            color = 0x2399FF;
        }
        String json = "{\"embeds\":[{\"title\":" + quote(title) + ",\"description\":" + quote(description)
                + ",\"color\":" + color + ",\"footer\":{\"text\":" + quote(plugin.conf().string("punishments.webhook.footer", "")) + "}}]}";
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build();
        http.sendAsync(request, HttpResponse.BodyHandlers.discarding()).exceptionally(error -> {
            plugin.getLogger().warning("Punishment webhook failed: " + error.getMessage());
            return null;
        });
    }

    private static String quote(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    /** {@code /offend <player> <reason...> (time)} — time like {@code 7d} or {@code perm}. */
    private final class OffendCommand extends OdCommand {
        OffendCommand() {
            super(PunishmentsModule.this.plugin, "offend", "punishments");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) < 2) {
                msg(ctx, "punishments.usage-offend");
                return;
            }
            OfflinePlayer target = gg.drak.opendonut.util.Players.known(arg(ctx, 0))
                    .orElse(null);
            if (target == null) {
                msg(ctx, "general.invalid-player");
                return;
            }
            String last = arg(ctx, argCount(ctx) - 1).toLowerCase(Locale.ROOT);
            long duration;
            String reason;
            if (last.equals("perm") || last.equals("permanent")) {
                duration = 0;
                reason = ctx.concat(1, argCount(ctx) - 2);
            } else if (argCount(ctx) >= 3 && Durations.tryParseMillis(last) > 0) {
                duration = Durations.tryParseMillis(last);
                reason = ctx.concat(1, argCount(ctx) - 2);
            } else {
                duration = Math.max(0, plugin.conf().integer("punishments.default-ban-days", 14)) * 86_400_000L;
                reason = joinFrom(ctx, 1);
            }
            if (reason.isBlank()) {
                msg(ctx, "punishments.usage-offend");
                return;
            }
            CommandSender sender = ctx.getCommandSender();
            long now = System.currentTimeMillis();
            Ban ban = new Ban(newId(), target.getUniqueId(), target.getName(), reason, sender.getName(), now,
                    duration <= 0 ? 0 : now + duration);
            plugin.database().run(() -> plugin.database().update("INSERT INTO " + table
                            + " (ban_id, uuid, name, reason, staff, created, expires, active) VALUES (?, ?, ?, ?, ?, ?, ?, 1)",
                    ban.id(), ban.uuid(), ban.name(), ban.reason(), ban.staff(), ban.created(), ban.expires()));
            Player online = target.getPlayer();
            if (online != null) {
                online.kick(screen(ban));
            }
            String length = ban.permanent() ? "permanent" : Durations.format(duration);
            msg(sender, "punishments.banned", "player", target.getName(), "banid", ban.id(), "time", length, "reason", reason);
            webhook("Player banned", "**" + target.getName() + "** was banned by **" + sender.getName() + "**\nReason: "
                    + reason + "\nLength: " + length + "\nBan ID: " + ban.id());
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                return onlineNames(arg(ctx, 0));
            }
            return argCount(ctx) >= 3 ? filter(List.of("1d", "7d", "14d", "30d", "perm"), arg(ctx, argCount(ctx) - 1)) : List.of();
        }
    }

    /** {@code /unban <player|ban-id>} */
    private final class UnbanCommand extends OdCommand {
        UnbanCommand() {
            super(PunishmentsModule.this.plugin, "unban", "punishments");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) < 1) {
                msg(ctx, "punishments.usage-unban");
                return;
            }
            String query = arg(ctx, 0);
            CommandSender sender = ctx.getCommandSender();
            UUID uuid = gg.drak.opendonut.util.Players.known(query).map(OfflinePlayer::getUniqueId).orElse(null);
            long now = System.currentTimeMillis();
            plugin.database().supply(() -> uuid != null
                    ? plugin.database().update("UPDATE " + table + " SET active = 0, unbanned_by = ?, unbanned_at = ? "
                    + "WHERE uuid = ? AND active = 1", sender.getName(), now, uuid)
                    : plugin.database().update("UPDATE " + table + " SET active = 0, unbanned_by = ?, unbanned_at = ? "
                    + "WHERE ban_id = ? AND active = 1", sender.getName(), now, query)).thenAccept(count -> TaskManager.runTask(() -> {
                if (count == 0) {
                    msg(sender, "punishments.not-banned", "target", query);
                    return;
                }
                msg(sender, "punishments.unbanned", "target", query);
                webhook("Player unbanned", "**" + query + "** was unbanned by **" + sender.getName() + "**");
            }));
        }
    }
}
