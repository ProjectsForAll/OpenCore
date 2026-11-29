package gg.drak.opencore.msg;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.settings.Setting;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * {@code /msg <player> <message>} and {@code /reply <message>}. Players who turned
 * private messages off in {@code /settings} can't be messaged, except by holders of
 * {@code opencore.msg.bypass}. Holders of {@code opencore.msg.spy} see every
 * private message.
 */
public final class MsgModule implements Module, Listener {
    public static final String BYPASS = "opencore.msg.bypass";
    public static final String SPY = "opencore.msg.spy";

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, UUID> lastPartner = new ConcurrentHashMap<>();

    @Override
    public void enable() {
        plugin.registerListener(this);
        new MsgCommand();
        new ReplyCommand();
    }

    void send(Player sender, Player target, String message) {
        if (target.equals(sender)) {
            plugin.getMessages().send(sender, "msg.self-message");
            return;
        }
        if (!plugin.getPlayerSettings().is(target, Setting.PRIVATE_MESSAGES) && !PermissionHelper.has(sender, BYPASS)) {
            plugin.getMessages().send(sender, "msg.disabled", "player", target.getName());
            return;
        }
        Component body = PermissionHelper.has(sender, "opencore.chat.color") ? Text.component(message) : Component.text(message);
        Text.send(sender, Text.splice(plugin.getMessages().raw("msg.format-to-sender", "target", target.getName()), "%message%", body)
                .clickEvent(ClickEvent.suggestCommand("/msg " + target.getName() + " ")));
        Text.send(target, Text.splice(plugin.getMessages().raw("msg.format-to-target", "sender", sender.getName()), "%message%", body)
                .clickEvent(ClickEvent.suggestCommand("/r ")));
        if (plugin.getPlayerSettings().is(target, Setting.SOUND_NOTIFICATIONS)) {
            target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7F, 1.5F);
        }
        lastPartner.put(sender.getUniqueId(), target.getUniqueId());
        lastPartner.put(target.getUniqueId(), sender.getUniqueId());
        String spy = plugin.getMessages().raw("msg.spy-format", "sender", sender.getName(), "target", target.getName());
        if (!spy.isEmpty()) {
            Component spyLine = Text.splice(spy, "%message%", body);
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (PermissionHelper.has(staff, SPY) && !staff.equals(sender) && !staff.equals(target)) {
                    Text.send(staff, spyLine);
                }
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastPartner.remove(event.getPlayer().getUniqueId());
    }

    private final class MsgCommand extends OcCommand {
        MsgCommand() {
            super("msg", "msg");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            if (argCount(ctx) < 2) {
                msg(player, "msg.usage-msg");
                return;
            }
            Player target = Bukkit.getPlayerExact(arg(ctx, 0));
            if (target == null) {
                msg(player, "msg.player-not-found");
                return;
            }
            send(player, target, joinFrom(ctx, 1));
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    private final class ReplyCommand extends OcCommand {
        ReplyCommand() {
            super("reply", "msg");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            if (argCount(ctx) < 1) {
                msg(player, "msg.usage-reply");
                return;
            }
            UUID partner = lastPartner.get(player.getUniqueId());
            Player target = partner == null ? null : Bukkit.getPlayer(partner);
            if (target == null) {
                msg(player, "msg.no-reply-target");
                return;
            }
            send(player, target, joinFrom(ctx, 0));
        }
    }
}
