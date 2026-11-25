package gg.drak.opendonut.database;

import gg.drak.opendonut.OpenDonut;
import host.plas.bou.BetterPlugin;
import host.plas.bou.sql.ConnectorSet;
import host.plas.bou.sql.DBOperator;
import host.plas.bou.sql.DatabaseType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.Getter;
import org.bukkit.configuration.ConfigurationSection;

/**
 * OpenDonut's SQL store, backed by a BOU {@link DBOperator} connection pool.
 *
 * <p>Every table is created with the configured prefix (default {@code od_}) via
 * {@link #table(String)}, so the recoded schema never collides with tables an older
 * OpenDonut build left in the same database.
 *
 * <p>Writes that do not need an answer go through {@link #run(SqlTask)}, which queues them
 * on a single background thread. One thread keeps writes in submission order, and it
 * matches SQLite's single-connection pool. Reads that feed a login or a menu call the
 * blocking methods directly from whatever async thread already owns that work.
 *
 * <p>The connection pool behind it can be replaced while the server runs ({@link #adopt}),
 * so every module keeps the same {@code Database} and its next statement goes to the new
 * pool. SQL is built per call from {@link #isMysql()}, so it follows the new dialect.
 */
public final class Database {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private volatile Operator operator;
    @Getter
    private volatile boolean mysql;
    /** Set once another database has taken over this one's pool, so shutting down leaves it open. */
    private volatile boolean adopted;
    private final String prefix;
    private volatile Thread databaseThread;
    private final ExecutorService executor;
    /**
     * Every schema statement run through {@link #schema} or {@link #tryStatement}, in order,
     * so {@link #replaySchema} can build the same tables in another database.
     */
    private final List<String> schemaLog = new CopyOnWriteArrayList<>();

    public Database(ConfigurationSection config) {
        this(config, "OpenDonut-Database");
    }

