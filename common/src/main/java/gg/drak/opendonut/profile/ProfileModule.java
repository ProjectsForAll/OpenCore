package gg.drak.opendonut.profile;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.homes.HomesModule;
import gg.drak.opendonut.leaderboards.Board;
import gg.drak.opendonut.leaderboards.LeaderboardMenus;
import gg.drak.opendonut.leaderboards.LeaderboardsModule;
import gg.drak.opendonut.placeholders.PlayerValues;
import gg.drak.opendonut.teams.Team;
import gg.drak.opendonut.util.Durations;
import host.plas.bou.commands.CommandContext;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.TreeMap;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

/** {@code /profile (player)}, {@code /playtime (player)} and {@code /playtimetop}. */
public final class ProfileModule implements Module {
    private static final String HOMES_OTHERS = "donutsmpcore.profile.homes";

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final LeaderboardsModule leaderboards = OpenDonut.getInstance().getLeaderboards();

    @Override
    public void enable() {
        new ProfileCommand();
        new PlaytimeCommand();
        new PlaytimeTopCommand();
    }

    private static String date(long millis) {
        return millis <= 0 ? "?" : new SimpleDateFormat("yyyy-MM-dd").format(new Date(millis));
    }

    private OfflinePlayer target(OdCommand command, CommandContext ctx, Player viewer, String othersPermission) {
        if (ctx.getArgCount() == 0 || ctx.getStringArg(0).equalsIgnoreCase(viewer.getName())) {
            return viewer;
        }
        if (othersPermission != null && !viewer.hasPermission(othersPermission)) {
            plugin.getMessages().send(viewer, "general.no-permission");
            return null;
        }
        OfflinePlayer target = gg.drak.opendonut.util.Players.known(ctx.getStringArg(0)).orElse(null);
        if (target == null) {
            plugin.getMessages().send(viewer, "general.invalid-player");
        }
        return target;
    }

    // ---- /profile ----------------------------------------------------------------------

