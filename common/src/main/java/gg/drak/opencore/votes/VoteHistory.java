package gg.drak.opencore.votes;

import gg.drak.opencore.database.Database;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Every vote received, oldest first, in the {@code vote_history} table.
 *
 * <p>The voters' names are also kept in memory, since placeholders are read on the main
 * thread and cannot wait for the database.
 *
 * <p>Votes staff add by hand count towards the player's total but are never shown as the
 * latest voter or voting site, since nobody voted.
 */
final class VoteHistory {
    /** The service of votes added by staff. Real service names never contain a {@code #}. */
    private static final String ADMIN_SERVICE = "#admin";

    private final Database database;
    private final String table;
    /** Voters by vote, oldest first. Guarded by itself, as are the two fields below. */
    private final List<String> voters = new ArrayList<>();
    private String lastService = "";
    private long lastId;

    VoteHistory(Database database, int serviceLength) {
        this.database = database;
        this.table = database.table("vote_history");
        database.schema("CREATE TABLE IF NOT EXISTS " + table + " (" + database.autoIncrementKey("id") + ", "
                + "name VARCHAR(32) NOT NULL, "
                + "service VARCHAR(" + serviceLength + ") NOT NULL, "
                + "voted_at BIGINT NOT NULL)");
    }

    /** Adds a vote to the table and to memory. Runs on the database thread. */
    void add(String name, String service, long votedAt) {
        database.update("INSERT INTO " + table + " (name, service, voted_at) VALUES (?, ?, ?)", name, service, votedAt);
        refresh();
    }

    /** The number of votes {@code name} has, in any letter case. Runs on the database thread. */
    long count(String name) {
        return database.queryOne("SELECT COUNT(*) FROM " + table + " WHERE LOWER(name) = ?",
                row -> row.getLong(1), key(name)).orElse(0L);
    }

    /** Gives {@code name} {@code amount} votes on behalf of staff. Runs on the database thread. */
    void addByStaff(String name, int amount, long votedAt) {
        Database.Write insert = new Database.Write(
                "INSERT INTO " + table + " (name, service, voted_at) VALUES (?, ?, ?)", name, ADMIN_SERVICE, votedAt);
        database.transaction(Collections.nCopies(amount, insert));
    }

    /** Erases the latest {@code amount} votes of {@code name}, or all when there are fewer. Runs on the database thread. */
    void remove(String name, long amount) {
        if (amount < 1) {
            return;
        }
        Optional<Long> oldestRemoved = database.queryOne("SELECT id FROM " + table
                + " WHERE LOWER(name) = ? ORDER BY id DESC LIMIT 1 OFFSET ?", row -> row.getLong(1), key(name), amount - 1);
        if (oldestRemoved.isEmpty()) {
            wipe(name);
            return;
        }
        database.update("DELETE FROM " + table + " WHERE LOWER(name) = ? AND id >= ?", key(name), oldestRemoved.get());
        refresh();
    }

    /** Erases every vote of {@code name} and returns how many there were. Runs on the database thread. */
    int wipe(String name) {
        int removed = database.update("DELETE FROM " + table + " WHERE LOWER(name) = ?", key(name));
        refresh();
        return removed;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    /**
     * Brings memory up to date with the table, including changes made by other servers sharing
     * the database. Runs on the database thread.
     */
    void refresh() {
        readNew();
        long stored = database.queryOne("SELECT COUNT(*) FROM " + table + " WHERE service <> ?",
                row -> row.getLong(1), ADMIN_SERVICE).orElse(0L);
        synchronized (voters) {
            if (stored == voters.size()) {
                return;
            }
        }
        // New votes are already in memory, so a different count means votes were erased.
        List<Vote> all = read(0L);
        synchronized (voters) {
            voters.clear();
            lastService = "";
            lastId = 0L;
            append(all);
        }
    }

    /** Reads the votes stored since the last refresh. */
    private void readNew() {
        long after;
        synchronized (voters) {
            after = lastId;
        }
        List<Vote> added = read(after);
        synchronized (voters) {
            append(added);
        }
    }

    /** The votes players cast with an id above {@code after}, oldest first. */
    private List<Vote> read(long after) {
        return database.query("SELECT id, name, service FROM " + table + " WHERE id > ? AND service <> ? ORDER BY id",
                row -> new Vote(row.getLong(1), row.getString(2).intern(), row.getString(3)), after, ADMIN_SERVICE);
    }

    /** Adds {@code votes} to memory. The caller holds the lock on {@link #voters}. */
    private void append(List<Vote> votes) {
        for (Vote vote : votes) {
            voters.add(vote.name());
            lastService = vote.service();
            lastId = vote.id();
        }
    }

    /** The voter of the {@code ago}-th latest vote, as {@link #ago(List, String)} counts it. */
    String voter(String ago) {
        synchronized (voters) {
            return ago(voters, ago);
        }
    }

    /** The service of the latest vote, or an empty string before the first one. */
    String lastService() {
        synchronized (voters) {
            return lastService;
        }
    }

    /**
     * The {@code ago}-th entry from the end of {@code voters}: 1 is the latest. Numbers past
     * either end give the nearest entry, and an empty list gives an empty string.
     *
     * @return null when {@code ago} is not a whole number
     */
    static String ago(List<String> voters, String ago) {
        if (!ago.matches("[0-9]+")) {
            return null;
        }
        if (voters.isEmpty()) {
            return "";
        }
        int size = voters.size();
        int position;
        try {
            position = Math.max(1, Math.min(size, Integer.parseInt(ago)));
        } catch (NumberFormatException tooLarge) {
            position = size;
        }
        return voters.get(size - position);
    }

    private record Vote(long id, String name, String service) {
    }
}
