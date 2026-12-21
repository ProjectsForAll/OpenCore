package gg.drak.opencore.votes;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.util.Players;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.net.URI;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/**
 * Vote rewards ({@code voting.yml}) for votes received by NuVotifier or a fork of it.
 *
 * <p>Every vote is stored first and paid from storage, so one for a player who is offline,
 * dead or in a dungeon run waits until they can keep what it gives. Waiting votes are keyed
 * by name, since a voter may never have joined, and pay the rewards configured at that time.
 * Rewards with {@code require-online: false} do not wait for an offline voter: console commands
 * run as the vote arrives, and the others are dropped.
 *
 * <p>Votes also count towards a vote party, which rewards everyone online and the voter who
 * completed it. Party rewards wait in the same storage as votes.
 *
 * <p>A vote enters the {@link VoteHistory} before any of its rewards run, so rewards that
 * read the {@code voteparty_} placeholders see the vote that earned them.
 */
public final class VotesModule implements Module, Listener {
    private static final String FILE = "voting.yml";
    /** Lets a joining player finish loading in before rewards and their messages arrive. */
    private static final long JOIN_DELAY_TICKS = 40L;
    /**
     * A Minecraft name, with an optional Bedrock prefix. Names come from whatever was typed on
     * the voting site and end up in console commands, so a space or a selector such as
     * {@code @a} must never get through.
     */
    private static final Pattern USERNAME = Pattern.compile("[.*+!~-]?[A-Za-z0-9_]{1,31}");
    private static final int SERVICE_LENGTH = 64;
    /** The highest count {@code /voteadmin} takes, since every vote is a row of its own. */
    private static final int MAX_ADMIN_VOTES = 10_000;
    /** The key of the only row in the vote party table. */
    private static final int PARTY_ROW = 1;
    /** How often votes received by other servers sharing the database are read. */
    private static final long REFRESH_TICKS = 200L;
    private static final String PLACEHOLDER_PREFIX = "voteparty_";
    private static final String LINK_PLACEHOLDER = "voting_link";
    private static final Pattern VOTER_AGO = Pattern.compile("player_ago_([0-9]+)_username");

    private final OpenCore plugin = OpenCore.getInstance();
    private final Database database = plugin.getDatabase();
    private final String table = database.table("pending_votes");
    private final String partyTable = database.table("vote_party");
    private volatile boolean enabled;
    private volatile int partyCount;
    /** Where players vote, shown by {@code %opencore_voting_link%}. */
    private volatile String link = "";
    /** The votes counted towards the next party, as last read from the database. */
    private volatile long partyVotes;
    private VoteHistory history;
    private MyScheduledTask refreshTask;
    private volatile Map<RewardList, List<VoteReward>> rewards = Map.of();

    @Override
    public void enable() {
        database.schema("CREATE TABLE IF NOT EXISTS " + table + " (" + database.autoIncrementKey("id") + ", "
                + "name VARCHAR(32) NOT NULL, "
                + "service VARCHAR(" + SERVICE_LENGTH + ") NOT NULL, "
                + "voted_at BIGINT NOT NULL)");
        database.tryStatement("ALTER TABLE " + table + " ADD COLUMN reward_list VARCHAR(16) NOT NULL DEFAULT '"
                + RewardList.VOTE + "'");
        database.tryStatement("ALTER TABLE " + table + " ADD COLUMN was_online INT NOT NULL DEFAULT 1");
        database.schema("CREATE TABLE IF NOT EXISTS " + partyTable
                + " (id INT NOT NULL PRIMARY KEY, votes BIGINT NOT NULL DEFAULT 0)");
        database.tryStatement("CREATE INDEX " + table + "_name ON " + table + " (name)");
        history = new VoteHistory(database, SERVICE_LENGTH);
        reload();
        plugin.registerListener(this);
        new VoteParty();
        new VotePartyAdmin();
        new VoteAdmin();
        new Vote();
        plugin.getValues().addResolver(() -> List.of("voteparty_count_current", "voteparty_count_needed",
                "voteparty_player_last_username", "voteparty_player_ago_1_username", "voteparty_service_last"),
                (player, key) -> key.startsWith(PLACEHOLDER_PREFIX)
                        ? placeholder(key.substring(PLACEHOLDER_PREFIX.length())) : null);
        plugin.getValues().addResolver(() -> List.of(LINK_PLACEHOLDER),
                (player, key) -> key.equals(LINK_PLACEHOLDER) ? link : null);
        refresh();
        refreshTask = TaskManager.runTaskTimer(this::refresh, REFRESH_TICKS, REFRESH_TICKS);
        if (Integrations.votifier()) {
            plugin.registerListener(new VotifierHook(this));
        } else if (enabled) {
            plugin.logInfo("No Votifier plugin (NuVotifier, azuvotifier) is installed; votes are not received.");
        }
        Bukkit.getOnlinePlayers().forEach(this::deliverLater);
    }

