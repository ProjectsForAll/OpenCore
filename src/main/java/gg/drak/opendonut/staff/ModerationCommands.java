package gg.drak.opendonut.staff;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.util.StoredLocation;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** {@code /freeze}, {@code /sudo}, {@code /broadcast}, {@code /near}, {@code /findplayer}, {@code /kill}. */
final class ModerationCommands {
    private ModerationCommands() {
    }

    /** {@code /freeze <player>} */
    static final class Freeze extends StaffCommand {
        Freeze(DonutSMPCore plugin, StaffModule staff) {
            super(plugin, staff, "freeze");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.freeze-usage");
                return;
            }
            OfflinePlayer target = known(ctx, arg(ctx, 0)).orElse(null);
            if (target == null) {
                return;
            }
            boolean freeze = !staff.isFrozen(target.getUniqueId());
            staff.setFrozen(target.getUniqueId(), freeze);
            msg(ctx, freeze ? "staff.freeze-enabled-staff" : "staff.freeze-disabled-staff", "player", target.getName());
            Player online = target.getPlayer();
            if (online != null) {
                msg(online, freeze ? "staff.freeze-enabled-target" : "staff.freeze-disabled-target");
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /sudo <player> <command...>} or {@code /sudo <player> c:<message>} */
    static final class Sudo extends StaffCommand {
        Sudo(DonutSMPCore plugin, StaffModule staff) {
            super(plugin, staff, "sudo");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) < 2) {
                msg(ctx, "staff.sudo-usage");
                return;
            }
            Player target = online(ctx, arg(ctx, 0));
            if (target == null) {
                return;
            }
            String rest = joinFrom(ctx, 1).trim();
            if (rest.regionMatches(true, 0, "c:", 0, 2)) {
                String message = rest.substring(2).trim();
                target.chat(message);
                msg(ctx, "staff.sudo-chat", "player", target.getName(), "message", message);
                return;
            }
            String command = rest.startsWith("/") ? rest.substring(1) : rest;
            target.performCommand(command);
            msg(ctx, "staff.sudo-command", "player", target.getName(), "command", command);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /broadcast <message>} */
    static final class Broadcast extends OdCommand {
        Broadcast(DonutSMPCore plugin) {
            super(plugin, "broadcast");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.broadcast-usage");
                return;
            }
            Component line = Text.component(plugin.messages().raw("staff.broadcast-format", "message", joinFrom(ctx, 0)));
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (plugin.playerSettings().is(player, Setting.SERVER_MESSAGES)) {
                    player.sendMessage(line);
                }
            }
            Bukkit.getConsoleSender().sendMessage(line);
        }
    }

    /** {@code /near (distance)} */
    static final class Near extends StaffCommand {
        Near(DonutSMPCore plugin, StaffModule staff) {
            super(plugin, staff, "near");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            double radius = Math.min(10_000, Math.max(1, ctx.getDoubleArg(0).orElse(300.0)));
            Location origin = player.getLocation();
            List<Player> nearby = new ArrayList<>();
            for (Player other : player.getWorld().getPlayers()) {
                if (!other.equals(player) && player.canSee(other) && other.getLocation().distanceSquared(origin) <= radius * radius) {
                    nearby.add(other);
                }
            }
            nearby.sort(Comparator.comparingDouble(other -> other.getLocation().distanceSquared(origin)));
            if (nearby.isEmpty()) {
                msg(player, "staff.near-none", "radius", (int) radius);
                return;
            }
            msg(player, "staff.near-header", "radius", (int) radius, "count", nearby.size());
            for (Player other : nearby) {
                msg(player, "staff.near-entry", "player", other.getName(),
                        "distance", (int) Math.round(other.getLocation().distance(origin)));
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? filter(List.of("50", "100", "300", "500", "1000"), arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /findplayer <player>} — where a player is (or logged out), clickable for staff. */
    static final class FindPlayer extends OdCommand {
        FindPlayer(DonutSMPCore plugin) {
            super(plugin, "findplayer", "cmd:findplayer");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.findplayer-usage");
                return;
            }
            OfflinePlayer target = known(ctx, arg(ctx, 0)).orElse(null);
            if (target == null) {
                return;
            }
            TeleportCommands.locate(plugin, target, location -> {
                if (location == null) {
                    msg(ctx, "staff.offline-location-unavailable");
                    return;
                }
                String text = plugin.messages().raw(target.isOnline() ? "staff.findplayer-online" : "staff.findplayer-offline",
                        "player", target.getName(), "location", StoredLocation.describe(location));
                Component line = Text.component(text);
                if (ctx.getCommandSender().hasPermission("donutsmpcore.staff.tp")) {
                    line = line.clickEvent(ClickEvent.runCommand("/tp " + target.getName()));
                }
                ctx.getCommandSender().sendMessage(line);
            });
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /kill <player>} — asks for confirmation in a menu first. */
    static final class Kill extends OdCommand {
        Kill(DonutSMPCore plugin) {
            super(plugin, "kill", "cmd:kill");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.kill-usage");
                return;
            }
            Player target = online(ctx, arg(ctx, 0));
            if (target == null) {
                return;
            }
            if (!(ctx.getCommandSender() instanceof Player staff)) {
                target.setHealth(0);
                msg(ctx, "staff.killed", "player", target.getName());
                return;
            }
            new Menu(staff, "#FF5555ᴋɪʟʟ " + target.getName().toLowerCase(Locale.ROOT) + "?", 3) {
                @Override
                protected void draw() {
                    fillEmpty(Items.blackPane());
                    set(11, Items.of(Material.RED_STAINED_GLASS_PANE).name("#FF0000ᴄᴀɴᴄᴇʟ").build(), Click.of(() -> getPlayer().closeInventory()));
                    set(13, Items.head(target).name("#FFFFFF" + target.getName()).build());
                    set(15, Items.of(Material.LIME_STAINED_GLASS_PANE).name("#00FF00ᴄᴏɴꜰɪʀᴍ").build(), Click.of(() -> {
                        getPlayer().closeInventory();
                        if (target.isOnline()) {
                            target.setHealth(0);
                            plugin.messages().send(getPlayer(), "staff.killed", "player", target.getName());
                        }
                    }));
                }
            }.open();
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }
}
