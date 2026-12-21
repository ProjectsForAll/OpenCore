package gg.drak.opencore.stats;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.Durations;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /lastonline (-chat)} — the players who logged off most recently, newest first.
 * Players online on this server are left out. Without {@code -chat} it opens a paged menu
 * of heads; with it (and always from the console) it prints the top {@link #CHAT_SIZE} to
 * chat, filling slots nobody has taken yet with {@code last-online.empty}.
 */
final class LastOnlineCommand extends OcCommand {
    static final int CHAT_SIZE = 10;
    /** The most players the menu lists: ten full pages. */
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
        if (chat) {
            stats.getStore().supply(() -> stats.lastSeen(CHAT_SIZE, online)).thenAccept(seen -> sendChat(ctx, seen));
            return;
        }
        Player viewer = (Player) ctx.getCommandSender();
        stats.getStore().supply(() -> stats.lastSeen(MENU_SIZE, online))
                .thenAccept(seen -> new LastOnlineMenu(viewer, seen).open());
    }

    private void sendChat(CommandContext ctx, List<StatsModule.Seen> seen) {
        long now = System.currentTimeMillis();
        msg(ctx, "last-online.header");
        for (int i = 0; i < CHAT_SIZE; i++) {
            int position = i + 1;
            if (i < seen.size()) {
                StatsModule.Seen entry = seen.get(i);
                msg(ctx, "last-online.entry", "position", position, "player", name(entry),
                        "time", Durations.format(Math.max(0L, now - entry.lastSeen())));
            } else {
                msg(ctx, "last-online.empty", "position", position);
            }
        }
    }

    private static String name(StatsModule.Seen entry) {
        return entry.name() == null ? "?" : entry.name();
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? filter(List.of("-chat"), arg(ctx, 0)) : List.of();
    }

    private record Row(int position, StatsModule.Seen seen) {
    }

    private static final class LastOnlineMenu extends PagedMenu<Row> {
        private final List<Row> rows = new ArrayList<>();

        LastOnlineMenu(Player viewer, List<StatsModule.Seen> seen) {
            super(viewer, Lang.text("menus.last-online.title"), 6);
            for (int i = 0; i < seen.size(); i++) {
                rows.add(new Row(i + 1, seen.get(i)));
            }
        }

        @Override
        protected List<Row> entries() {
            return rows;
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            if (rows.isEmpty()) {
                set(22, Items.of(Material.BARRIER).name(Lang.text("menus.common.nobody-yet")).build());
            }
            fillEmpty(Items.blackPane());
        }

        @Override
        protected ItemStack render(Row row) {
            String name = name(row.seen());
            return Items.head(row.seen().uuid(), name)
                    .name(Lang.text("menus.last-online.entry.name", "position", row.position(), "player", name))
                    .lore(Lang.lines("menus.last-online.entry.lore", "time",
                            Durations.format(Math.max(0L, System.currentTimeMillis() - row.seen().lastSeen()))))
                    .build();
        }

        @Override
        protected void onClick(Row row, InventoryClickEvent event) {
        }
    }
}