    /**
     * @param threadName the name of the thread that runs this database's queued work
     */
    public Database(ConfigurationSection config, String threadName) {
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, threadName);
            thread.setDaemon(true);
            databaseThread = thread;
            return thread;
        });
        String type = config.getString("type", "sqlite").toLowerCase(Locale.ROOT);
        this.mysql = type.equals("mysql") || type.equals("mariadb");
        this.prefix = config.getString("table-prefix", "od_");
        ConfigurationSection my = config.getConfigurationSection("mysql");
        ConnectorSet connectors = new ConnectorSet(
                mysql ? DatabaseType.MYSQL : DatabaseType.SQLITE,
                my == null ? "localhost" : my.getString("host", "localhost"),
                my == null ? 3306 : my.getInt("port", 3306),
                my == null ? "opendonut" : my.getString("database", "opendonut"),
                my == null ? "root" : my.getString("username", "root"),
                my == null ? "" : my.getString("password", ""),
                prefix,
                config.getString("sqlite-file", "opendonut.db"));
        this.operator = new Operator(connectors, plugin);
    }

    public boolean isUsable() {
        return operator.isPoolOpen();
    }

    public String table(String name) {
        return prefix + name;
    }

    /** Column definition for an auto-incrementing numeric primary key. */
    public String autoIncrementKey(String column) {
        return mysql
                ? column + " BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY"
                : column + " INTEGER PRIMARY KEY AUTOINCREMENT";
    }

    /**
     * An insert-or-update statement for {@code table} (already prefixed), keyed on
     * {@code keys}. Parameters bind in the order {@code keys} then {@code values}.
     */
    public String upsert(String table, String[] keys, String[] values) {
        List<String> columns = new ArrayList<>(List.of(keys));
        columns.addAll(List.of(values));
        String placeholders = String.join(", ", columns.stream().map(c -> "?").toList());
        StringBuilder sql = new StringBuilder("INSERT INTO ").append(table)
                .append(" (").append(String.join(", ", columns)).append(") VALUES (")
                .append(placeholders).append(")");
        if (values.length == 0) {
            sql.append(mysql ? " ON DUPLICATE KEY UPDATE " + keys[0] + " = " + keys[0] : " ON CONFLICT DO NOTHING");
            return sql.toString();
        }
        if (mysql) {
            sql.append(" ON DUPLICATE KEY UPDATE ");
            sql.append(String.join(", ", List.of(values).stream().map(v -> v + " = VALUES(" + v + ")").toList()));
        } else {
            sql.append(" ON CONFLICT(").append(String.join(", ", keys)).append(") DO UPDATE SET ");
            sql.append(String.join(", ", List.of(values).stream().map(v -> v + " = excluded." + v).toList()));
        }
        return sql.toString();
    }

    /** Runs schema statements (such as {@code CREATE TABLE IF NOT EXISTS}) immediately. */
    public void schema(String... statements) {
        for (String statement : statements) {
            schemaLog.add(statement);
            try (Connection connection = connection(); Statement stmt = connection.createStatement()) {
                stmt.execute(statement);
            } catch (SQLException exception) {
                plugin.logSevere("Schema statement failed: " + statement, exception);
            }
        }
    }

    /** Like {@link #schema(String...)} but silent on failure, for idempotent migrations. */
    public void tryStatement(String statement) {
        schemaLog.add(statement);
        try (Connection connection = connection(); Statement stmt = connection.createStatement()) {
            stmt.execute(statement);
        } catch (SQLException ignored) {
            // Expected when the change is already applied (for example a column that exists).
        }
    }

    /**
     * Renames table {@code from} to {@code to} (both unprefixed) when only {@code from} exists,
     * so a renamed feature keeps its data; does nothing once the rename has happened.
     */
    public void renameTable(String from, String to) {
        String source = table(from);
        String target = table(to);
        try (Connection connection = connection()) {
            if (!tableExists(connection, source) || tableExists(connection, target)) {
                return;
            }
            try (Statement stmt = connection.createStatement()) {
                stmt.execute("ALTER TABLE " + source + " RENAME TO " + target);
            }
            plugin.logInfo("Renamed table " + source + " to " + target + ".");
        } catch (SQLException exception) {
            plugin.logSevere("Could not rename table " + source + " to " + target, exception);
        }
    }

    /** Whether table {@code name} (unprefixed) exists. */
    public boolean hasTable(String name) {
        try (Connection connection = connection()) {
            return tableExists(connection, table(name));
        } catch (SQLException exception) {
            plugin.logSevere("Could not look up table " + table(name), exception);
            return false;
        }
    }

    private static boolean tableExists(Connection connection, String table) throws SQLException {
        try (ResultSet tables = connection.getMetaData().getTables(connection.getCatalog(), null, table, new String[]{"TABLE"})) {
            return tables.next();
        }
    }

    public int update(String sql, Object... params) {
        try (Connection connection = connection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            return statement.executeUpdate();
        } catch (SQLException exception) {
            throw new DataException(sql, exception);
        }
    }

    /** Inserts a row and returns its generated key, or {@code -1} when none was produced. */
    public long insert(String sql, Object... params) {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, params);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : -1L;
            }
        } catch (SQLException exception) {
            throw new DataException(sql, exception);
        }
    }

    public <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        try (Connection connection = connection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            try (ResultSet rows = statement.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rows.next()) {
                    out.add(mapper.map(rows));
                }
                return out;
            }
        } catch (SQLException exception) {
            throw new DataException(sql, exception);
        }
    }

    public <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... params) {
        List<T> rows = query(sql, mapper, params);
        return rows.isEmpty() ? Optional.empty() : Optional.ofNullable(rows.get(0));
    }

    /** One statement of a {@link #transaction(List)}. */
    public record Write(String sql, Object... params) {
    }

    /**
     * Runs {@code writes} on one connection and commits them together: either every
     * statement applies or, on a failure, none do and the failure is thrown.
     */
    public void transaction(List<Write> writes) {
        if (writes.isEmpty()) {
            return;
        }
        try (Connection connection = connection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            String current = null;
            try {
                for (Write write : writes) {
                    current = write.sql();
                    try (PreparedStatement statement = connection.prepareStatement(write.sql())) {
                        bind(statement, write.params());
                        statement.executeUpdate();
                    }
                }
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw new DataException(current, exception);
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException exception) {
            throw new DataException("transaction", exception);
        }
    }

    /** Whether a connection opens and answers a trivial query. */
    public boolean probe() {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute("SELECT 1");
            return true;
        } catch (SQLException exception) {
            return false;
        }
    }

    public String typeName() {
        return mysql ? "MySQL" : "SQLite";
    }

    private static final Pattern SQLITE_KEY = Pattern.compile("(\\w+) INTEGER PRIMARY KEY AUTOINCREMENT");
    private static final Pattern MYSQL_KEY = Pattern.compile("(\\w+) BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY");

    /**
     * Runs this database's schema statements against {@code target}, rewriting the
     * {@link #autoIncrementKey} columns into the target's dialect. Every statement is run
     * leniently: the log holds idempotent migrations that are expected to fail once applied.
     */
    public void replaySchema(Database target) {
        for (String statement : schemaLog) {
            // Both dialects are rewritten: after an adopt, the log holds statements written for the old pool.
            String translated = MYSQL_KEY.matcher(statement).replaceAll(m -> target.autoIncrementKey(m.group(1)));
            translated = SQLITE_KEY.matcher(translated).replaceAll(m -> target.autoIncrementKey(m.group(1)));
            target.tryStatement(translated);
        }
    }

    /**
     * Switches this database to {@code other}'s connection pool and dialect, then closes the
     * old pool after a short grace period so statements already running on it can finish.
     * {@code other} gives up its pool: its own shutdown then only stops its thread.
     *
     * <p>Call it on this database's thread, so queued writes land in the old pool first.
     */
    public void adopt(Database other) {
        Operator old = operator;
        operator = other.operator;
        mysql = other.mysql;
        other.adopted = true;
        other.executor.shutdown();
        CompletableFuture.runAsync(() -> DBOperator.threadedShutdown(old),
                CompletableFuture.delayedExecutor(10, TimeUnit.SECONDS));
    }

    /** Every table in this database that carries the configured prefix. */
    public List<String> prefixedTables() {
        List<String> out = new ArrayList<>();
        try (Connection connection = connection();
             ResultSet tables = connection.getMetaData().getTables(connection.getCatalog(), null, "%", new String[]{"TABLE"})) {
            while (tables.next()) {
                String name = tables.getString("TABLE_NAME");
                if (name != null && name.startsWith(prefix)) {
                    out.add(name);
                }
            }
        } catch (SQLException exception) {
            throw new DataException("list tables", exception);
        }
        return out;
    }

    /** The column names of {@code table} (already prefixed), in table order. */
    public List<String> columns(String table) {
        List<String> out = new ArrayList<>();
        try (Connection connection = connection();
             ResultSet columns = connection.getMetaData().getColumns(connection.getCatalog(), null, table, "%")) {
            while (columns.next()) {
                out.add(columns.getString("COLUMN_NAME"));
            }
        } catch (SQLException exception) {
            throw new DataException("list columns of " + table, exception);
        }
        return out;
    }

    /** Whether {@code table} (already prefixed) holds at least one row. */
    public boolean hasRows(String table) {
        return queryOne("SELECT 1 FROM " + table + " LIMIT 1", row -> Boolean.TRUE).isPresent();
    }

    /**
     * Copies every row of {@code table} (already prefixed) into the same table of
     * {@code target}, limited to {@code columns}, after emptying the target table. Runs as
     * one transaction on the target, so a failure leaves the target table as it was.
     *
     * @return the number of rows copied
     */
    public long copyTable(String table, List<String> columns, Database target) {
        String list = String.join(", ", columns);
        String insert = "INSERT INTO " + table + " (" + list + ") VALUES ("
                + String.join(", ", columns.stream().map(c -> "?").toList()) + ")";
        long copied = 0;
        try (Connection from = connection();
             Statement select = from.createStatement();
             Connection to = target.connection()) {
            boolean autoCommit = to.getAutoCommit();
            to.setAutoCommit(false);
            try (Statement clear = to.createStatement(); PreparedStatement batch = to.prepareStatement(insert)) {
                clear.executeUpdate("DELETE FROM " + table);
                select.setFetchSize(500);
                try (ResultSet rows = select.executeQuery("SELECT " + list + " FROM " + table)) {
                    int pending = 0;
                    while (rows.next()) {
                        for (int i = 1; i <= columns.size(); i++) {
                            batch.setObject(i, rows.getObject(i));
                        }
                        batch.addBatch();
                        copied++;
                        if (++pending == 500) {
                            batch.executeBatch();
                            pending = 0;
                        }
                    }
                    if (pending > 0) {
                        batch.executeBatch();
                    }
                }
                to.commit();
            } catch (SQLException exception) {
                to.rollback();
                throw exception;
            } finally {
                to.setAutoCommit(autoCommit);
            }
        } catch (SQLException exception) {
            throw new DataException("copy " + table, exception);
        }
        return copied;
    }

    /**
     * Copies the SQLite database to {@code target} with {@code VACUUM INTO}, a consistent
     * snapshot even while the pool holds the file open. Does nothing on MySQL.
     */
    public void snapshotTo(java.io.File target) {
        if (mysql) {
            return;
        }
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute("VACUUM INTO '" + target.getAbsolutePath().replace("'", "''") + "'");
        } catch (SQLException exception) {
            throw new DataException("VACUUM INTO", exception);
        }
    }

    /** Queues work on the database thread; failures are logged, never thrown. */
    public void run(SqlTask task) {
        executor.execute(() -> {
            try {
                task.run();
            } catch (Throwable throwable) {
                plugin.logSevere("Database task failed", throwable);
            }
        });
    }

    /**
     * Runs {@code task} on the database thread and completes with its result. Called from
     * the database thread itself, the task runs inline so a caller that joins the result
     * cannot wait on its own thread.
     */
    public <T> CompletableFuture<T> supply(Callable<T> task) {
        CompletableFuture<T> future = new CompletableFuture<>();
        if (Thread.currentThread() == databaseThread) {
            try {
                future.complete(task.call());
            } catch (Throwable throwable) {
                plugin.logSevere("Database task failed", throwable);
                future.completeExceptionally(throwable);
            }
            return future;
        }
        executor.execute(() -> {
            try {
                future.complete(task.call());
            } catch (Throwable throwable) {
                plugin.logSevere("Database task failed", throwable);
                future.completeExceptionally(throwable);
            }
        });
        return future;
    }

    /** Drains queued writes, then closes the pool. */
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                plugin.logWarning("Timed out waiting for queued database writes; some may be lost.");
                executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        if (!adopted) {
            DBOperator.threadedShutdown(operator);
        }
    }

    private Connection connection() throws SQLException {
        Connection connection = operator.getConnection();
        if (connection == null) {
            throw new SQLException("No database connection is available (check the database section of database-config.yml).");
        }
        return connection;
    }

    private static void bind(PreparedStatement statement, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            if (value instanceof UUID uuid) {
                statement.setString(i + 1, uuid.toString());
            } else if (value instanceof Boolean bool) {
                statement.setInt(i + 1, bool ? 1 : 0);
            } else if (value instanceof Enum<?> constant) {
                statement.setString(i + 1, constant.name());
            } else {
                statement.setObject(i + 1, value);
            }
        }
    }

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlTask {
        void run() throws Exception;
    }

    public static final class DataException extends RuntimeException {
        public DataException(String sql, SQLException cause) {
            super("SQL failed: " + sql + " (" + cause.getMessage() + ")", cause);
        }
    }

    /** Tables are created by each feature through {@link #schema(String...)}, not by BOU. */
    private static final class Operator extends DBOperator {
        private Operator(ConnectorSet connectors, BetterPlugin plugin) {
            super(connectors, plugin);
        }

        @Override
        public void ensureTables() {
        }

        @Override
        public void ensureDatabase() {
        }
    }
}
