package gg.drak.opendonut.statsync;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.database.Database;
import host.plas.bou.scheduling.TaskManager;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import lombok.experimental.UtilityClass;

/**
 * Shared plumbing for syncing collections and progression with players' vanilla
 * statistics, the server's own record of their play.
 */
@UtilityClass
public class StatsSync {
    /**
     * What a sync did.
     *
     * @param synced  players whose figures were read and applied
     * @param missing players asked for who have no stats file
     * @param folder  whether the server's stats folder was found at all
     */
    public record Result(int synced, int missing, boolean folder) {
        public static Result of(int synced, int missing, boolean folder) {
            return new Result(synced, missing, folder);
        }
    }

    /**
     * Runs {@code sync} once per database, a few seconds after a startup with {@code wanted}
     * true (so the 2.x import has finished), and records {@code marker} in the migrations
     * table once it has read the stats folder. Players on a server that switched from 2.x's
     * vanilla-statistics mode have nothing saved until this runs, and boards rank only what
     * is saved.
     */
    public static void once(String marker, Supplier<Boolean> wanted, Supplier<CompletableFuture<Result>> sync) {
        OpenDonut plugin = OpenDonut.getInstance();
        Database db = plugin.getDatabase();
        String table = db.table("migrations");
        TaskManager.runTaskLater(() -> {
            if (!wanted.get()) {
                return;
            }
            db.supply(() -> {
                db.schema("CREATE TABLE IF NOT EXISTS " + table + " (id VARCHAR(64) NOT NULL PRIMARY KEY, applied BIGINT NOT NULL)");
                return db.queryOne("SELECT id FROM " + table + " WHERE id = ?", row -> row.getString(1), marker).isPresent();
            }).thenAccept(done -> {
                if (done) {
                    return;
                }
                TaskManager.runTask(() -> sync.get().thenAccept(result -> {
                    if (!result.folder()) {
                        // Left unmarked so the next start tries again once the folder is found.
                        plugin.logWarning(marker + ": no vanilla stats folder found in the main world; nothing synced");
                        return;
                    }
                    db.run(() -> db.update("INSERT INTO " + table + " (id, applied) VALUES (?, ?)", marker, System.currentTimeMillis()));
                    plugin.logInfo(marker + ": synced " + result.synced() + " players from vanilla statistics");
                }));
            });
        }, 100L);
    }
}