    private final class ProfileCommand extends OdCommand {
        ProfileCommand() {
            super("profile", "profile");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player viewer = player(ctx);
            if (viewer == null) {
                return;
            }
            OfflinePlayer target = target(this, ctx, viewer, null);
            if (target == null) {
                return;
            }
            plugin.getDatabase().supply(() -> plugin.getHomes().homes(target.getUniqueId()))
                    .thenAccept(homes -> new ProfileMenu(viewer, target, homes).open());
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    private final class ProfileMenu extends Menu {
        private final OfflinePlayer target;
        private final TreeMap<Integer, HomesModule.Home> homes;

        ProfileMenu(Player viewer, OfflinePlayer target, TreeMap<Integer, HomesModule.Home> homes) {
            super(viewer, Lang.text("menus.profile.title", "player", target.getName()), 4);
            this.target = target;
            this.homes = homes;
        }

        @Override
        protected void draw() {
            PlayerValues values = plugin.getValues();
            Player online = target.getPlayer();
            List<String> status = online != null
                    ? Lang.lines("menus.profile.head.online-lore", "first", date(target.getFirstPlayed()))
                    : Lang.lines("menus.profile.head.offline-lore", "last", date(target.getLastPlayed()), "first", date(target.getFirstPlayed()));
            set(4, Items.head(target).name(Lang.text("menus.profile.head.name", "player", target.getName())).lore(status).build());

            set(19, Items.of(Material.EMERALD).name(Lang.text("menus.profile.money.name"))
                    .lore(Lang.lines("menus.profile.money.lore", "value", values.money(target))).build());
            set(20, Items.of(Material.AMETHYST_SHARD).name(Lang.text("menus.profile.shards.name"))
                    .lore(Lang.lines("menus.profile.shards.lore", "value", values.shards(target))).build());
            set(21, Items.of(Material.DIAMOND_SWORD).name(Lang.text("menus.profile.kills.name"))
                    .lore(Lang.lines("menus.profile.kills.lore", "value", values.kills(target))).hideAttributes().build());
            set(22, Items.of(Material.SKELETON_SKULL).name(Lang.text("menus.profile.deaths.name"))
                    .lore(Lang.lines("menus.profile.deaths.lore", "value", values.deaths(target))).build());
            set(23, Items.of(Material.CLOCK).name(Lang.text("menus.profile.playtime.name"))
                    .lore(Lang.lines("menus.profile.playtime.lore", "value", values.playtime(target))).build());

            Team team = plugin.getTeams().teamOf(target.getUniqueId());
            set(24, Items.of(Material.WHITE_BANNER).name(Lang.text("menus.profile.team.name"))
                    .lore(team == null ? Lang.lines("menus.profile.team.none-lore")
                            : Lang.lines("menus.profile.team.lore", "team", team.getRawDisplayName(), "members", team.getMemberCount()))
                    .build(), team == null ? null : Click.of(() -> getPlayer().performCommand("team info " + team.getName())));

            boolean self = getPlayer().getUniqueId().equals(target.getUniqueId());
            boolean mayView = self || getPlayer().hasPermission(HOMES_OTHERS);
            List<String> homeLore = new ArrayList<>();
            homeLore.add(Lang.text("menus.profile.homes.count", "count", homes.size()));
            if (mayView) {
                for (HomesModule.Home home : homes.values()) {
                    if (homeLore.size() > 8) {
                        homeLore.add(Lang.text("menus.profile.homes.more"));
                        break;
                    }
                    homeLore.add(Lang.text("menus.profile.homes.home", "home", home.label(), "location", home.location().describe()));
                }
            }
            set(25, Items.of(Material.RED_BED).name(Lang.text("menus.profile.homes.name")).lore(homeLore).build(),
                    self ? Click.of(() -> getPlayer().performCommand("homes")) : null);
            fillEmpty(Items.blackPane());
        }
    }

    // ---- /playtime ---------------------------------------------------------------------

    private final class PlaytimeCommand extends OdCommand {
        PlaytimeCommand() {
            super("playtime", "playtime");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player viewer = player(ctx);
            if (viewer == null) {
                return;
            }
            OfflinePlayer target = target(this, ctx, viewer, "donutsmpcore.playtime.others");
            if (target == null) {
                return;
            }
            plugin.getDatabase().supply(() -> plugin.getStats().afkMillis(target))
                    .thenAccept(afk -> new PlaytimeMenu(viewer, target, afk).open());
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    private final class PlaytimeMenu extends Menu {
        private final OfflinePlayer target;
        private final long afk;

        PlaytimeMenu(Player viewer, OfflinePlayer target, long afk) {
            super(viewer, Lang.text("menus.playtime.title", "player", target.getName()), 3);
            this.target = target;
            this.afk = afk;
        }

        @Override
        protected void draw() {
            long total = PlayerValues.stat(target, Statistic.PLAY_ONE_MINUTE) * 50L;
            int rank = leaderboards == null ? -1 : leaderboards.rank(Board.PLAYTIME, target.getUniqueId());
            set(11, Items.head(target).name(Lang.text("menus.playtime.head.name", "player", target.getName()))
                    .lore(Lang.lines("menus.playtime.head.lore", "first", date(target.getFirstPlayed()))).build());
            set(13, Items.of(Material.CLOCK).name(Lang.text("menus.playtime.time.name"))
                    .lore(Lang.lines("menus.playtime.time.lore", "total", Durations.format(total),
                            "active", Durations.format(Math.max(0, total - afk)), "afk", Durations.format(afk)))
                    .build());
            set(15, Items.of(Material.GOLD_INGOT).name(Lang.text("menus.playtime.rank.name"))
                    .lore(Lang.lines("menus.playtime.rank.lore", "rank", rank > 0 ? Lang.text("menus.playtime.rank.ranked", "rank", rank)
                            : Lang.text("menus.playtime.rank.unranked"))).build(),
                    Click.of(() -> LeaderboardMenus.openBoard(getPlayer(), Board.PLAYTIME)));
            fillEmpty(Items.blackPane());
        }
    }

    private final class PlaytimeTopCommand extends OdCommand {
        PlaytimeTopCommand() {
            super("playtimetop", "playtime");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player viewer = player(ctx);
            if (viewer != null) {
                LeaderboardMenus.openBoard(viewer, Board.PLAYTIME);
            }
        }
    }
}
