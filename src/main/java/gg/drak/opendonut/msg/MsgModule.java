package gg.drak.opendonut.msg;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.util.Text;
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
 * {@code donutsmpcore.msg.bypass}. Holders of {@code donutsmpcore.msg.spy} see every
 * private message.
 */
public final class MsgModule implements Module, Listener {
    public static final String BYPASS = "donutsmpcore.msg.bypass";
    public static final String SPY = "donutsmpcore.msg.spy";

    private final DonutSMPCore plugin;
    private final Map<UUID, UUID> lastPartner = new ConcurrentHashMap<>();

    public MsgModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        plugin.registerListener(this);
        new MsgCommand();
        new ReplyCommand();
    }

    void send(Player sender, Player target, String message) {
        if (target.equals(sender)) {
            plugin.messages().send(sender, "msg.self-message");
            return;
        }
        if (!plugin.playerSettings().is(target, Setting.PRIVATE_MESSAGES) && !sender.hasPermission(BYPASS)) {
            plugin.messages().send(sender, "msg.disabled", "player", target.getName());
            return;
        }
        Component body = sender.hasPermission("donutsmpcore.chat.color") ? Text.component(message) : Component.text(message);
        sender.sendMessage(Text.splice(plugin.messages().raw("msg.format-to-sender", "target", target.getName()), "%message%", body)
                .clickEvent(ClickEvent.suggestCommand("/msg " + target.getName() + " ")));
        target.sendMessage(Text.splice(plugin.messages().raw("msg.format-to-target", "sender", sender.getName()), "%message%", body)
                .clickEvent(ClickEvent.suggestCommand("/r ")));
        if (plugin.playerSettings().is(target, Setting.SOUND_NOTIFICATIONS)) {
            target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7F, 1.5F);
        }
        lastPartner.put(sender.getUniqueId(), target.getUniqueId());
        lastPartner.put(target.getUniqueId(), sender.getUniqueId());
        String spy = plugin.messages().raw("msg.spy-format", "sender", sender.getName(), "target", target.getName());
        if (!spy.isEmpty()) {
            Component spyLine = Text.splice(spy, "%message%", body);
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (staff.hasPermission(SPY) && !staff.equals(sender) && !staff.equals(target)) {
                    staff.sendMessage(spyLine);
                }
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastPartner.remove(event.getPlayer().getUniqueId());
    }

    private final class MsgCommand extends OdCommand {
        MsgCommand() {
            super(MsgModule.this.plugin, "msg", "msg");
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

    private final class ReplyCommand extends OdCommand {
        ReplyCommand() {
            super(MsgModule.this.plugin, "reply", "msg");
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
