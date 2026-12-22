package gg.drak.opencore.tpa;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.settings.Setting;
import gg.drak.opencore.util.Completions;
import gg.drak.opencore.util.StoredLocation;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Teleport requests. {@code /tpa} asks to go to someone, {@code /tpahere} asks them to
 * come to you; the receiver accepts with {@code /tpaccept}. Players can refuse either
 * kind in {@code /settings}, auto-accept with {@code /tpauto}, and choose whether
 * sending and accepting go through a confirmation menu.
 */
public final class TpaModule implements Module, Listener {
    private final OpenCore plugin = OpenCore.getInstance();
    /** Requests waiting on each receiver, oldest first. */
    private final Map<UUID, List<Request>> incoming = new ConcurrentHashMap<>();

    @Override
    public void enable() {
        plugin.registerListener(this);
        new RequestCommand(false);
        new RequestCommand(true);
        new AcceptCommand();
        new DenyCommand();
        new CancelCommand();
        new AutoCommand();
    }

    @RequiredArgsConstructor
    private enum Type {
        TPA("tpa"),
        TPAHERE("tpahere");

        private final String label;
    }

    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private final class Request {
        private final UUID sender;
        private final UUID receiver;
        private final Type type;
        private MyScheduledTask expiry;
    }

    // ---- request flow ------------------------------------------------------------------

    private void send(Player sender, Player receiver, Type type) {
        Setting accepts = type == Type.TPA ? Setting.TPA_REQUESTS : Setting.TPA_HERE_REQUESTS;
        if (!plugin.getPlayerSettings().is(receiver, accepts)) {
            plugin.getMessages().send(sender, "tpa.requests-disabled", "player", receiver.getName(), "type", type.label);
            return;
        }
        if (Integrations.inDungeonWorld(receiver.getLocation())) {
            plugin.getMessages().send(sender, "tpa.target-in-dungeon", "player", receiver.getName());
            return;
        }
        List<Request> list = incoming.computeIfAbsent(receiver.getUniqueId(), ignored -> new CopyOnWriteArrayList<>());
        list.removeIf(existing -> existing.sender.equals(sender.getUniqueId()));
        Request request = new Request(sender.getUniqueId(), receiver.getUniqueId(), type);
        list.add(request);
        int timeout = Math.max(5, plugin.getConf().integer("tpa.request-timeout", 60));
        request.expiry = TaskManager.runTaskLater(() -> expire(request), timeout * 20L);

        plugin.getMessages().send(sender, "tpa.sent-request", "player", receiver.getName(), "type", type.label);
        plugin.getMessages().actionBar(sender, "tpa.sent-request-actionbar", "type", type.label);

        if (plugin.getPlayerSettings().is(receiver, Setting.TPA_AUTO_ACCEPT)) {
            accept(receiver, request);
            return;
        }
        plugin.getMessages().send(receiver, "tpa.request-received-line1", "player", sender.getName(), "type", type.label);
        Text.send(receiver, Text.component(plugin.getMessages().raw("tpa.request-received-click", "player", sender.getName()))
                .clickEvent(ClickEvent.runCommand("/tpaccept " + sender.getName()))
                .hoverEvent(HoverEvent.showText(Text.component(plugin.getMessages().raw("tpa.request-received-hover")))));
        if (plugin.getPlayerSettings().is(receiver, Setting.SOUND_NOTIFICATIONS)) {
            receiver.playSound(receiver.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1F, 1.2F);
        }
    }

    private void accept(Player receiver, Request request) {
        remove(request);
        Player sender = Bukkit.getPlayer(request.sender);
        if (sender == null) {
            plugin.getMessages().send(receiver, "tpa.request-expired");
            return;
        }
        Player mover = request.type == Type.TPA ? sender : receiver;
        Player anchor = request.type == Type.TPA ? receiver : sender;
        if (request.type == Type.TPA) {
            plugin.getMessages().send(receiver, "tpa.accepted");
            plugin.getMessages().send(sender, "tpa.tpa-accepted-by", "player", receiver.getName());
        } else {
            plugin.getMessages().send(receiver, "tpa.accepted-tpahere", "player", sender.getName());
            plugin.getMessages().send(sender, "tpa.tpahere-accepted-by", "player", receiver.getName());
        }
        plugin.getTeleports().teleport(mover, () -> anchor.isOnline() ? anchor.getLocation() : null,
                "tpa.teleported", "player", anchor.getName());
    }

    private void deny(Player receiver, Request request) {
        remove(request);
        Player sender = Bukkit.getPlayer(request.sender);
        plugin.getMessages().send(receiver, "tpa.you-denied-from", "player", sender == null ? "?" : sender.getName());
        if (sender != null) {
            plugin.getMessages().send(sender, "tpa.denied-by", "player", receiver.getName());
        }
    }

