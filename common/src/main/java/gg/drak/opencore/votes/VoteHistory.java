package gg.drak.opencore.votes;

import gg.drak.opencore.database.Database;
import java.util.ArrayList;
import java.util.List;

/**
 * Every vote received, oldest first, in the {@code vote_history} table.
 *
 * <p>The voters' names are also kept in memory, since placeholders are read on the main
 * thread and cannot wait for the database.
 */
final class VoteHistory {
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

    /**
     * Reads the votes stored since the last refresh, including those of other servers sharing
     * the database. Runs on the database thread.
     */
    void refresh() {
        long after;
        synchronized (voters) {
            after = lastId;
        }
        List<Vote> added = database.query("SELECT id, name, service FROM " + table + " WHERE id > ? ORDER BY id",
                row -> new Vote(row.getLong(1), row.getString(2).intern(), row.getString(3)), after);
        if (added.isEmpty()) {
            return;
        }
        Vote last = added.get(added.size() - 1);
        synchronized (voters) {
            added.forEach(vote -> voters.add(vote.name()));
            lastService = last.service();
            lastId = last.id();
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
