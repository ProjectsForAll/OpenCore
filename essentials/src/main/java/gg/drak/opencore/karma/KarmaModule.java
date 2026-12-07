package gg.drak.opencore.karma;

import gg.drak.opencore.util.Numbers;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.currency.CurrencyCommand;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.util.Text;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;

/**
 * Chat karma. When a player joins, the first other player to say "welcome" (a new player)
 * or "wb" (a returning one) within {@code karma.join-window-seconds} earns karma; when a
 * player dies, the first other player to say "gg" within {@code karma.death-window-seconds}
 * does. Players with auto welcome-back or auto GG switched on ({@code /wb}, {@code /gg})
 * may be picked to say it for them, which claims the award the same way.
 *
 * <p>A returning player can only be welcomed back once per
 * {@code karma.welcome-back-cooldown-seconds}, so rejoining over and over farms nothing.
 *
 * <p>Other plugins keep auto GG out of their game worlds with {@link #vetoAutoGg}.
 */
public final class KarmaModule implements Module, PlayerLifecycle.PlayerData, Listener {
    public static final String ADMIN_PERMISSION = "opencore.karma.admin";

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, Row> cache = new ConcurrentHashMap<>();
    private final Map<UUID, Long> welcomeBackCooldown = new ConcurrentHashMap<>();
    /** Guarded by itself; only touched on the main thread in practice, but chat claims arrive from async. */
    private final List<Pending> pending = new ArrayList<>();
    /** Auto GG vetoes by plugin name, from {@link #vetoAutoGg}. */
    private final Map<String, Veto> vetoes = new ConcurrentHashMap<>();
    private String table;
    private Pattern welcomeBackPattern;
    private Pattern welcomePattern;
    private Pattern ggPattern;

