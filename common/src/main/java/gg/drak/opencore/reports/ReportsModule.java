package gg.drak.opencore.reports;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.Durations;
import gg.drak.opencore.util.StoredLocation;
import gg.drak.opencore.util.Text;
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
    /** Report without waiting out the cooldown. */
    private static final String BYPASS_COOLDOWN = "opencore.reports.bypass-cooldown";
    /** Get told about each new report. */
    private static final String NOTIFY = "opencore.reports.notify";

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    private final List<Report> open = new java.util.concurrent.CopyOnWriteArrayList<>();
    private String table;

    record Report(long id, UUID reporter, String reporterName, UUID target, String targetName, String reason,
                  StoredLocation location, long created) {
    }

    @Override
    public void enable() {
        table = plugin.getDatabase().table("reports");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table + " (" + plugin.getDatabase().autoIncrementKey("id") + ", "
                + "reporter VARCHAR(36) NOT NULL, reporter_name VARCHAR(16), target VARCHAR(36) NOT NULL, "
                + "target_name VARCHAR(16), reason TEXT NOT NULL, location VARCHAR(255), created BIGINT NOT NULL, "
                + "closed_by VARCHAR(16), closed_at BIGINT)");
        reloadStoredData();
        new ReportCommand();
        new SeeReportsCommand();
    }

    @Override
    public void reloadStoredData() {
        open.clear();
        plugin.getDatabase().query("SELECT id, reporter, reporter_name, target, target_name, reason, location, created FROM "
                + table + " WHERE closed_at IS NULL ORDER BY created", row -> open.add(new Report(row.getLong(1),
                UUID.fromString(row.getString(2)), row.getString(3), UUID.fromString(row.getString(4)), row.getString(5),
                row.getString(6), StoredLocation.parse(row.getString(7)), row.getLong(8))));
    }

    private void closeReport(Report report, String staff) {
        open.remove(report);
        long now = System.currentTimeMillis();
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "UPDATE " + table + " SET closed_by = ?, closed_at = ? WHERE id = ?", staff, now, report.id()));
    }

    /** {@code /reports <player> <reason>} */
    private final class ReportCommand extends OcCommand {
        ReportCommand() {
            super("reports", "reports");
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
            if (wait > 0 && !PermissionHelper.has(reporter, BYPASS_COOLDOWN)) {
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
            cooldowns.put(reporter.getUniqueId(), now + plugin.getConf().integer("reports.cooldown-seconds", 60) * 1000L);
            plugin.getDatabase().supply(() -> plugin.getDatabase().insert("INSERT INTO " + table
                            + " (reporter, reporter_name, target, target_name, reason, location, created) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    reporter.getUniqueId(), reporter.getName(), target.getUniqueId(), target.getName(), reason,
                    location == null ? null : location.serialize(), now)).thenAccept(id -> {
                open.add(new Report(id, reporter.getUniqueId(), reporter.getName(), target.getUniqueId(), target.getName(),
                        reason, location, now));
                Component alert = Text.splice(plugin.getMessages().raw("reports.alert", "reporter", reporter.getName(),
                        "player", target.getName()), "%reason%", Component.text(reason))
                        .clickEvent(ClickEvent.runCommand("/seereports"));
                for (Player staff : Bukkit.getOnlinePlayers()) {
                    if (PermissionHelper.has(staff, NOTIFY)) {
                        Text.send(staff, alert);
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
    private final class SeeReportsCommand extends OcCommand {
        SeeReportsCommand() {
            super("seereports", "reports");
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
            super(player, Lang.text("menus.reports.title"), 6);
        }

        @Override
        protected List<Report> entries() {
            return new ArrayList<>(open);
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.of(org.bukkit.Material.BOOK).name(Lang.text("menus.reports.summary.name", "count", open.size()))
                    .lore(Lang.lines("menus.reports.summary.lore")).build());
        }

        @Override
        protected ItemStack render(Report report) {
            boolean online = Bukkit.getPlayer(report.target()) != null;
            return Items.head(report.target(), report.targetName())
                    .name(Lang.either(online, "menus.reports.report.name-online", "menus.reports.report.name-offline",
                            "player", report.targetName()))
                    .lore(Lang.lines("menus.reports.report.lore", "reason", report.reason(), "reporter", report.reporterName(),
                            "age", Durations.formatShort(System.currentTimeMillis() - report.created()),
                            "location", report.location() == null ? "" : Lang.text("menus.reports.report.location",
                                    "location", report.location().describe())))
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
                plugin.getMessages().send(staff, "reports.closed", "player", report.targetName());
                refresh();
            } else {
                Player target = Bukkit.getPlayer(report.target());
                Location destination = target != null ? target.getLocation()
                        : report.location() == null ? null : report.location().toLocation();
                if (destination == null) {
                    plugin.getMessages().send(staff, "staff.offline-location-unavailable");
                    return;
                }
                staff.closeInventory();
                Compat.teleportAsync(staff, destination);
            }
        }
    }
}
