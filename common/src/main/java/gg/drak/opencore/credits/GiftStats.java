package gg.drak.opencore.credits;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.util.Numbers;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * Gifts sent with {@code /gift}. Every gift is one row, so a sender's totals (all gifts,
 * per kind, per rank, tag or package) are counts over their rows. The counts of online senders
 * are cached for the {@code %opencore_gifts_*%} placeholders, which must not query the
 * database: {@code gifts_total}, {@code gifts_ranks}, {@code gifts_tags},
 * {@code gifts_packages}, {@code gifts_rank_<id>}, {@code gifts_tag_<id>} and
 * {@code gifts_package_<id>}.
 */
final class GiftStats implements PlayerLifecycle.PlayerData {
    enum Kind {
        RANK, TAG, PACKAGE;

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final OpenCore plugin = OpenCore.getInstance();
    /** Online senders' gift counts, keyed {@code <kind>:<item id>}. */
    private final Map<UUID, Map<String, Long>> sent = new ConcurrentHashMap<>();
    private String table;

    void enable() {
        Database db = plugin.getDatabase();
        table = db.table("credit_gifts");
        db.schema("CREATE TABLE IF NOT EXISTS " + table + " (" + db.autoIncrementKey("id") + ", "
                + "sender VARCHAR(36) NOT NULL, recipient VARCHAR(36) NOT NULL, kind VARCHAR(16) NOT NULL, "
                + "item_id VARCHAR(64) NOT NULL, price BIGINT NOT NULL DEFAULT 0, created BIGINT NOT NULL DEFAULT 0)");
        db.tryStatement("CREATE INDEX " + table + "_sender ON " + table + " (sender)");
        db.tryStatement("CREATE INDEX " + table + "_recipient ON " + table + " (recipient)");
        plugin.getLifecycle().register(this);
        plugin.getValues().addResolver(() -> List.of("gifts_total", "gifts_ranks", "gifts_tags", "gifts_packages"), this::placeholder);
        plugin.getStats().addMenuValue("gifts", player -> Numbers.grouped(counts(player.getUniqueId()).total()));
        plugin.getStats().addWipeListener(this::wipe);
    }

    @Override
    public void load(UUID uuid, String name) {
        sent.put(uuid, read(uuid));
    }

    @Override
    public void unload(Player player) {
        sent.remove(player.getUniqueId());
    }

    private Map<String, Long> read(UUID uuid) {
        Map<String, Long> counts = new ConcurrentHashMap<>();
        plugin.getDatabase().query("SELECT kind, item_id, COUNT(*) FROM " + table + " WHERE sender = ? GROUP BY kind, item_id",
                row -> counts.put(row.getString(1) + ":" + row.getString(2), row.getLong(3)), uuid);
        return counts;
    }

    void record(Player sender, Player recipient, Kind kind, String itemId, long price) {
        Map<String, Long> cached = sent.get(sender.getUniqueId());
        if (cached != null) {
            cached.merge(kind.key() + ":" + itemId, 1L, Long::sum);
        }
        UUID from = sender.getUniqueId();
        UUID to = recipient.getUniqueId();
        long now = System.currentTimeMillis();
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "INSERT INTO " + table + " (sender, recipient, kind, item_id, price, created) VALUES (?, ?, ?, ?, ?, ?)",
                from, to, kind.key(), itemId, price, now));
    }

    /** A sender's gift counts; offline players are read from the database, so call this off the main thread for them. */
    Counts counts(UUID uuid) {
        Map<String, Long> cached = sent.get(uuid);
        if (cached != null) {
            return new Counts(Map.copyOf(cached));
        }
        return new Counts(plugin.getDatabase().supply(() -> read(uuid)).join());
    }

    private void wipe(UUID uuid) {
        Map<String, Long> cached = sent.get(uuid);
        if (cached != null) {
            cached.clear();
        }
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE sender = ?", uuid));
    }

    private String placeholder(OfflinePlayer player, String name) {
        if (!name.startsWith("gifts_")) {
            return null;
        }
        Map<String, Long> cached = player == null ? null : sent.get(player.getUniqueId());
        Counts counts = new Counts(cached == null ? Map.of() : cached);
        String rest = name.substring("gifts_".length());
        long value;
        if (rest.equals("total")) {
            value = counts.total();
        } else if (rest.equals("ranks")) {
            value = counts.of(Kind.RANK);
        } else if (rest.equals("tags")) {
            value = counts.of(Kind.TAG);
        } else if (rest.equals("packages")) {
            value = counts.of(Kind.PACKAGE);
        } else if (rest.startsWith("rank_")) {
            value = counts.of(Kind.RANK, rest.substring("rank_".length()));
        } else if (rest.startsWith("tag_")) {
            value = counts.of(Kind.TAG, rest.substring("tag_".length()));
        } else if (rest.startsWith("package_")) {
            value = counts.of(Kind.PACKAGE, rest.substring("package_".length()));
        } else {
            return null;
        }
        return Numbers.grouped(value);
    }

    /** Gift counts keyed {@code <kind>:<item id>}. */
    record Counts(Map<String, Long> byItem) {
        long total() {
            return byItem.values().stream().mapToLong(Long::longValue).sum();
        }

        long of(Kind kind) {
            String prefix = kind.key() + ":";
            return byItem.entrySet().stream().filter(entry -> entry.getKey().startsWith(prefix))
                    .mapToLong(Map.Entry::getValue).sum();
        }

        /** Item ids match case-insensitively, since placeholder names arrive lower-cased. */
        long of(Kind kind, String itemId) {
            String key = kind.key() + ":" + itemId;
            return byItem.entrySet().stream().filter(entry -> entry.getKey().equalsIgnoreCase(key))
                    .mapToLong(Map.Entry::getValue).sum();
        }
    }
}
