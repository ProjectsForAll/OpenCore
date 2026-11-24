package gg.drak.opendonut.teams;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.util.Durations;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /team} — opens the team menu, or with a subcommand:
 * create, disband, invite, join, deny, leave, kick, promote, demote, transfer, rename,
 * sethome, delhome, home, pvp, chat, info, list.
 */
final class TeamCommand extends OdCommand {
    private static final List<String> SUBCOMMANDS = List.of("create", "disband", "invite", "join", "deny", "leave",
            "kick", "promote", "demote", "transfer", "rename", "sethome", "delhome", "home", "pvp", "chat", "info", "list");

    private final TeamModule teams = OpenDonut.getInstance().getTeams();

    TeamCommand() {
        super("team", "teams");
    }

    @Override
    protected void execute(CommandContext ctx) {
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (sub.equals("info")) {
            info(ctx);
            return;
        }
        if (sub.equals("list")) {
            list(ctx);
            return;
        }
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        Team team = teams.teamOf(player.getUniqueId());
        switch (sub) {
            case "" -> {
                if (team == null) {
                    msg(player, "teams.help");
                } else {
                    new TeamMenu(player, team).open();
                }
            }
            case "create" -> create(player, argCount(ctx) >= 2 ? arg(ctx, 1) : "");
            case "join", "accept" -> join(player, arg(ctx, 1));
            case "deny" -> deny(player, arg(ctx, 1));
            case "chat" -> {
                if (argCount(ctx) >= 2) {
                    teams.teamChat(player, joinFrom(ctx, 1));
                } else if (team == null) {
                    msg(player, "teams.not-in-team");
                } else {
                    msg(player, teams.toggleChatMode(player.getUniqueId()) ? "teams.chat-on" : "teams.chat-off");
                }
            }
            default -> {
                if (team == null) {
                    msg(player, "teams.not-in-team");
                    return;
                }
                member(ctx, player, team, sub);
            }
        }
    }

    /** Subcommands that need the sender to be in a team. */
    private void member(CommandContext ctx, Player player, Team team, String sub) {
        UUID self = player.getUniqueId();
        switch (sub) {
            case "disband" -> {
                if (!team.isLeader(self)) {
                    msg(player, "teams.not-leader");
                } else if (!arg(ctx, 1).equalsIgnoreCase("confirm")) {
                    msg(player, "teams.disband-confirm");
                } else {
                    notifyTeam(team, "teams.disbanded");
                    teams.disband(team);
                }
            }
            case "invite" -> invite(player, team, arg(ctx, 1));
            case "leave" -> {
                if (team.isLeader(self) && team.getMemberCount() > 1) {
                    msg(player, "teams.leader-leave");
                    return;
                }
                teams.removeMember(team, self);
                msg(player, "teams.left");
                notifyTeam(team, "teams.member-left", "player", player.getName());
            }
            case "kick" -> {
                UUID target = memberNamed(player, team, arg(ctx, 1));
                if (target == null) {
                    return;
                }
                if (!team.canKick(self) || !outranks(team, self, target)) {
                    msg(player, "teams.no-rank");
                    return;
                }
                teams.removeMember(team, target);
                notifyTeam(team, "teams.member-kicked", "player", team.memberName(target));
                Player kicked = Bukkit.getPlayer(target);
                if (kicked != null) {
                    msg(kicked, "teams.kicked");
                }
            }
            case "promote", "demote" -> {
                if (!team.isLeader(self)) {
                    msg(player, "teams.not-leader");
                    return;
                }
                UUID target = memberNamed(player, team, arg(ctx, 1));
                if (target == null || target.equals(self)) {
                    return;
                }
                Team.Role role = sub.equals("promote") ? Team.Role.MANAGER : Team.Role.MEMBER;
                teams.setRole(team, target, role);
                notifyTeam(team, "teams.role-changed", "player", team.memberName(target), "role", roleName(role));
            }
            case "transfer" -> {
                if (!team.isLeader(self)) {
                    msg(player, "teams.not-leader");
                    return;
                }
                UUID target = memberNamed(player, team, arg(ctx, 1));
                if (target == null || target.equals(self)) {
                    return;
                }
                teams.transfer(team, target);
                notifyTeam(team, "teams.transferred", "player", team.memberName(target));
            }
            case "rename" -> {
                if (!team.isLeader(self)) {
                    msg(player, "teams.not-leader");
                } else if (!teams.rename(team, joinFrom(ctx, 1))) {
                    msg(player, "teams.rename-same-name");
                } else {
                    msg(player, "teams.renamed", "name", team.getRawDisplayName());
                }
            }
            case "sethome" -> {
                if (!team.canSetHome(self)) {
                    msg(player, "teams.no-rank");
                    return;
                }
                teams.setHome(team, player.getLocation());
                msg(player, "homes.team-home-set");
            }
            case "delhome" -> {
                if (!team.canSetHome(self)) {
                    msg(player, "teams.no-rank");
                    return;
                }
                teams.setHome(team, null);
                msg(player, "homes.team-home-deleted");
            }
            case "home" -> home(player, team);
            case "pvp" -> {
                if (!team.canTogglePvP(self)) {
                    msg(player, "teams.no-rank");
                    return;
                }
                teams.setPvp(team, !team.isPvpEnabled());
                notifyTeam(team, team.isPvpEnabled() ? "teams.pvp-on" : "teams.pvp-off");
            }
            default -> msg(player, "teams.help");
        }
    }

