package gg.drak.opendonut.profile;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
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

    private final DonutSMPCore plugin;
    private final LeaderboardsModule leaderboards;

    public ProfileModule(DonutSMPCore plugin, LeaderboardsModule leaderboards) {
        this.plugin = plugin;
        this.leaderboards = leaderboards;
    }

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
            plugin.messages().send(viewer, "general.no-permission");
            return null;
        }
        OfflinePlayer target = gg.drak.opendonut.util.Players.known(ctx.getStringArg(0)).orElse(null);
        if (target == null) {
            plugin.messages().send(viewer, "general.invalid-player");
        }
        return target;
    }

    // ---- /profile ----------------------------------------------------------------------

    private final class ProfileCommand extends OdCommand {
        ProfileCommand() {
            super(ProfileModule.this.plugin, "profile", "profile");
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
            plugin.database().supply(() -> plugin.homes().homes(target.getUniqueId()))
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
            super(viewer, "#00FC88ᴘʀᴏꜰɪʟᴇ » " + target.getName(), 4);
            this.target = target;
            this.homes = homes;
        }

        @Override
        protected void draw() {
            PlayerValues values = plugin.values();
            Player online = target.getPlayer();
            List<String> status = new ArrayList<>();
            status.add(online != null ? "#00FC88Online" : "#FF5555Offline #AAAAAA(last seen " + date(target.getLastSeen()) + ")");
            status.add("#AAAAAAFirst joined: &f" + date(target.getFirstPlayed()));
            set(4, Items.head(target).name("#00FC88" + target.getName()).lore(status).build());

            set(19, Items.of(Material.EMERALD).name("#00FC88ᴍᴏɴᴇʏ").lore("#FFFFFF" + values.money(target)).build());
            set(20, Items.of(Material.AMETHYST_SHARD).name("#A503FCѕʜᴀʀᴅѕ").lore("#FFFFFF" + values.shards(target)).build());
            set(21, Items.of(Material.DIAMOND_SWORD).name("#FF0000ᴋɪʟʟѕ").lore("#FFFFFF" + values.kills(target)).hideAttributes().build());
            set(22, Items.of(Material.SKELETON_SKULL).name("#FC7703ᴅᴇᴀᴛʜѕ").lore("#FFFFFF" + values.deaths(target)).build());
            set(23, Items.of(Material.CLOCK).name("#FFE600ᴘʟᴀʏᴛɪᴍᴇ").lore("#FFFFFF" + values.playtime(target)).build());

            Team team = plugin.teams().teamOf(target.getUniqueId());
            set(24, Items.of(Material.WHITE_BANNER).name("#00A6FFᴛᴇᴀᴍ")
                    .lore(team == null ? "#AAAAAANo team" : "#FFFFFF" + team.getRawDisplayName(),
                            team == null ? "" : "#AAAAAA" + team.getMemberCount() + " members")
                    .build(), team == null ? null : Click.of(() -> getPlayer().performCommand("team info " + team.getName())));

            boolean self = getPlayer().getUniqueId().equals(target.getUniqueId());
            boolean mayView = self || getPlayer().hasPermission(HOMES_OTHERS);
            List<String> homeLore = new ArrayList<>();
            homeLore.add("#FFFFFF" + homes.size() + " home(s)");
            if (mayView) {
                for (HomesModule.Home home : homes.values()) {
                    if (homeLore.size() > 8) {
                        homeLore.add("#AAAAAA...");
                        break;
                    }
                    homeLore.add("#AAAAAA" + home.label() + " &8- &7" + home.location().describe());
                }
            }
            set(25, Items.of(Material.RED_BED).name("#37A2FFʜᴏᴍᴇѕ").lore(homeLore).build(),
                    self ? Click.of(() -> getPlayer().performCommand("homes")) : null);
            fillEmpty(Items.blackPane());
        }
    }

    // ---- /playtime ---------------------------------------------------------------------

    private final class PlaytimeCommand extends OdCommand {
        PlaytimeCommand() {
            super(ProfileModule.this.plugin, "playtime", "playtime");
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
            plugin.database().supply(() -> plugin.stats().afkMillis(target))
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
            super(viewer, "#FFE600ᴘʟᴀʏᴛɪᴍᴇ » " + target.getName(), 3);
            this.target = target;
            this.afk = afk;
        }

        @Override
        protected void draw() {
            long total = PlayerValues.stat(target, Statistic.PLAY_ONE_MINUTE) * 50L;
            int rank = leaderboards == null ? -1 : leaderboards.rank(Board.PLAYTIME, target.getUniqueId());
            set(11, Items.head(target).name("#00FC88" + target.getName())
                    .lore("#AAAAAAFirst joined: &f" + date(target.getFirstPlayed())).build());
            set(13, Items.of(Material.CLOCK).name("#FFE600ᴘʟᴀʏᴛɪᴍᴇ")
                    .lore("#AAAAAATotal: &f" + Durations.format(total),
                            "#AAAAAAActive: &f" + Durations.format(Math.max(0, total - afk)),
                            "#AAAAAAAFK: &f" + Durations.format(afk))
                    .build());
            set(15, Items.of(Material.GOLD_INGOT).name("#FFD700ʀᴀɴᴋ")
                    .lore("#FFFFFF" + (rank > 0 ? "#" + rank : "Unranked"), "", "#AAAAAAClick for the top list").build(),
                    Click.of(() -> LeaderboardMenus.openBoard(plugin, leaderboards, getPlayer(), Board.PLAYTIME)));
            fillEmpty(Items.blackPane());
        }
    }

    private final class PlaytimeTopCommand extends OdCommand {
        PlaytimeTopCommand() {
            super(ProfileModule.this.plugin, "playtimetop", "playtime");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player viewer = player(ctx);
            if (viewer != null) {
                LeaderboardMenus.openBoard(plugin, leaderboards, viewer, Board.PLAYTIME);
            }
        }
    }
}