    private void expire(Request request) {
        if (!remove(request)) {
            return;
        }
        Player sender = Bukkit.getPlayer(request.sender);
        Player receiver = Bukkit.getPlayer(request.receiver);
        if (sender != null) {
            plugin.getMessages().send(sender, "tpa.expired");
        }
        if (receiver != null) {
            plugin.getMessages().send(receiver, "tpa.request-expired-from", "player", sender == null ? "?" : sender.getName());
        }
    }

    private boolean remove(Request request) {
        if (request.expiry != null) {
            request.expiry.cancel();
        }
        List<Request> list = incoming.get(request.receiver);
        return list != null && list.remove(request);
    }

    /** The newest request to {@code receiver}, or the one from {@code senderName} when given. */
    private Request find(Player receiver, String senderName) {
        List<Request> list = incoming.getOrDefault(receiver.getUniqueId(), List.of());
        if (list.isEmpty()) {
            return null;
        }
        if (senderName == null || senderName.isBlank()) {
            return list.get(list.size() - 1);
        }
        for (Request request : list) {
            Player sender = Bukkit.getPlayer(request.sender);
            if (sender != null && sender.getName().equalsIgnoreCase(senderName)) {
                return request;
            }
        }
        return null;
    }

    private List<Request> outgoing(Player sender) {
        List<Request> out = new ArrayList<>();
        for (List<Request> list : incoming.values()) {
            for (Request request : list) {
                if (request.sender.equals(sender.getUniqueId())) {
                    out.add(request);
                }
            }
        }
        return out;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        List<Request> received = incoming.remove(uuid);
        if (received != null) {
            received.forEach(request -> {
                if (request.expiry != null) {
                    request.expiry.cancel();
                }
            });
        }
        for (Request request : outgoing(event.getPlayer())) {
            remove(request);
        }
    }

    // ---- commands ----------------------------------------------------------------------

    /** {@code /tpa <player>} and {@code /tpahere <player>}. */
    private final class RequestCommand extends OcCommand {
        private final Type type;