    @Override
    public void disable() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
    }

    /** Queues a read of the vote history and party counter into memory, for the placeholders. */
    private void refresh() {
        database.run(() -> {
            history.refresh();
            partyVotes = readPartyVotes();
        });
    }

    private long readPartyVotes() {
        return database.queryOne("SELECT votes FROM " + partyTable + " WHERE id = ?",
                row -> row.getLong(1), PARTY_ROW).orElse(0L);
    }

    /** The votes counted towards the next party, or 0 while parties are off. */
    private long currentVotes() {
        return partyEnabled() ? partyVotes : 0L;
    }

    /** The votes a party needs, or 0 while parties are off. */
    private int neededVotes() {
        return partyEnabled() ? partyCount : 0;
    }

    /** The value of {@code %opencore_voteparty_<name>%}, or null if unknown. */
    private String placeholder(String name) {
        switch (name) {
            case "count_current":
                return String.valueOf(currentVotes());
            case "count_needed":
                return String.valueOf(neededVotes());
            case "player_last_username":
                return history.voter("1");
            case "service_last":
                return history.lastService();
            default:
                Matcher ago = VOTER_AGO.matcher(name);
                return ago.matches() ? history.voter(ago.group(1)) : null;
        }
    }

    @Override
    public void reload() {
        YamlConfiguration yaml = plugin.getFiles().get(FILE);
        enabled = yaml.getBoolean("votifier.enabled");
        partyCount = yaml.getInt("vote-party.count");
        // The one-argument getString falls back to the bundled file when the key is missing.
        link = Objects.requireNonNullElse(yaml.getString("link"), "");
        Map<RewardList, List<VoteReward>> loaded = new EnumMap<>(RewardList.class);
        for (RewardList list : RewardList.values()) {
            loaded.put(list, readRewards(yaml, list.path));
        }
        rewards = loaded;
    }

    private List<VoteReward> readRewards(YamlConfiguration yaml, String path) {
        List<VoteReward> loaded = new ArrayList<>();
        ConfigurationSection section = yaml.getConfigurationSection(path);
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection entry = section.getConfigurationSection(key);
                try {
                    if (entry == null) {
                        throw new IllegalArgumentException("it needs a type, value and count");
                    }
                    loaded.add(VoteReward.parse(entry));
                } catch (IllegalArgumentException exception) {
                    plugin.logWarning(FILE + ": skipped reward '" + path + "." + key + "': " + exception.getMessage());
                }
            }
        }
        return List.copyOf(loaded);
    }

    /** Stores a vote and pays it right away if the voter can take it. Safe from any thread. */
    void receive(String username, String service) {
        if (!enabled) {
            return;
        }
        String from = cleanService(service);
        String name = username == null ? "" : username.trim();
        if (!validUsername(name)) {
            plugin.logWarning("Ignored a vote from " + from + ": the username is not a valid Minecraft name.");
            return;
        }
        // Database work runs in the order it is queued, and paying a reward queues a claim, so
        // the history and the party counter are up to date before any reward for this vote runs.
        long now = System.currentTimeMillis();
        database.run(() -> history.add(name, from, now));
        store(name, from, RewardList.VOTE, Players.exact(name) != null);
        countTowardsParty(name, from);
        plugin.logInfo("Received a vote from " + from + " for " + name + (Players.exact(name) == null
                ? "; they are not online, so rewards that require it wait until they join." : "."));
        runImmediate(name, from, RewardList.VOTE);
        deliverNow(name);
    }

    /** Stores a reward list for {@code name} and pays it right away if they can take it. */
    private void award(String name, String service, RewardList list) {
        store(name, service, list, Players.exact(name) != null);
        runImmediate(name, service, list);
        deliverNow(name);
    }

    /**
     * Runs the rewards of {@code list} that do not need the voter. Goes through the database
     * queue so the history and the party counter already include the vote.
     */
    private void runImmediate(String name, String service, RewardList list) {
        List<VoteReward> immediate = rewards.getOrDefault(list, List.of()).stream()
                .filter(VoteReward::immediate).toList();
        if (immediate.isEmpty()) {
            return;
        }
        database.run(() -> TaskManager.runTask(() -> {
            OfflinePlayer viewer = Players.known(name).orElse(null);
            String voter = viewer == null || viewer.getName() == null ? name : viewer.getName();
            for (VoteReward reward : immediate) {
                try {
                    reward.runImmediate(viewer, voter, service, currentVotes(), neededVotes());
                } catch (RuntimeException exception) {
                    warnFailed(reward, voter, exception);
                }
            }
        }));
    }

    private void deliverNow(String name) {
        Player player = Players.exact(name);
        if (player != null) {
            TaskManager.runTask(player, () -> deliver(player));
        }
    }

    /** Adds a vote to the party counter and starts the party when it completes the count. */
    private void countTowardsParty(String voter, String service) {
        int needed = partyCount;
        if (!partyEnabled()) {
            return;
        }
        database.run(() -> {
            if (countVote(needed)) {
                startParty(voter, service);
            }
            partyVotes = readPartyVotes();
        });
    }

    /**
     * Counts one vote and returns whether it completed a party. The count is taken off in a
     * single conditional update, so two servers sharing a database never both start the party.
     */
    private boolean countVote(int needed) {
        ensurePartyRow();
        database.update("UPDATE " + partyTable + " SET votes = votes + 1 WHERE id = ?", PARTY_ROW);
        return database.update("UPDATE " + partyTable + " SET votes = votes - ? WHERE id = ? AND votes >= ?",
                needed, PARTY_ROW, needed) > 0;
    }

    private void ensurePartyRow() {
        database.update(database.upsert(partyTable, new String[]{"id"}, new String[0]), PARTY_ROW);
    }

    /**
     * Changes the party counter and returns its new value, which never goes below 0. Each change
     * is a single update, so votes counted by another server at the same time are kept. A party
     * only starts on a vote, since it rewards the voter who completed it.
     */
    private long changePartyVotes(CountChange change, int amount) {
        ensurePartyRow();
        switch (change) {
            case SET -> database.update("UPDATE " + partyTable + " SET votes = ? WHERE id = ?", amount, PARTY_ROW);
            case ADD -> database.update("UPDATE " + partyTable + " SET votes = votes + ? WHERE id = ?",
                    amount, PARTY_ROW);
            case REMOVE -> database.update("UPDATE " + partyTable
                    + " SET votes = CASE WHEN votes > ? THEN votes - ? ELSE 0 END WHERE id = ?",
                    amount, amount, PARTY_ROW);
        }
        partyVotes = readPartyVotes();
        return partyVotes;
    }

    private void startParty(String voter, String service) {
        if (has(RewardList.PARTY_ALL)) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                award(player.getName(), service, RewardList.PARTY_ALL);
            }
        }
        if (has(RewardList.PARTY_LAST_VOTER)) {
            award(voter, service, RewardList.PARTY_LAST_VOTER);
        }
    }

    /** Whether votes count towards a party: it needs a count and something to give. */
    private boolean partyEnabled() {
        return enabled && partyCount >= 1 && (has(RewardList.PARTY_ALL) || has(RewardList.PARTY_LAST_VOTER));
    }

    private boolean has(RewardList list) {
        return !rewards.getOrDefault(list, List.of()).isEmpty();
    }

    static boolean validUsername(String name) {
        return USERNAME.matcher(name).matches();
    }

    /** The service name reduced to characters that are harmless in a command. */
    static String cleanService(String service) {
        String clean = service == null ? "" : service.replaceAll("[^A-Za-z0-9 ._:/-]", "").trim();
        if (clean.isEmpty()) {
            return "unknown";
        }
        return clean.length() > SERVICE_LENGTH ? clean.substring(0, SERVICE_LENGTH) : clean;
    }

    /**
     * {@code link} as an address a client accepts in a click event, with {@code https://} put
     * in front when it has no scheme, or null when it is not a web address. Newer clients
     * cannot read a chat message whose link is malformed.
     */
    static String url(String link) {
        String url = link.trim();
        if (!url.contains("://")) {
            url = "https://" + url;
        }
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            return uri.getHost() != null && (scheme.equals("https") || scheme.equals("http")) ? url : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        deliverLater(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        deliverLater(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        deliverLater(event.getPlayer());
    }

    private void deliverLater(Player player) {
        TaskManager.runTaskLater(player, () -> deliver(player), JOIN_DELAY_TICKS);
    }

    /** Takes the player's waiting rewards out of storage and pays each one. */
    private void deliver(Player player) {
        if (!enabled || !ready(player)) {
            return;
        }
        String name = player.getName();
        database.supply(() -> claim(name)).thenAccept(waiting -> {
            if (!waiting.isEmpty()) {
                TaskManager.runTask(player, () -> {
                    for (Pending pending : waiting) {
                        if (ready(player)) {
                            pay(player, pending);
                        } else {
                            store(name, pending.service(), pending.list(), pending.wasOnline());
                        }
                    }
                });
            }
        });
    }

    /** Whether items given now stay with the player: death and a dungeon run both replace the inventory. */
    private static boolean ready(Player player) {
        return player.isOnline() && !player.isDead() && !Integrations.inDungeon(player);
    }

    private void pay(Player player, Pending pending) {
        for (VoteReward reward : rewards.getOrDefault(pending.list(), List.of())) {
            if (reward.immediate() || !(reward.requireOnline() || pending.wasOnline())) {
                continue;
            }
            try {
                reward.give(player, pending.service(), currentVotes(), neededVotes());
            } catch (RuntimeException exception) {
                warnFailed(reward, player.getName(), exception);
            }
        }
    }

    private void warnFailed(VoteReward reward, String voter, RuntimeException exception) {
        plugin.logWarning(FILE + ": a " + reward.type() + " reward for " + voter + " failed: "
                + exception.getMessage());
    }

    /** {@code online} is whether the voter is online as the reward is earned. */
    private void store(String name, String service, RewardList list, boolean online) {
        long now = System.currentTimeMillis();
        database.run(() -> database.update("INSERT INTO " + table + " (name, service, voted_at, reward_list, was_online) VALUES (?, ?, ?, ?, ?)",
                key(name), service, now, list.name(), online ? 1 : 0));
    }

    /**
     * Removes the player's waiting rewards and returns them, oldest first. Only one
     * whose row this call deleted counts, so two servers sharing a database never both pay it.
     */
    private List<Pending> claim(String name) {
        List<Pending> waiting = database.query("SELECT id, service, reward_list, was_online FROM " + table
                        + " WHERE name = ? ORDER BY id",
                row -> new Pending(row.getLong(1), row.getString(2), RewardList.valueOf(row.getString(3)),
                        row.getInt(4) != 0), key(name));
        List<Pending> claimed = new ArrayList<>(waiting.size());
        for (Pending pending : waiting) {
            if (database.update("DELETE FROM " + table + " WHERE id = ?", pending.id()) > 0) {
                claimed.add(pending);
            }
        }
        return claimed;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    /** {@code /voteparty}: how many votes the next vote party has and needs. */
    private final class VoteParty extends OcCommand {
        VoteParty() {
            super("voteparty");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (!partyEnabled()) {
                msg(ctx, "general.command-disabled");
                return;
            }
            CommandSender sender = ctx.getCommandSender();
            int requirement = partyCount;
            database.supply(VotesModule.this::readPartyVotes).thenAccept(votes ->
                    msg(sender, "vote-party.status", "vote-count", votes, "requirement", requirement));
        }
    }

    /** {@code /votepartyadmin <set|add|remove> <count>}: changes the votes counted towards the next party. */
    private final class VotePartyAdmin extends OcCommand {
        VotePartyAdmin() {
            super("votepartyadmin");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (!partyEnabled()) {
                msg(ctx, "general.command-disabled");
                return;
            }
            CountChange change = argCount(ctx) == 2 ? CountChange.parse(arg(ctx, 0)) : null;
            if (change == null) {
                msg(ctx, "vote-party.admin-usage");
                return;
            }
            int amount = parseCount(arg(ctx, 1));
            if (amount < 0) {
                msg(ctx, "vote-party.invalid-count");
                return;
            }
            CommandSender sender = ctx.getCommandSender();
            int requirement = partyCount;
            database.supply(() -> changePartyVotes(change, amount)).thenAccept(votes ->
                    msg(sender, "vote-party.admin-success", "vote-count", votes, "requirement", requirement));
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) <= 1 ? filter(List.of("set", "add", "remove"), arg(ctx, 0)) : List.of();
        }
    }

    /** Changes how many votes {@code name} has and returns the new total. Runs on the database thread. */
    private long changeVotes(String name, CountChange change, int amount) {
        long difference = switch (change) {
            case SET -> amount - history.count(name);
            case ADD -> amount;
            case REMOVE -> -amount;
        };
        if (difference > 0) {
            history.addByStaff(name, (int) difference, System.currentTimeMillis());
        } else {
            history.remove(name, -difference);
        }
        return history.count(name);
    }

    /**
     * {@code /voteadmin <player> <set|add|remove> <count>} and {@code /voteadmin <player> wipe}:
     * changes a player's votes in the history. Rewards and the vote party count are left alone.
     */
    private final class VoteAdmin extends OcCommand {
        private static final String WIPE = "wipe";

        VoteAdmin() {
            super("voteadmin");
        }

        @Override
        protected void execute(CommandContext ctx) {
            boolean wipe = argCount(ctx) == 2 && arg(ctx, 1).equalsIgnoreCase(WIPE);
            CountChange change = argCount(ctx) == 3 ? CountChange.parse(arg(ctx, 1)) : null;
            if (!wipe && change == null) {
                msg(ctx, "vote-admin.usage");
                return;
            }
            // Voters may never have joined, so any valid name is accepted.
            String typed = arg(ctx, 0);
            if (!validUsername(typed)) {
                msg(ctx, "general.invalid-player");
                return;
            }
            String name = Players.known(typed).map(OfflinePlayer::getName).orElse(typed);
            CommandSender sender = ctx.getCommandSender();
            if (wipe) {
                database.supply(() -> history.wipe(name)).thenAccept(removed ->
                        msg(sender, "vote-admin.wiped", "player", name, "vote-count", removed));
                return;
            }
            int amount = parseCount(arg(ctx, 2));
            if (amount < 0 || amount > MAX_ADMIN_VOTES) {
                msg(ctx, "vote-admin.invalid-count", "max", MAX_ADMIN_VOTES);
                return;
            }
            database.supply(() -> changeVotes(name, change, amount)).thenAccept(votes ->
                    msg(sender, "vote-admin.success", "player", name, "vote-count", votes));
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return switch (argCount(ctx)) {
                case 0, 1 -> onlineNames(arg(ctx, 0));
                case 2 -> filter(List.of("set", "add", "remove", WIPE), arg(ctx, 1));
                default -> List.of();
            };
        }
    }

    /** {@code text} as a whole number of votes, or -1 when it is not one. */
    static int parseCount(String text) {
        try {
            return Math.max(-1, Integer.parseInt(text));
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private enum CountChange {
        SET, ADD, REMOVE;

        /** The change called {@code name}, or null when there is none. */
        static CountChange parse(String name) {
            for (CountChange change : values()) {
                if (change.name().equalsIgnoreCase(name)) {
                    return change;
                }
            }
            return null;
        }
    }

    /** {@code /vote}: opens the menu with the voting link. Works without a Votifier plugin. */
    private final class Vote extends OcCommand {
        Vote() {
            super("vote");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            if (link.isBlank()) {
                msg(ctx, "general.command-disabled");
                return;
            }
            new VoteMenu(player, link).open();
        }
    }

    private record Pending(long id, String service, RewardList list, boolean wasOnline) {
    }

    /** The reward lists of {@code voting.yml}. The names are stored in the database. */
    @RequiredArgsConstructor
    private enum RewardList {
        VOTE("on-vote.rewards"),
        PARTY_ALL("vote-party.rewards.all"),
        PARTY_LAST_VOTER("vote-party.rewards.last-voter");

        private final String path;
    }
}
