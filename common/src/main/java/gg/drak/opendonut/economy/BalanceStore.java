package gg.drak.opendonut.economy;

import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.OpenDonut;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/**
 * One currency's balances (money, shards or credits).
 *
 * <p>Online players are served from memory and every change is written behind on the
 * database thread. Offline players are read and changed in the database directly; those
 * operations also run on the database thread, so they stay ordered with the writes of
 * players who just left and with the next login's load.
 */
public final class BalanceStore implements PlayerLifecycle.PlayerData {
    private final Database database = OpenDonut.getInstance().getDatabase();
    private final String table;
    private final double startingBalance;
    private final boolean whole;
    private final Map<UUID, Double> online = new ConcurrentHashMap<>();

    /**
     * @param whole round every amount to a whole number (shards and credits)
     */
    public BalanceStore(String tableName, double startingBalance, boolean whole) {
        this.table = database.table(tableName);
        this.startingBalance = startingBalance;
        this.whole = whole;
    }

    public void createTable() {
        database.schema("CREATE TABLE IF NOT EXISTS " + table + " ("
                + "uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "name VARCHAR(16), "
                + "balance DOUBLE NOT NULL DEFAULT 0)");
        database.tryStatement("CREATE INDEX " + table + "_balance ON " + table + " (balance)");
    }

    @Override
    public void load(UUID uuid, String name) {
        double balance = database.queryOne("SELECT balance FROM " + table + " WHERE uuid = ?",
                row -> row.getDouble(1), uuid).orElse(Double.NaN);
        if (Double.isNaN(balance)) {
            balance = startingBalance;
            database.update(database.upsert(table, new String[]{"uuid"}, new String[]{"name", "balance"}), uuid, name, balance);
        } else {
            database.update("UPDATE " + table + " SET name = ? WHERE uuid = ?", name, uuid);
        }
        online.put(uuid, balance);
    }

    @Override
    public void unload(Player player) {
        online.remove(player.getUniqueId());
    }

    public boolean isCached(UUID uuid) {
        return online.containsKey(uuid);
    }

    public double normalize(double amount) {
        return whole ? Math.floor(amount) : Math.round(amount * 100.0D) / 100.0D;
    }

    /** The balance; blocks on the database for a player who is not online. */
    public double get(UUID uuid) {
        Double cached = online.get(uuid);
        if (cached != null) {
            return cached;
        }
        return database.supply(() -> readOffline(uuid)).join();
    }

    public boolean has(UUID uuid, double amount) {
        return get(uuid) >= normalize(amount);
    }

    /** Adds {@code amount} (must be positive). */
    public boolean deposit(UUID uuid, double amount) {
        double value = normalize(amount);
        if (value <= 0) {
            return false;
        }
        synchronized (this) {
            Double cached = online.get(uuid);
            if (cached != null) {
                double next = cached + value;
                online.put(uuid, next);
                persist(uuid, next);
                return true;
            }
        }
        return database.supply(() -> {
            ensureRow(uuid);
            return database.update("UPDATE " + table + " SET balance = balance + ? WHERE uuid = ?", value, uuid) > 0;
        }).join();
    }

    /** Removes {@code amount} only if the balance covers it. */
    public boolean withdraw(UUID uuid, double amount) {
        double value = normalize(amount);
        if (value <= 0) {
            return false;
        }
        synchronized (this) {
            Double cached = online.get(uuid);
            if (cached != null) {
                if (cached < value) {
                    return false;
                }
                double next = cached - value;
                online.put(uuid, next);
                persist(uuid, next);
                return true;
            }
        }
        return database.supply(() -> database.update(
                "UPDATE " + table + " SET balance = balance - ? WHERE uuid = ? AND balance >= ?", value, uuid, value) > 0).join();
    }

    public void set(UUID uuid, double amount) {
        double value = Math.max(0, normalize(amount));
        synchronized (this) {
            if (online.containsKey(uuid)) {
                online.put(uuid, value);
                persist(uuid, value);
                return;
            }
        }
        database.supply(() -> {
            ensureRow(uuid);
            return database.update("UPDATE " + table + " SET balance = ? WHERE uuid = ?", value, uuid);
        }).join();
    }

    /** Moves {@code amount} between two players, all or nothing. */
    public boolean transfer(UUID from, UUID to, double amount) {
        if (from.equals(to) || !withdraw(from, amount)) {
            return false;
        }
        if (!deposit(to, amount)) {
            deposit(from, amount);
            return false;
        }
        return true;
    }

    /** Highest balances first; runs on the database thread after all queued writes. */
    public List<Entry> top(int limit, int offset) {
        return database.supply(() -> database.query(
                "SELECT uuid, name, balance FROM " + table + " WHERE balance > 0 ORDER BY balance DESC LIMIT ? OFFSET ?",
                row -> new Entry(UUID.fromString(row.getString(1)), row.getString(2), row.getDouble(3)),
                limit, offset)).join();
    }

    public void reset(UUID uuid) {
        set(uuid, startingBalance);
    }

    private double readOffline(UUID uuid) {
        return database.queryOne("SELECT balance FROM " + table + " WHERE uuid = ?", row -> row.getDouble(1), uuid)
                .orElse(startingBalance);
    }

    private void ensureRow(UUID uuid) {
        boolean exists = database.queryOne("SELECT 1 FROM " + table + " WHERE uuid = ?", row -> true, uuid).isPresent();
        if (!exists) {
            database.update("INSERT INTO " + table + " (uuid, balance) VALUES (?, ?)", uuid, startingBalance);
        }
    }

    private void persist(UUID uuid, double value) {
        database.run(() -> database.update("UPDATE " + table + " SET balance = ? WHERE uuid = ?", value, uuid));
    }

    public record Entry(UUID uuid, String name, double balance) {
    }
}
