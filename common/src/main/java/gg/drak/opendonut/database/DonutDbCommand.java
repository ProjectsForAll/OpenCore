package gg.drak.opendonut.database;

import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;

/**
 * {@code /donutdb migrate <sqlite|mysql> (overwrite)}: copies every OpenDonut table from the
 * database in use into the one described by the same {@code database} section of
 * {@code database-config.yml} with the other {@code type}, then sets that type in the file.
 *
 * <p>The copy runs on the main database's own thread, so writes queued before the command
 * land in the source first. Once every table is copied, the main database adopts the
 * target's connection pool on that same thread, so the server uses the new database right
 * away and writes queued during the copy follow it there.
 */
public final class DonutDbCommand extends OdCommand {
    private static final List<String> TYPES = List.of("sqlite", "mysql");
    private final AtomicBoolean running = new AtomicBoolean();

    public DonutDbCommand() {
        super("donutdb");
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (argCount(ctx) < 2 || !arg(ctx, 0).equalsIgnoreCase("migrate")) {
            msg(ctx, "database.usage");
            return;
        }
        String type = arg(ctx, 1).toLowerCase(Locale.ROOT);
        if (type.equals("mariadb")) {
            type = "mysql";
        }
        if (!TYPES.contains(type)) {
            msg(ctx, "database.usage");
            return;
        }
        boolean overwrite = argCount(ctx) >= 3 && arg(ctx, 2).equalsIgnoreCase("overwrite");
        Database source = plugin.getDatabase();
        String targetName = type.equals("mysql") ? "MySQL" : "SQLite";
        if (source.isMysql() == type.equals("mysql")) {
            msg(ctx, "database.already-using", "type", source.typeName());
            return;
        }
        if (!running.compareAndSet(false, true)) {
            msg(ctx, "database.already-running");
            return;
        }
        CommandSender sender = ctx.getCommandSender();
        String targetType = type;
        msg(sender, "database.started", "from", source.typeName(), "to", targetName);
        source.supply(() -> {
            try {
                migrate(sender, source, targetType, targetName, overwrite);
            } finally {
                running.set(false);
            }
            return null;
        });
    }

    private void migrate(CommandSender sender, Database source, String type, String targetName, boolean overwrite) {
        Database target;
        try {
            target = new Database(withType(plugin.getDatabaseConf().section("database"), type), "OpenDonut-Migration");
        } catch (Throwable throwable) {
            plugin.logWarning("Could not open the " + targetName + " database: " + throwable.getMessage());
            msg(sender, "database.not-configured", "new-type", targetName, "old-type", source.typeName());
            return;
        }
        try {
            if (!target.probe()) {
                msg(sender, "database.not-configured", "new-type", targetName, "old-type", source.typeName());
                return;
            }
            source.replaySchema(target);
            Set<String> targetTables = lower(target.prefixedTables());
            List<String> tables = source.prefixedTables();
            if (!overwrite) {
                for (String table : tables) {
                    if (targetTables.contains(table.toLowerCase(Locale.ROOT)) && target.hasRows(table)) {
                        msg(sender, "database.target-has-data", "to", targetName, "type", type);
                        return;
                    }
                }
            }
            long rows = 0;
            int copied = 0;
            List<String> skipped = new ArrayList<>();
            for (String table : tables) {
                if (!targetTables.contains(table.toLowerCase(Locale.ROOT))) {
                    skipped.add(table);
                    continue;
                }
                Set<String> targetColumns = lower(target.columns(table));
                List<String> columns = source.columns(table).stream()
                        .filter(column -> targetColumns.contains(column.toLowerCase(Locale.ROOT)))
                        .toList();
                if (columns.isEmpty()) {
                    skipped.add(table);
                    continue;
                }
                rows += source.copyTable(table, columns, target);
                copied++;
            }
            plugin.getDatabaseConf().setMainType(type);
            source.adopt(target);
            plugin.logInfo("Migrated " + rows + " rows in " + copied + " tables from " + source.typeName()
                    + " to " + targetName + "; now using " + targetName + " (database-config.yml set to " + type + ").");
            if (!skipped.isEmpty()) {
                plugin.logWarning("Not migrated (no matching table in " + targetName + "): " + String.join(", ", skipped));
                msg(sender, "database.skipped", "to", targetName, "tables", String.join(", ", skipped));
            }
            msg(sender, "database.done", "rows", rows, "tables", copied, "to", targetName);
        } catch (Throwable throwable) {
            plugin.logSevere("Database migration to " + targetName + " failed", throwable);
            msg(sender, "database.failed", "from", source.typeName(), "error", String.valueOf(throwable.getMessage()));
        } finally {
            // After an adopt this only stops the migration thread; the pool stays in use.
            target.shutdown();
        }
    }

    /** A copy of the {@code database} section with {@code type} replaced. */
    private static ConfigurationSection withType(ConfigurationSection section, String type) {
        MemoryConfiguration copy = new MemoryConfiguration();
        for (String key : section.getKeys(true)) {
            if (!section.isConfigurationSection(key)) {
                copy.set(key, section.get(key));
            }
        }
        copy.set("type", type);
        return copy;
    }

    private static Set<String> lower(List<String> names) {
        Set<String> out = new HashSet<>();
        for (String name : names) {
            out.add(name.toLowerCase(Locale.ROOT));
        }
        return out;
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return switch (argCount(ctx)) {
            case 1 -> filter(List.of("migrate"), arg(ctx, 0));
            case 2 -> filter(TYPES, arg(ctx, 1));
            case 3 -> filter(List.of("overwrite"), arg(ctx, 2));
            default -> List.of();
        };
    }
}
