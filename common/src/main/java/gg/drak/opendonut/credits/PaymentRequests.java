package gg.drak.opendonut.credits;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * {@code /credits ask}: one pending request per target player, which they accept or deny
 * before it times out after {@code credits.payment-request-timeout-seconds}.
 */
final class PaymentRequests implements Listener {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private final CreditsModule credits = OpenDonut.getInstance().getCredits();
    private final Map<UUID, Request> byTarget = new ConcurrentHashMap<>();

    void send(Player requester, Player target, long amount) {
        cancel(target.getUniqueId());
        int timeout = Math.max(5, plugin.getConf().integer("credits.payment-request-timeout-seconds", 60));
        Request request = new Request(requester.getUniqueId(), amount);
        byTarget.put(target.getUniqueId(), request);
        request.expiry = TaskManager.runTaskLater(() -> expire(target.getUniqueId(), request), timeout * 20L);

        String formatted = credits.format(amount);
        plugin.getMessages().send(target, "credits.ask-received", "player", requester.getName(), "amount", formatted);
        Component accept = Text.component(plugin.getMessages().raw("credits.ask-accept-button"))
                .clickEvent(ClickEvent.runCommand("/credits accept"))
                .hoverEvent(HoverEvent.showText(Text.component(plugin.getMessages().raw("credits.ask-accept-hover"))));
        Component deny = Text.component(plugin.getMessages().raw("credits.ask-deny-button"))
                .clickEvent(ClickEvent.runCommand("/credits deny"))
                .hoverEvent(HoverEvent.showText(Text.component(plugin.getMessages().raw("credits.ask-deny-hover"))));
        target.sendMessage(accept.append(Component.space()).append(deny));
        plugin.getMessages().send(requester, "credits.ask-sent", "player", target.getName(), "amount", formatted);
    }

    /** The target pays the requester. */
    void accept(Player target) {
        Request request = byTarget.remove(target.getUniqueId());
        if (request == null) {
            plugin.getMessages().send(target, "credits.no-pending-request");
            return;
        }
        request.cancelExpiry();
        Player requester = Bukkit.getPlayer(request.requester);
        if (requester == null) {
            plugin.getMessages().send(target, "credits.request-sender-offline");
            return;
        }
        if (!credits.getStore().transfer(target.getUniqueId(), requester.getUniqueId(), request.amount)) {
            plugin.getMessages().send(target, "credits.insufficient");
            plugin.getMessages().send(requester, "credits.request-failed");
            return;
        }
        String formatted = credits.format(request.amount);
        plugin.getMessages().send(target, "credits.ask-accepted-target", "player", requester.getName(), "amount", formatted);
        plugin.getMessages().send(requester, "credits.ask-accepted-sender", "player", target.getName(), "amount", formatted);
    }

    void deny(Player target) {
        Request request = byTarget.remove(target.getUniqueId());
        if (request == null) {
            plugin.getMessages().send(target, "credits.no-pending-request");
            return;
        }
        request.cancelExpiry();
        plugin.getMessages().send(target, "credits.ask-denied-target");
        Player requester = Bukkit.getPlayer(request.requester);
        if (requester != null) {
            plugin.getMessages().send(requester, "credits.ask-denied-sender", "player", target.getName());
        }
    }

    private void expire(UUID target, Request request) {
        if (!byTarget.remove(target, request)) {
            return;
        }
        Player targetPlayer = Bukkit.getPlayer(target);
        if (targetPlayer != null) {
            plugin.getMessages().send(targetPlayer, "credits.request-expired");
        }
        Player requester = Bukkit.getPlayer(request.requester);
        if (requester != null) {
            plugin.getMessages().send(requester, "credits.request-expired");
        }
    }

    private void cancel(UUID target) {
        Request previous = byTarget.remove(target);
        if (previous != null) {
            previous.cancelExpiry();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        cancel(uuid);
        byTarget.entrySet().removeIf(entry -> {
            if (!entry.getValue().requester.equals(uuid)) {
                return false;
            }
            entry.getValue().cancelExpiry();
            Player target = Bukkit.getPlayer(entry.getKey());
            if (target != null) {
                plugin.getMessages().send(target, "credits.request-sender-offline");
            }
            return true;
        });
    }

    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class Request {
        private final UUID requester;
        private final long amount;
        private MyScheduledTask expiry;

        private void cancelExpiry() {
            if (expiry != null) {
                expiry.cancel();
            }
        }
    }
}