        RequestCommand(boolean here) {
            super(here ? "tpahere" : "tpa", "tpa");
            this.type = here ? Type.TPAHERE : Type.TPA;
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            if (argCount(ctx) < 1) {
                msg(player, "tpa.usage", "command", type.label);
                return;
            }
            Player target = online(ctx, arg(ctx, 0));
            if (target == null) {
                return;
            }
            if (target.equals(player)) {
                msg(player, "tpa.self");
                return;
            }
            if (plugin.getPlayerSettings().is(player, Setting.TPA_CONFIRM_MENUS)) {
                new ConfirmMenu(player, target, type, null).open();
            } else {
                send(player, target, type);
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) != 1) {
                return List.of();
            }
            return onlineNames(arg(ctx, 0)).stream()
                    .filter(name -> !name.equalsIgnoreCase(ctx.getCommandSender().getName())).toList();
        }
    }

    /** {@code /tpaccept (player)} */
    private final class AcceptCommand extends OcCommand {
        AcceptCommand() {
            super("tpaccept", "tpa");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            Request request = find(player, arg(ctx, 0));
            if (request == null) {
                msg(player, "tpa.no-pending");
                return;
            }
            Player sender = Bukkit.getPlayer(request.sender);
            if (sender == null) {
                remove(request);
                msg(player, "tpa.request-expired");
                return;
            }
            if (plugin.getPlayerSettings().is(player, Setting.TPA_CONFIRM_MENUS)) {
                new ConfirmMenu(player, sender, request.type, request).open();
            } else {
                accept(player, request);
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 && ctx.getCommandSender() instanceof Player player ? senders(player, arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /tpdeny (player)} */
    private final class DenyCommand extends OcCommand {
        DenyCommand() {
            super("tpdeny", "tpa");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            Request request = find(player, arg(ctx, 0));
            if (request == null) {
                msg(player, "tpa.no-pending");
                return;
            }
            deny(player, request);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 && ctx.getCommandSender() instanceof Player player ? senders(player, arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /tpacancel (player)} — withdraws your outgoing requests. */
    private final class CancelCommand extends OcCommand {
        CancelCommand() {
            super("tpacancel", "tpa");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            String only = arg(ctx, 0);
            int cancelled = 0;
            for (Request request : outgoing(player)) {
                Player receiver = Bukkit.getPlayer(request.receiver);
                if (!only.isBlank() && (receiver == null || !receiver.getName().equalsIgnoreCase(only))) {
                    continue;
                }
                remove(request);
                cancelled++;
                if (receiver != null) {
                    msg(receiver, "tpa.cancelled-by", "player", player.getName());
                }
            }
            msg(player, cancelled == 0 ? "tpa.nothing-to-cancel" : "tpa.cancelled", "count", cancelled);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) != 1 || !(ctx.getCommandSender() instanceof Player player)) {
                return List.of();
            }
            List<String> names = new ArrayList<>();
            for (Request request : outgoing(player)) {
                Player receiver = Bukkit.getPlayer(request.receiver);
                if (receiver != null) {
                    names.add(receiver.getName());
                }
            }
            return filter(names, arg(ctx, 0));
        }
    }

    /** {@code /tpauto} — toggles accepting every request automatically. */
    private final class AutoCommand extends OcCommand {
        AutoCommand() {
            super("tpauto", "tpa");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player != null) {
                boolean on = plugin.getPlayerSettings().toggle(player, Setting.TPA_AUTO_ACCEPT);
                msg(player, on ? "tpa.auto-enabled" : "tpa.auto-disabled");
            }
        }
    }

    private List<String> senders(Player receiver, String prefix) {
        List<String> names = new ArrayList<>();
        for (Request request : incoming.getOrDefault(receiver.getUniqueId(), List.of())) {
            Player sender = Bukkit.getPlayer(request.sender);
            if (sender != null) {
                names.add(sender.getName());
            }
        }
        return Completions.filter(names, prefix);
    }

    /** Confirms sending a request ({@code pending == null}) or accepting one. */
    private final class ConfirmMenu extends Menu {
        private final Player other;
        private final Type type;
        private final Request pending;
        private final YamlConfiguration layout;

        ConfirmMenu(Player viewer, Player other, Type type, Request pending) {
            super(viewer, menuTitle(pending, type), 3);
            this.other = other;
            this.type = type;
            this.pending = pending;
            this.layout = plugin.getFiles().get("guis/tpa/tpagui.yml");
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            Object[] placeholders = {
                    "player", other.getName(),
                    "location", describe(other),
                    "ping", other.getPing(),
                    "region", plugin.getConf().string("region-name", "NA East")
            };
            ConfigurationSection cancel = layout.getConfigurationSection("cancel-button");
            set(Layouts.number(layout, "slots.cancel", 10), Items.from(cancel, placeholders).build(), Click.of(() -> {
                getPlayer().closeInventory();
                if (pending != null) {
                    deny(getPlayer(), pending);
                }
            }));
            ConfigurationSection location = layout.getConfigurationSection("location-button");
            if (location != null) {
                Material icon = Items.material(location.getString("materials." + StoredLocation.dimension(other.getWorld())), Material.BARRIER);
                set(Layouts.number(layout, "slots.location", 12), Items.of(icon)
                        .name(Messages.apply(Layouts.text(location, "name", ""), placeholders))
                        .lore(Items.apply(location.getStringList("lore"), placeholders)).build());
            }
            ConfigurationSection head = layout.getConfigurationSection("player-head-button");
            if (head != null) {
                set(Layouts.number(layout, "slots.player-head", 13), Items.head(other)
                        .name(Messages.apply(Layouts.text(head, "name", ""), placeholders))
                        .lore(Items.apply(head.getStringList("lore"), placeholders)).build());
            }
            set(Layouts.number(layout, "slots.ping", 14), Items.from(layout.getConfigurationSection("ping-button"), placeholders).build());
            ConfigurationSection confirm = layout.getConfigurationSection("confirm-button");
            Items confirmItem = Items.from(confirm, placeholders);
            if (pending != null && confirm != null) {
                confirmItem.lore(Items.apply(confirm.getStringList("lore-accept"), placeholders));
            }
            set(Layouts.number(layout, "slots.confirm", 16), confirmItem.build(), Click.of(() -> {
                getPlayer().closeInventory();
                if (!other.isOnline()) {
                    msg(getPlayer(), "tpa.request-expired");
                } else if (pending == null) {
                    send(getPlayer(), other, type);
                } else if (find(getPlayer(), other.getName()) == pending) {
                    accept(getPlayer(), pending);
                } else {
                    msg(getPlayer(), "tpa.request-expired");
                }
            }));
        }

        private void msg(Player player, String path, Object... placeholders) {
            plugin.getMessages().send(player, path, placeholders);
        }
    }

    private String menuTitle(Request pending, Type type) {
        YamlConfiguration layout = plugin.getFiles().get("guis/tpa/tpagui.yml");
        if (pending == null) {
            return Layouts.text(layout, "titles.confirm-request", "ᴄᴏɴꜰɪʀᴍ ʀᴇǫᴜᴇѕᴛ");
        }
        return type == Type.TPA
                ? Layouts.text(layout, "titles.accept-request", "ᴀᴄᴄᴇᴘᴛ ʀᴇǫᴜᴇѕᴛ")
                : Layouts.text(layout, "titles.accept-tpahere", "ᴀᴄᴄᴇᴘᴛ ᴛᴘᴀʜᴇʀᴇ ʀᴇǫᴜᴇѕᴛ");
    }

    private static String describe(Player player) {
        return switch (StoredLocation.dimension(player.getWorld())) {
            case "nether" -> "Nether";
            case "end" -> "The End";
            case "overworld" -> "Overworld";
            default -> player.getWorld().getName();
        };
    }
}