    static void home(Player player, Team team) {
        OpenDonut plugin = OpenDonut.getInstance();
        if (!team.hasTeamHome()) {
            plugin.getMessages().send(player, "teams.no-home");
            return;
        }
        Location home = team.getTeamHome();
        if (home == null) {
            plugin.getMessages().send(player, "homes.world-not-loaded");
            return;
        }
        plugin.getTeleports().teleport(player, team::getTeamHome, "teleport.teleported-team-home");
    }

    private void create(Player player, String name) {
        if (name.isBlank()) {
            msg(player, "teams.usage-create");
            return;
        }
        switch (teams.create(player, name)) {
            case OK -> msg(player, "teams.created", "name", name);
            case IN_TEAM -> msg(player, "teams.already-in-team");
            case NAME_TAKEN -> msg(player, "teams.name-taken");
            default -> msg(player, "teams.bad-name",
                    "min", plugin.getConf().integer("teams.name-min-length", 3),
                    "max", plugin.getConf().integer("teams.name-max-length", 16));
        }
    }

    private void invite(Player player, Team team, String name) {
        if (!team.canInvite(player.getUniqueId())) {
            msg(player, "teams.no-rank");
            return;
        }
        Player target = Bukkit.getPlayerExact(name);
        if (target == null) {
            msg(player, "general.invalid-player");
            return;
        }
        if (teams.teamOf(target.getUniqueId()) != null) {
            msg(player, "teams.target-in-team", "player", target.getName());
            return;
        }
        if (!plugin.getPlayerSettings().is(target, Setting.TEAM_INVITES)) {
            msg(player, "teams.invites-disabled", "player", target.getName());
            return;
        }
        if (team.getMemberCount() >= teams.maxMembers()) {
            msg(player, "teams.full");
            return;
        }
        teams.invite(team, target.getUniqueId());
        msg(player, "teams.invited", "player", target.getName());
        msg(target, "teams.invite-received", "player", player.getName(), "team", team.getRawDisplayName(),
                "time", Durations.format(plugin.getConf().integer("teams.invite-timeout-seconds", 120) * 1000L));
        Text.send(target, Text.component(plugin.getMessages().raw("teams.invite-click", "team", team.getName()))
                .clickEvent(ClickEvent.runCommand("/team join " + team.getName())));
    }

    private void join(Player player, String name) {
        List<Team> invited = teams.invitesFor(player.getUniqueId());
        Team team = name.isBlank() ? (invited.size() == 1 ? invited.get(0) : null) : teams.byName(name);
        if (team == null) {
            msg(player, invited.isEmpty() ? "teams.no-invites" : "teams.usage-join");
            return;
        }
        switch (teams.join(player, team)) {
            case OK -> {
                msg(player, "teams.joined", "name", team.getRawDisplayName());
                notifyTeam(team, "teams.member-joined", "player", player.getName());
            }
            case IN_TEAM -> msg(player, "teams.already-in-team");
            case FULL -> msg(player, "teams.full");
            default -> msg(player, "teams.no-invites");
        }
    }

