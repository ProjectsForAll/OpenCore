package gg.drak.opencore.stats;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.Durations;
import gg.drak.opencore.util.Players;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /lastonline (-chat)} — the players online on this server, most playtime first, then
 * the players who logged off most recently, newest first. Online players the viewer cannot see
 * are left out. Without {@code -chat} it opens a paged menu of heads; with it (and always from
 * the console) it prints the top {@link #CHAT_SIZE} to chat, filling slots nobody has taken yet
 * with {@code last-online.empty}.
 */
final class LastOnlineCommand extends OcCommand {
    static final int CHAT_SIZE = 10;
    /** The most offline players the menu lists: ten full pages. */
    private static final int MENU_SIZE = 280;
    private final StatsModule stats = OpenCore.getInstance().getStats();

    LastOnlineCommand() {
        super("lastonline", "stats");
    }

    @Override
    protected void execute(CommandContext ctx) {
        boolean chat = !(ctx.getCommandSender() instanceof Player);
        for (int i = 0; i < argCount(ctx); i++) {
            if (arg(ctx, i).equalsIgnoreCase("-chat")) {
                chat = true;
            } else {
                msg(ctx, "last-online.usage");
                return;
            }
        }
        Set<UUID> online = Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).collect(Collectors.toSet());
        Player viewer = ctx.getCommandSender() instanceof Player player ? player : null;
        List<Row> current = onlineRows(viewer);
        if (chat) {
            stats.getStore().supply(() -> stats.lastSeen(CHAT_SIZE, online))
                    .thenAccept(seen -> sendChat(ctx, rows(current, seen)));
            return;
        }
        stats.getStore().supply(() -> stats.lastSeen(MENU_SIZE, online))
                .thenAccept(seen -> new LastOnlineMenu(viewer, rows(current, seen)).open());
    }

    /** The online players {@code viewer} can see (all of them for the console), most playtime first. */
    private List<Row> onlineRows(Player viewer) {
        return Bukkit.getOnlinePlayers().stream()
                .filter(player -> viewer == null || viewer.equals(player) || viewer.canSee(player))
                .map(player -> new Row(player.getUniqueId(), player.getName(), true,
                        plugin.getValues().figure(player, Statistic.PLAY_ONE_MINUTE, "playtime") * 50L))
                .sorted(Comparator.comparingLong(Row::millis).reversed())
                .toList();
    }

    private static List<Row> rows(List<Row> online, List<StatsModule.Seen> seen) {
        long now = System.currentTimeMillis();
        List<Row> rows = new ArrayList<>(online);
        for (StatsModule.Seen entry : seen) {
            String name = entry.name() == null ? Players.name(entry.uuid()) : entry.name();
            rows.add(new Row(entry.uuid(), name, false, Math.max(0L, now - entry.lastSeen())));
        }
        return rows;
    }

    private void sendChat(CommandContext ctx, List<Row> rows) {
        msg(ctx, "last-online.header");
        for (int i = 0; i < CHAT_SIZE; i++) {
            int position = i + 1;
            if (i < rows.size()) {
                Row row = rows.get(i);
                msg(ctx, row.online() ? "last-online.entry-online" : "last-online.entry",
                        "position", position, "player", row.name(), row.timeKey(), row.time());
            } else {
                msg(ctx, "last-online.empty", "position", position);
            }
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? filter(List.of("-chat"), arg(ctx, 0)) : List.of();
    }

    /** A listed player; {@code millis} is their playtime while online, else the time since they logged off. */
    private record Row(UUID uuid, String name, boolean online, long millis) {
        String timeKey() {
            return online ? "playtime" : "time";
        }

        String time() {
            return online ? Durations.formatShort(millis) : Durations.format(millis);
        }
    }

    private record Placed(int position, Row row) {
    }

    private static final class LastOnlineMenu extends PagedMenu<Placed> {
        private final List<Placed> placed = new ArrayList<>();

        LastOnlineMenu(Player viewer, List<Row> rows) {
            super(viewer, Lang.text("menus.last-online.title"), 6);
            for (int i = 0; i < rows.size(); i++) {
                placed.add(new Placed(i + 1, rows.get(i)));
            }
        }

        @Override
        protected List<Placed> entries() {
            return placed;
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            if (placed.isEmpty()) {
                set(22, Items.of(Material.BARRIER).name(Lang.text("menus.common.nobody-yet")).build());
            }
            fillEmpty(Items.blackPane());
        }

        @Override
        protected ItemStack render(Placed entry) {
            Row row = entry.row();
            return Items.head(row.uuid(), row.name())
                    .name(Lang.text("menus.last-online.entry.name", "position", entry.position(), "player", row.name()))
                    .lore(Lang.lines(row.online() ? "menus.last-online.entry.online-lore" : "menus.last-online.entry.lore",
                            row.timeKey(), row.time()))
                    .build();
        }

        @Override
        protected void onClick(Placed entry, InventoryClickEvent event) {
        }
    }
}
