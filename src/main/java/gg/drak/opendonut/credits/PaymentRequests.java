package gg.drak.opendonut.credits;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
    private final DonutSMPCore plugin;
    private final CreditsModule credits;
    private final Map<UUID, Request> byTarget = new ConcurrentHashMap<>();

    PaymentRequests(DonutSMPCore plugin, CreditsModule credits) {
        this.plugin = plugin;
        this.credits = credits;
    }

    void send(Player requester, Player target, long amount) {
        cancel(target.getUniqueId());
        int timeout = Math.max(5, plugin.conf().integer("credits.payment-request-timeout-seconds", 60));
        Request request = new Request(requester.getUniqueId(), amount);
        byTarget.put(target.getUniqueId(), request);
        request.expiry = TaskManager.runTaskLater(() -> expire(target.getUniqueId(), request), timeout * 20L);

        String formatted = credits.format(amount);
        plugin.messages().send(target, "credits.ask-received", "player", requester.getName(), "amount", formatted);
        Component accept = Text.component(plugin.messages().raw("credits.ask-accept-button"))
                .clickEvent(ClickEvent.runCommand("/credits accept"))
                .hoverEvent(HoverEvent.showText(Text.component(plugin.messages().raw("credits.ask-accept-hover"))));
        Component deny = Text.component(plugin.messages().raw("credits.ask-deny-button"))
                .clickEvent(ClickEvent.runCommand("/credits deny"))
                .hoverEvent(HoverEvent.showText(Text.component(plugin.messages().raw("credits.ask-deny-hover"))));
        target.sendMessage(accept.append(Component.space()).append(deny));
        plugin.messages().send(requester, "credits.ask-sent", "player", target.getName(), "amount", formatted);
    }

    /** The target pays the requester. */
    void accept(Player target) {
        Request request = byTarget.remove(target.getUniqueId());
        if (request == null) {
            plugin.messages().send(target, "credits.no-pending-request");
            return;
        }
        request.cancelExpiry();
        Player requester = Bukkit.getPlayer(request.requester);
        if (requester == null) {
            plugin.messages().send(target, "credits.request-sender-offline");
            return;
        }
        if (!credits.store().transfer(target.getUniqueId(), requester.getUniqueId(), request.amount)) {
            plugin.messages().send(target, "credits.insufficient");
            plugin.messages().send(requester, "credits.request-failed");
            return;
        }
        String formatted = credits.format(request.amount);
        plugin.messages().send(target, "credits.ask-accepted-target", "player", requester.getName(), "amount", formatted);
        plugin.messages().send(requester, "credits.ask-accepted-sender", "player", target.getName(), "amount", formatted);
    }

    void deny(Player target) {
        Request request = byTarget.remove(target.getUniqueId());
        if (request == null) {
            plugin.messages().send(target, "credits.no-pending-request");
            return;
        }
        request.cancelExpiry();
        plugin.messages().send(target, "credits.ask-denied-target");
        Player requester = Bukkit.getPlayer(request.requester);
        if (requester != null) {
            plugin.messages().send(requester, "credits.ask-denied-sender", "player", target.getName());
        }
    }

    private void expire(UUID target, Request request) {
        if (!byTarget.remove(target, request)) {
            return;
        }
        Player targetPlayer = Bukkit.getPlayer(target);
        if (targetPlayer != null) {
            plugin.messages().send(targetPlayer, "credits.request-expired");
        }
        Player requester = Bukkit.getPlayer(request.requester);
        if (requester != null) {
            plugin.messages().send(requester, "credits.request-expired");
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
                plugin.messages().send(target, "credits.request-sender-offline");
            }
            return true;
        });
    }

    private static final class Request {
        private final UUID requester;
        private final long amount;
        private MyScheduledTask expiry;

        private Request(UUID requester, long amount) {
            this.requester = requester;
            this.amount = amount;
        }

        private void cancelExpiry() {
            if (expiry != null) {
                expiry.cancel();
            }
        }
    }
}
