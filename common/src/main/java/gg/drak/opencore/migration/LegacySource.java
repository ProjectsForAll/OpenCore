package gg.drak.opencore.migration;

import gg.drak.opencore.OpenCore;
import java.io.File;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Getter;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Read-only access to the data an OpenDonut 2.x install left behind: its config (moved into
 * {@code legacy-v2*}/ by {@link gg.drak.opencore.config.LegacyConfigs}), its SQL database,
 * and the data files next to them. Nothing here writes to the 2.x data.
 *
 * <p>2.x kept SQLite at {@code plugins/OpenDonut/database.db} (moved into {@code plugins/OpenCore/} with the rest of the folder) with unprefixed tables, or
 * used MySQL with the credentials under {@code database.mysql}. A
 * {@code database.db.migrated-*} file is a stale copy left when 2.x itself moved to MySQL,
 * so it is never read.
 */
final class LegacySource implements AutoCloseable {
    private final OpenCore plugin = OpenCore.getInstance();
    /** The 2.x {@code config.yml}, or an empty config when none survives. */
    @Getter
    private final YamlConfiguration config;
    /** Folder holding the moved 2.x YAML files, or the data folder when they were never moved. */
    @Getter
    private final File legacyFolder;
    @Getter
    private final String description;
    private final Connection connection;
    private final Map<String, Set<String>> columns = new HashMap<>();

    private LegacySource(YamlConfiguration config, File legacyFolder, String description, Connection connection) {
        this.config = config;
        this.legacyFolder = legacyFolder;
        this.description = description;
        this.connection = connection;
    }

    /**
     * Opens the 2.x database, or returns empty when there is none to migrate. Throws when a
     * 2.x database is configured but cannot be reached, so the caller retries next boot.
     */
    static Optional<LegacySource> open() throws SQLException {
        OpenCore plugin = OpenCore.getInstance();
        File dataFolder = plugin.getDataFolder();
        File legacyFolder = legacyFolder(dataFolder);
        File configFile = new File(legacyFolder, "config.yml");
        YamlConfiguration config = configFile.isFile() && !isV3(configFile)
                ? YamlConfiguration.loadConfiguration(configFile) : new YamlConfiguration();

        String type = config.getString("database.type", "sqlite").toLowerCase(Locale.ROOT);
        switch (type) {
            case "mysql", "mariadb" -> {
                if (!configFile.isFile()) {
                    return Optional.empty();
                }
                requireDriver("com.mysql.cj.jdbc.Driver");
                String host = config.getString("database.mysql.host", "localhost");
                int port = config.getInt("database.mysql.port", 3306);
                String database = config.getString("database.mysql.database", "donutsmp");
                boolean ssl = config.getBoolean("database.mysql.useSSL", false);
                String url = "jdbc:mysql://" + host + ":" + port + "/" + database
                        + "?useSSL=" + ssl + "&allowPublicKeyRetrieval=true&characterEncoding=utf8";
                Connection connection = DriverManager.getConnection(url,
                        config.getString("database.mysql.username", "root"),
                        config.getString("database.mysql.password", ""));
                connection.setReadOnly(true);
                return Optional.of(new LegacySource(config, legacyFolder, "MySQL " + host + ":" + port + "/" + database, connection));
            }
            case "mongodb" -> {
                plugin.logWarning("The OpenDonut 2.x install used MongoDB, which the 2.x data import cannot read. "
                        + "Its data was not imported.");
                return Optional.empty();
            }
            default -> {
                File file = new File(dataFolder, "database.db");
                if (!file.isFile()) {
                    return Optional.empty();
                }
                requireDriver("org.sqlite.JDBC");
                Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
                return Optional.of(new LegacySource(config, legacyFolder, "SQLite " + file.getName(), connection));
            }
        }
    }

    /** The newest {@code legacy-v2*} folder holding a 2.x config, else the data folder itself. */
    private static File legacyFolder(File dataFolder) {
        File[] moved = dataFolder.listFiles(file -> file.isDirectory() && file.getName().startsWith("legacy-v2")
                && new File(file, "config.yml").isFile());
        if (moved == null || moved.length == 0) {
            return dataFolder;
        }
        return Arrays.stream(moved).max(Comparator.comparingLong(File::lastModified)).orElse(dataFolder);
    }

    private static boolean isV3(File configFile) {
        return YamlConfiguration.loadConfiguration(configFile).contains("config-version");
    }

    private static void requireDriver(String driver) throws SQLException {
        try {
            Class.forName(driver);
        } catch (ClassNotFoundException exception) {
            throw new SQLException("JDBC driver " + driver + " is not on the server classpath", exception);
        }
    }

    /** A file from the 2.x install: first where the config was moved, then the data folder. */
    File file(String name) {
        File moved = new File(legacyFolder, name);
        return moved.exists() ? moved : new File(plugin.getDataFolder(), name);
    }

    boolean hasTable(String table) {
        return !columns(table).isEmpty();
    }

    boolean hasColumn(String table, String column) {
        return columns(table).contains(column.toLowerCase(Locale.ROOT));
    }

    /** Lower-case column names of {@code table}; empty when the table does not exist. */
    Set<String> columns(String table) {
        return columns.computeIfAbsent(table, name -> {
            Set<String> out = new HashSet<>();
            try {
                DatabaseMetaData meta = connection.getMetaData();
                try (ResultSet rows = meta.getColumns(connection.getCatalog(), null, name, null)) {
                    while (rows.next()) {
                        out.add(rows.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
                    }
                }
            } catch (SQLException exception) {
                plugin.logWarning("Could not read the columns of 2.x table " + name + ": " + exception.getMessage());
            }
            return out;
        });
    }

    long count(String table) throws SQLException {
        if (!hasTable(table)) {
            return 0;
        }
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM " + table);
             ResultSet rows = statement.executeQuery()) {
            return rows.next() ? rows.getLong(1) : 0;
        }
    }

    /** Streams every row of {@code sql} to {@code handler}. */
    void each(String sql, RowHandler handler, Object... params) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                statement.setObject(i + 1, params[i]);
            }
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    handler.handle(rows);
                }
            }
        }
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException exception) {
            plugin.logWarning("Could not close the 2.x database: " + exception.getMessage());
        }
    }

    @FunctionalInterface
    interface RowHandler {
        void handle(ResultSet row) throws Exception;
    }
}