    private void deny(Player player, String name) {
        Team team = teams.byName(name);
        if (team == null || !teams.invitesFor(player.getUniqueId()).contains(team)) {
            msg(player, "teams.no-invites");
            return;
        }
        teams.deny(player.getUniqueId(), team);
        msg(player, "teams.invite-denied", "name", team.getRawDisplayName());
    }

    private void info(CommandContext ctx) {
        Team team;
        if (argCount(ctx) >= 2) {
            team = teams.byName(arg(ctx, 1));
            if (team == null) {
                OfflinePlayer owner = gg.drak.opendonut.util.Players.known(arg(ctx, 1)).orElse(null);
                team = owner == null ? null : teams.teamOf(owner.getUniqueId());
            }
        } else {
            team = ctx.getCommandSender() instanceof Player player ? teams.teamOf(player.getUniqueId()) : null;
        }
        if (team == null) {
            msg(ctx, "teams.unknown");
            return;
        }
        Team found = team;
        List<String> names = new ArrayList<>();
        for (UUID uuid : found.membersByRole().keySet()) {
            names.add(Lang.either(Bukkit.getPlayer(uuid) != null, "menus.team.info-member-online", "menus.team.info-member-offline",
                    "player", found.memberName(uuid)));
        }
        msg(ctx, "teams.info", "name", found.getRawDisplayName(), "leader", found.memberName(found.getLeader()),
                "count", found.getMemberCount(), "max", teams.maxMembers(),
                "pvp", Lang.either(found.isPvpEnabled(), "menus.team.pvp-on", "menus.team.pvp-off"),
                "members", String.join(Lang.text("menus.team.info-member-separator"), names));
    }

    private void list(CommandContext ctx) {
        List<Team> all = teams.all();
        int page = Math.max(1, ctx.getIntArg(1).orElse(1));
        int per = 10;
        msg(ctx, "teams.list-header", "page", page, "pages", Math.max(1, (all.size() + per - 1) / per));
        for (int i = (page - 1) * per; i < Math.min(all.size(), page * per); i++) {
            Team team = all.get(i);
            msg(ctx, "teams.list-entry", "name", team.getRawDisplayName(), "count", team.getMemberCount());
        }
    }

    private UUID memberNamed(Player player, Team team, String name) {
        for (UUID uuid : team.getMembers()) {
            if (team.memberName(uuid).equalsIgnoreCase(name)) {
                return uuid;
            }
        }
        msg(player, "teams.not-a-member", "player", name);
        return null;
    }

    private static boolean outranks(Team team, UUID actor, UUID target) {
        return team.role(actor).ordinal() < team.role(target).ordinal();
    }

    private String roleName(Team.Role role) {
        return plugin.getMessages().raw("teams.role-" + role.name().toLowerCase(Locale.ROOT));
    }

    private void notifyTeam(Team team, String path, Object... placeholders) {
        for (UUID member : team.getMembers()) {
            Player online = Bukkit.getPlayer(member);
            if (online != null) {
                msg(online, path, placeholders);
            }
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return filter(SUBCOMMANDS, arg(ctx, 0));
        }
        if (argCount(ctx) != 2 || !(ctx.getCommandSender() instanceof Player player)) {
            return List.of();
        }
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        Team team = teams.teamOf(player.getUniqueId());
        return switch (sub) {
            case "invite" -> onlineNames(arg(ctx, 1));
            case "join", "deny" -> filter(teams.invitesFor(player.getUniqueId()).stream().map(Team::getName).toList(), arg(ctx, 1));
            case "kick", "promote", "demote", "transfer" -> team == null ? List.of()
                    : filter(team.getMembers().stream().map(team::memberName).toList(), arg(ctx, 1));
            case "info" -> filter(teams.all().stream().map(Team::getName).toList(), arg(ctx, 1));
            case "disband" -> filter(List.of("confirm"), arg(ctx, 1));
            default -> List.of();
        };
    }
}
