package gg.drak.opendonut.reports;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.util.Durations;
import gg.drak.opendonut.util.StoredLocation;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Player reports: {@code /reports <player> <reason>} files one and alerts online staff;
 * {@code /seereports} lists open reports for staff to teleport to, inspect, or close.
 */
public final class ReportsModule implements Module {
    private static final String STAFF = "donutsmpcore.seereports";

    private final DonutSMPCore plugin;
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    private final List<Report> open = new java.util.concurrent.CopyOnWriteArrayList<>();
    private String table;

    public ReportsModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    record Report(long id, UUID reporter, String reporterName, UUID target, String targetName, String reason,
                  StoredLocation location, long created) {
    }

    @Override
    public void enable() {
        table = plugin.database().table("reports");
        plugin.database().schema("CREATE TABLE IF NOT EXISTS " + table + " (" + plugin.database().autoIncrementKey("id") + ", "
                + "reporter VARCHAR(36) NOT NULL, reporter_name VARCHAR(16), target VARCHAR(36) NOT NULL, "
                + "target_name VARCHAR(16), reason TEXT NOT NULL, location VARCHAR(255), created BIGINT NOT NULL, "
                + "closed_by VARCHAR(16), closed_at BIGINT)");
        plugin.database().query("SELECT id, reporter, reporter_name, target, target_name, reason, location, created FROM "
                + table + " WHERE closed_at IS NULL ORDER BY created", row -> open.add(new Report(row.getLong(1),
                UUID.fromString(row.getString(2)), row.getString(3), UUID.fromString(row.getString(4)), row.getString(5),
                row.getString(6), StoredLocation.parse(row.getString(7)), row.getLong(8))));
        new ReportCommand();
        new SeeReportsCommand();
    }

    private void closeReport(Report report, String staff) {
        open.remove(report);
        long now = System.currentTimeMillis();
        plugin.database().run(() -> plugin.database().update(
                "UPDATE " + table + " SET closed_by = ?, closed_at = ? WHERE id = ?", staff, now, report.id()));
    }

    /** {@code /reports <player> <reason>} */
    private final class ReportCommand extends OdCommand {
        ReportCommand() {
            super(ReportsModule.this.plugin, "reports", "reports");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player reporter = player(ctx);
            if (reporter == null) {
                return;
            }
            if (argCount(ctx) < 2) {
                msg(reporter, "reports.usage");
                return;
            }
            long wait = cooldowns.getOrDefault(reporter.getUniqueId(), 0L) - System.currentTimeMillis();
            if (wait > 0 && !reporter.hasPermission(STAFF)) {
                msg(reporter, "reports.cooldown", "time", Durations.format(wait));
                return;
            }
            OfflinePlayer target = known(ctx, arg(ctx, 0)).orElse(null);
            if (target == null) {
                return;
            }
            if (target.getUniqueId().equals(reporter.getUniqueId())) {
                msg(reporter, "reports.self");
                return;
            }
            String reason = joinFrom(ctx, 1);
            Player onlineTarget = target.getPlayer();
            StoredLocation location = onlineTarget == null ? null : StoredLocation.of(onlineTarget.getLocation());
            long now = System.currentTimeMillis();
            cooldowns.put(reporter.getUniqueId(), now + plugin.conf().integer("reports.cooldown-seconds", 60) * 1000L);
            plugin.database().supply(() -> plugin.database().insert("INSERT INTO " + table
                            + " (reporter, reporter_name, target, target_name, reason, location, created) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    reporter.getUniqueId(), reporter.getName(), target.getUniqueId(), target.getName(), reason,
                    location == null ? null : location.serialize(), now)).thenAccept(id -> {
                open.add(new Report(id, reporter.getUniqueId(), reporter.getName(), target.getUniqueId(), target.getName(),
                        reason, location, now));
                Component alert = Text.splice(plugin.messages().raw("reports.alert", "reporter", reporter.getName(),
                        "player", target.getName()), "%reason%", Component.text(reason))
                        .clickEvent(ClickEvent.runCommand("/seereports"));
                for (Player staff : Bukkit.getOnlinePlayers()) {
                    if (staff.hasPermission(STAFF)) {
                        staff.sendMessage(alert);
                    }
                }
            });
            msg(reporter, "reports.sent", "player", target.getName());
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /seereports} */
    private final class SeeReportsCommand extends OdCommand {
        SeeReportsCommand() {
            super(ReportsModule.this.plugin, "seereports", "reports");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player staff = player(ctx);
            if (staff != null) {
                new ReportsMenu(staff).open();
            }
        }
    }

    private final class ReportsMenu extends PagedMenu<Report> {
        ReportsMenu(Player player) {
            super(player, "#FF5555ʀᴇᴘᴏʀᴛѕ", 6);
        }

        @Override
        protected List<Report> entries() {
            return new ArrayList<>(open);
        }

        @Override
        protected int[] contentSlots() {
            return allButBottom(6);
        }

        @Override
        protected void drawChrome() {
            for (int slot = 45; slot < 54; slot++) {
                set(slot, Items.blackPane());
            }
            set(49, Items.of(org.bukkit.Material.BOOK).name("#FF5555" + open.size() + " open report(s)")
                    .lore("#AAAAAALeft-click: teleport to player", "#AAAAAAShift-click: /invsee", "#AAAAAARight-click: close").build());
        }

        @Override
        protected ItemStack render(Report report) {
            boolean online = Bukkit.getPlayer(report.target()) != null;
            return Items.head(report.target(), report.targetName())
                    .name("#FF5555" + report.targetName() + (online ? " #00FC88(online)" : " #AAAAAA(offline)"))
                    .lore("#AAAAAAReason: &f" + report.reason(),
                            "#AAAAAABy: &f" + report.reporterName(),
                            "#AAAAAA" + Durations.formatShort(System.currentTimeMillis() - report.created()) + " ago",
                            report.location() == null ? "" : "#AAAAAAAt: &f" + report.location().describe())
                    .build();
        }

        @Override
        protected void onClick(Report report, InventoryClickEvent event) {
            Player staff = getPlayer();
            if (event.isShiftClick()) {
                staff.closeInventory();
                staff.performCommand("invsee " + report.targetName());
            } else if (event.isRightClick()) {
                closeReport(report, staff.getName());
                plugin.messages().send(staff, "reports.closed", "player", report.targetName());
                refresh();
            } else {
                Player target = Bukkit.getPlayer(report.target());
                Location destination = target != null ? target.getLocation()
                        : report.location() == null ? null : report.location().toLocation();
                if (destination == null) {
                    plugin.messages().send(staff, "staff.offline-location-unavailable");
                    return;
                }
                staff.closeInventory();
                staff.teleportAsync(destination);
            }
        }
    }
}