    @Override
    public void enable() {
        table = plugin.getDatabase().table("karma");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "name VARCHAR(16), karma BIGINT NOT NULL DEFAULT 0, auto_wb INT NOT NULL DEFAULT 1, "
                + "auto_gg INT NOT NULL DEFAULT 1)");
        plugin.getDatabase().tryStatement("CREATE INDEX " + table + "_karma ON " + table + " (karma)");
        reload();
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
        new KarmaToggleCommand(Mode.WELCOME_BACK);
        new KarmaToggleCommand(Mode.GG);
        new CurrencyCommand("karma", "karma", new KarmaAccount(), "karma", ADMIN_PERMISSION);
        plugin.getValues().addResolver(() -> List.of("karma"), (player, key) -> key.equals("karma") ? formatted(player) : null);
        plugin.getStats().addMenuValue("karma", this::formatted);
        plugin.getStaff().addWipePart(Material.NETHER_STAR, "karma", player -> wipe(player.getUniqueId()));
    }

    /** The player's karma, digit-grouped. */
    public String formatted(OfflinePlayer player) {
        return player == null ? "0" : Numbers.grouped(karma(player.getUniqueId()));
    }

    @Override
    public void reload() {
        welcomeBackPattern = pattern("karma.patterns.welcome-back",
                "(?i)^\\s*(w+e*l*c*o*m*e*\\s*b+a+c+k+|wb|weba|w\\.?b\\.?)[!?.]*\\s*$");
        welcomePattern = pattern("karma.patterns.welcome", "(?i)^\\s*(welcome|welc|welome|welcom)[!?.]*\\s*$");
        ggPattern = pattern("karma.patterns.gg", "(?i)^\\s*g+\\s*g+[!?.]*\\s*$");
    }

    private Pattern pattern(String path, String fallback) {
        String regex = plugin.getConf().string(path, fallback);
        try {
            return Pattern.compile(regex);
        } catch (PatternSyntaxException exception) {
            plugin.logWarning("Invalid karma regex at " + path + " (" + exception.getDescription() + "); using the default.");
            return Pattern.compile(fallback);
        }
    }

    // ---- player data ---------------------------------------------------------------------

    @Override
    public void load(UUID uuid, String name) {
        Row row = plugin.getDatabase().queryOne("SELECT karma, auto_wb, auto_gg FROM " + table + " WHERE uuid = ?",
                result -> new Row(result.getLong(1), result.getInt(2) != 0, result.getInt(3) != 0), uuid)
                .orElseGet(() -> new Row(0L, true, true));
        cache.put(uuid, row);
    }

    @Override
    public void joined(Player player) {
        // A plugin reload re-runs this for everyone online; only a fresh login opens a welcome.
        if (!plugin.getConf().feature("karma") || player.getTicksLived() > 200) {
            return;
        }
        boolean firstJoin = !player.hasPlayedBefore();
        long now = System.currentTimeMillis();
        if (!firstJoin && welcomeBackCooldown.getOrDefault(player.getUniqueId(), 0L) > now) {
            return;
        }
        Kind kind = firstJoin ? Kind.WELCOME : Kind.WELCOME_BACK;
        Pending entry = new Pending(kind, player.getUniqueId(), now + seconds("karma.join-window-seconds", 60));
        add(entry);
        scheduleAuto(entry, Mode.WELCOME_BACK, firstJoin ? "welcome!" : "wb", 10L + ThreadLocalRandom.current().nextLong(30L));
    }

    @Override
    public void unload(Player player) {
        cache.remove(player.getUniqueId());
    }

    // ---- karma ---------------------------------------------------------------------------

    /** A player's karma; offline players are read from the database. */
    public long karma(UUID uuid) {
        Row row = cache.get(uuid);
        if (row != null) {
            return row.getKarma();
        }
        return plugin.getDatabase().supply(() -> plugin.getDatabase().queryOne(
                "SELECT karma FROM " + table + " WHERE uuid = ?", result -> result.getLong(1), uuid).orElse(0L)).join();
    }

    /** Adds (or with a negative amount, removes) karma; the total never drops below zero. */
    public void add(UUID uuid, long amount) {
        if (amount == 0) {
            return;
        }
        Row row = cache.get(uuid);
        if (row != null) {
            row.setKarma(Math.max(0L, row.getKarma() + amount));
        }
        Database db = plugin.getDatabase();
        if (amount < 0) {
            // A player without a row has no karma to lose.
            String sql = "UPDATE " + table + " SET karma = CASE WHEN karma + ? < 0 THEN 0 ELSE karma + ? END WHERE uuid = ?";
            db.run(() -> db.update(sql, amount, amount, uuid));
            return;
        }
        String name = name(uuid);
        String sql = "INSERT INTO " + table + " (uuid, name, karma) VALUES (?, ?, ?) " + (db.isMysql()
                ? "ON DUPLICATE KEY UPDATE karma = karma + VALUES(karma), name = VALUES(name)"
                : "ON CONFLICT(uuid) DO UPDATE SET karma = karma + excluded.karma, name = excluded.name");
        db.run(() -> db.update(sql, uuid, name, amount));
    }

    /** Sets a player's karma outright; negative amounts become zero. */
    public void set(UUID uuid, long amount) {
        long karma = Math.max(0L, amount);
        Row row = cache.get(uuid);
        if (row != null) {
            row.setKarma(karma);
        }
        String name = name(uuid);
        Database db = plugin.getDatabase();
        db.run(() -> db.update(db.upsert(table, new String[]{"uuid"}, new String[]{"name", "karma"}), uuid, name, karma));
    }

    /** Karma as {@code /karma} edits it, in whole points. */
    private final class KarmaAccount implements CurrencyCommand.Account {
        @Override
        public double get(UUID uuid) {
            return karma(uuid);
        }

        @Override
        public boolean deposit(UUID uuid, double amount) {
            add(uuid, (long) amount);
            return true;
        }

        @Override
        public boolean withdraw(UUID uuid, double amount) {
            if (karma(uuid) < amount) {
                return false;
            }
            add(uuid, -(long) amount);
            return true;
        }

        @Override
        public void set(UUID uuid, double amount) {
            KarmaModule.this.set(uuid, (long) amount);
        }

        @Override
        public String format(double amount) {
            return Numbers.grouped((long) amount);
        }
    }

    public boolean isAuto(UUID uuid, Mode mode) {
        Row row = cache.get(uuid);
        if (row != null) {
            return mode == Mode.WELCOME_BACK ? row.isAutoWb() : row.isAutoGg();
        }
        String column = mode.getColumn();
        return plugin.getDatabase().supply(() -> plugin.getDatabase().queryOne(
                "SELECT " + column + " FROM " + table + " WHERE uuid = ?", result -> result.getInt(1) != 0, uuid).orElse(true)).join();
    }

    public void setAuto(UUID uuid, Mode mode, boolean enabled) {
        Row row = cache.get(uuid);
        if (row != null) {
            if (mode == Mode.WELCOME_BACK) {
                row.setAutoWb(enabled);
            } else {
                row.setAutoGg(enabled);
            }
        }
        String name = name(uuid);
        Database db = plugin.getDatabase();
        db.run(() -> db.update(db.upsert(table, new String[]{"uuid"}, new String[]{"name", mode.getColumn()}), uuid, name, enabled));
    }

    /** Resets a player's karma and toggles (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        cache.computeIfPresent(uuid, (key, row) -> new Row(0L, true, true));
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
    }

    // ---- awards --------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.getConf().feature("karma")) {
            return;
        }
        Player victim = event.getEntity();
        Pending entry = new Pending(Kind.GG, victim.getUniqueId(),
                System.currentTimeMillis() + seconds("karma.death-window-seconds", 60));
        add(entry);
        if (!vetoed(victim, true)) {
            scheduleAuto(entry, Mode.GG, "gg", 5L + ThreadLocalRandom.current().nextLong(20L));
        }
    }

    /**
     * Lets another plugin keep auto GG out of places where it does not fit, such as minigame
     * worlds. {@code noGgFor} is asked when a player dies: true means nobody says GG for them
     * automatically. {@code noGgFrom} is asked of each player who could be picked to say it:
     * true leaves them out. Saying "gg" by hand still earns karma either way.
     *
     * <p>One pair per plugin; registering again replaces it, and it is dropped when that plugin
     * disables. The signature uses only JDK and Bukkit types, so a plugin can call it by
     * reflection without compiling against OpenCore. Both are called on the main thread.
     */
    public void vetoAutoGg(Plugin owner, Predicate<Player> noGgFor, Predicate<Player> noGgFrom) {
        vetoes.put(owner.getName(), new Veto(owner, noGgFor, noGgFrom));
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        vetoes.remove(event.getPlugin().getName());
    }

    /** Whether a plugin's veto applies to {@code player}, as the one who died or as a speaker. */
    private boolean vetoed(Player player, boolean died) {
        for (Veto veto : vetoes.values()) {
            Predicate<Player> test = died ? veto.getNoGgFor() : veto.getNoGgFrom();
            try {
                if (test != null && test.test(player)) {
                    return true;
                }
            } catch (Throwable throwable) {
                plugin.logWarning("Auto GG veto from " + veto.getOwner().getName() + " failed: " + throwable);
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!plugin.getConf().feature("karma")) {
            return;
        }
        Player speaker = event.getPlayer();
        String message = event.getMessage().trim();
        Kind kind = welcomeBackPattern.matcher(message).matches() ? Kind.WELCOME_BACK
                : welcomePattern.matcher(message).matches() ? Kind.WELCOME
                : ggPattern.matcher(message).matches() ? Kind.GG
                : null;
        if (kind != null) {
            TaskManager.runTask(speaker, () -> claim(speaker, kind));
        }
    }

    /** Pays {@code speaker} for the oldest open join or death of {@code kind} that isn't their own. */
    private boolean claim(Player speaker, Kind kind) {
        long now = System.currentTimeMillis();
        Pending claimed = null;
        synchronized (pending) {
            pending.removeIf(entry -> entry.isClaimed() || entry.getExpires() < now);
            for (Pending entry : pending) {
                if (entry.getKind() != kind || entry.getSubject().equals(speaker.getUniqueId())) {
                    continue;
                }
                if (kind == Kind.WELCOME_BACK && welcomeBackCooldown.getOrDefault(entry.getSubject(), 0L) > now) {
                    continue;
                }
                entry.setClaimed(true);
                claimed = entry;
                break;
            }
        }
        if (claimed == null) {
            return false;
        }
        if (kind == Kind.WELCOME_BACK) {
            welcomeBackCooldown.put(claimed.getSubject(), now + seconds("karma.welcome-back-cooldown-seconds", 600));
            welcomeBackCooldown.values().removeIf(until -> until <= now);
        }
        long amount = switch (kind) {
            case WELCOME_BACK -> plugin.getConf().number("karma.welcome-back-amount", 5L);
            case WELCOME -> plugin.getConf().number("karma.welcome-amount", 100L);
            case GG -> plugin.getConf().number("karma.gg-amount", 1L);
        };
        add(speaker.getUniqueId(), amount);
        return true;
    }

    /** After {@code delay} ticks, a random online player with {@code mode} on says {@code message} for the award. */
    private void scheduleAuto(Pending entry, Mode mode, String message, long delay) {
        TaskManager.runTaskLater(() -> {
            if (entry.isClaimed() || entry.getExpires() < System.currentTimeMillis()) {
                return;
            }
            List<Player> candidates = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                Row row = cache.get(online.getUniqueId());
                if (row != null && !online.getUniqueId().equals(entry.getSubject())
                        && (mode == Mode.WELCOME_BACK ? row.isAutoWb() : row.isAutoGg() && !vetoed(online, false))) {
                    candidates.add(online);
                }
            }
            if (candidates.isEmpty()) {
                return;
            }
            Player pick = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
            // Speaking through the normal chat pipeline formats the line like any other message;
            // the chat listener then claims the award for the speaker. It is not the player's own
            // activity, so it does not end their AFK spell.
            TaskManager.runTask(pick, () -> {
                if (!pick.isOnline()) {
                    return;
                }
                if (plugin.getAfk() != null) {
                    plugin.getAfk().onBehalfOf(pick, () -> pick.chat(message));
                } else {
                    pick.chat(message);
                }
            });
        }, delay);
    }

    private void add(Pending entry) {
        synchronized (pending) {
            long now = System.currentTimeMillis();
            pending.removeIf(old -> old.isClaimed() || old.getExpires() < now);
            pending.add(entry);
        }
    }

    private long seconds(String path, long fallback) {
        return Math.max(0L, plugin.getConf().number(path, fallback)) * 1000L;
    }

    private static String name(UUID uuid) {
        String name = Bukkit.getOfflinePlayer(uuid).getName();
        return name == null ? "" : name;
    }

    /** Which auto-message toggle: {@code /wb} or {@code /gg}. */
    @Getter
    @RequiredArgsConstructor
    public enum Mode {
        WELCOME_BACK("wb", "auto_wb", "welcome-back"),
        GG("gg", "auto_gg", "gg");

        private final String command;
        private final String column;
        /** The {@code karma.toggle.<key>} messages. */
        private final String key;
    }

    @Getter
    @AllArgsConstructor
    private static final class Veto {
        private final Plugin owner;
        private final Predicate<Player> noGgFor;
        private final Predicate<Player> noGgFrom;
    }

    private enum Kind {
        WELCOME_BACK, WELCOME, GG
    }

    @Getter
    @lombok.Setter
    @AllArgsConstructor
    private static final class Row {
        private volatile long karma;
        private volatile boolean autoWb;
        private volatile boolean autoGg;
    }

    @Getter
    @lombok.Setter
    @RequiredArgsConstructor
    private static final class Pending {
        private final Kind kind;
        private final UUID subject;
        private final long expires;
        private volatile boolean claimed;
    }
}
