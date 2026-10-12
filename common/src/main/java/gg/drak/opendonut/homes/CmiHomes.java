package gg.drak.opendonut.homes;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.util.StoredLocation;
import java.io.File;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

/**
 * Reads homes from a legacy CMI SQLite database ({@code cmi-homes.database-path}) and copies
 * them into OpenDonut homes. Shared by {@code /cmihomes} and {@code /donuthomes import cmi}.
 */
final class CmiHomes {
    private CmiHomes() {
    }

    record CmiHome(String name, StoredLocation location) {
    }

    record CmiPlayer(UUID uuid, String name, List<CmiHome> homes) {
    }

    /** How many CMI players were read and how many homes were copied from them. */
    record ImportResult(int players, int homes) {
    }

    static File databaseFile() {
        OpenDonut plugin = OpenDonut.getInstance();
        return new File(plugin.getServer().getWorldContainer(),
                plugin.getConf().string("cmi-homes.database-path", "plugins/CMI/cmi.sqlite.db"));
    }

    /**
     * Copies CMI homes into OpenDonut, skipping names a player already uses. With {@code uuid}
     * and {@code name} both null, every CMI user is imported. Runs on the database thread.
     */
    static ImportResult importHomes(File file, UUID uuid, String name) throws SQLException {
        HomesModule homes = OpenDonut.getInstance().getHomes();
        List<CmiPlayer> players = read(file, uuid, name);
        int count = 0;
        for (CmiPlayer cmi : players) {
            if (cmi.uuid() == null) {
                continue;
            }
            for (CmiHome home : cmi.homes()) {
                homes.importHome(cmi.uuid(), home.name(), home.location());
                count++;
            }
        }
        return new ImportResult(players.size(), count);
    }

    /**
     * Reads CMI users. With {@code uuid} and {@code name} both null, every user is read.
     * Runs on the database thread.
     */
    static List<CmiPlayer> read(File file, UUID uuid, String name) throws SQLException {
        List<CmiPlayer> out = new ArrayList<>();
        try (Connection connection = open(file)) {
            String table = table(connection);
            if (table == null) {
                return out;
            }
            String where = uuid != null ? " WHERE player_uuid = ? OR player_uuid = ?"
                    : name != null ? " WHERE LOWER(username) = LOWER(?)" : "";
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT player_uuid, username, Homes FROM " + table + where)) {
                if (uuid != null) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, uuid.toString().replace("-", ""));
                } else if (name != null) {
                    statement.setString(1, name);
                }
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        out.add(new CmiPlayer(parseUuid(rows.getString(1)), rows.getString(2), parseHomes(rows.getString(3))));
                    }
                }
            }
        }
        return out;
    }

    private static Connection open(File file) throws SQLException {
        try {
            Driver driver = (Driver) Class.forName("org.sqlite.JDBC").getDeclaredConstructor().newInstance();
            return driver.connect("jdbc:sqlite:" + file.getAbsolutePath(), new Properties());
        } catch (ReflectiveOperationException exception) {
            throw new SQLException("The SQLite driver is not available", exception);
        }
    }

    private static String table(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('CMI_users', 'users')");
             ResultSet rows = statement.executeQuery()) {
            String found = null;
            while (rows.next()) {
                found = rows.getString(1);
                if ("CMI_users".equalsIgnoreCase(found)) {
                    return found;
                }
            }
            return found;
        }
    }

    private static UUID parseUuid(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim();
        if (value.length() == 32) {
            value = value.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * CMI stores homes either as JSON ({@code {"name":["world:x:y:z:pitch:yaw", ...]}}) or
     * in the older {@code name%%world:x:y:z:pitch:yaw;...} form.
     */
    static List<CmiHome> parseHomes(String raw) {
        List<CmiHome> homes = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return homes;
        }
        String text = raw.trim();
        if (text.startsWith("{")) {
            int index = 0;
            while ((index = text.indexOf('"', index)) >= 0) {
                int nameEnd = text.indexOf('"', index + 1);
                int arrayStart = nameEnd < 0 ? -1 : text.indexOf('[', nameEnd);
                int arrayEnd = arrayStart < 0 ? -1 : text.indexOf(']', arrayStart);
                if (arrayEnd < 0) {
                    break;
                }
                String name = text.substring(index + 1, nameEnd);
                String body = text.substring(arrayStart + 1, arrayEnd);
                int q1 = body.indexOf('"');
                int q2 = q1 < 0 ? -1 : body.indexOf('"', q1 + 1);
                if (q2 > q1) {
                    StoredLocation location = parseLocation(body.substring(q1 + 1, q2));
                    if (location != null) {
                        homes.add(new CmiHome(name, location));
                    }
                }
                index = arrayEnd + 1;
            }
            return homes;
        }
        for (String entry : text.split(";")) {
            int separator = entry.indexOf("%%");
            if (separator > 0) {
                StoredLocation location = parseLocation(entry.substring(separator + 2));
                if (location != null) {
                    homes.add(new CmiHome(entry.substring(0, separator), location));
                }
            }
        }
        return homes;
    }

    private static StoredLocation parseLocation(String text) {
        String[] parts = text.split(":");
        if (parts.length < 4) {
            return null;
        }
        try {
            float pitch = parts.length > 4 ? Float.parseFloat(parts[4]) : 0F;
            float yaw = parts.length > 5 ? Float.parseFloat(parts[5]) : 0F;
            return new StoredLocation(parts[0], Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
                    Double.parseDouble(parts[3]), yaw, pitch);
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
