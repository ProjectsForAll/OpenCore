package gg.drak.opencore.votes;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.util.Players;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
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

    private final OpenCore plugin = OpenCore.getInstance();
    private final Database database = plugin.getDatabase();
    private final String table = database.table("pending_votes");
    private volatile boolean enabled;
    private volatile List<VoteReward> rewards = List.of();

    @Override
    public void enable() {
        database.schema("CREATE TABLE IF NOT EXISTS " + table + " (" + database.autoIncrementKey("id") + ", "
                + "name VARCHAR(32) NOT NULL, "
                + "service VARCHAR(" + SERVICE_LENGTH + ") NOT NULL, "
                + "voted_at BIGINT NOT NULL)");
        database.tryStatement("CREATE INDEX " + table + "_name ON " + table + " (name)");
        reload();
        plugin.registerListener(this);
        if (Integrations.votifier()) {
            plugin.registerListener(new VotifierHook(this));
        } else if (enabled) {
            plugin.logInfo("No Votifier plugin (NuVotifier, azuvotifier) is installed; votes are not received.");
        }
        Bukkit.getOnlinePlayers().forEach(this::deliverLater);
    }

    @Override
    public void reload() {
        YamlConfiguration yaml = plugin.getFiles().get(FILE);
        enabled = yaml.getBoolean("votifier.enabled");
        List<VoteReward> loaded = new ArrayList<>();
        ConfigurationSection section = yaml.getConfigurationSection("on-vote.rewards");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection entry = section.getConfigurationSection(key);
                try {
                    if (entry == null) {
                        throw new IllegalArgumentException("it needs a type, value and count");
                    }
                    loaded.add(VoteReward.parse(entry));
                } catch (IllegalArgumentException exception) {
                    plugin.logWarning(FILE + ": skipped reward '" + key + "': " + exception.getMessage());
                }
            }
        }
        rewards = List.copyOf(loaded);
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
        store(name, from);
        Player player = Players.exact(name);
        if (player != null) {
            TaskManager.runTask(player, () -> deliver(player));
        }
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

    /** Takes the player's waiting votes out of storage and pays each one. */
    private void deliver(Player player) {
        if (!enabled || !ready(player)) {
            return;
        }
        String name = player.getName();
        database.supply(() -> claim(name)).thenAccept(services -> {
            if (!services.isEmpty()) {
                TaskManager.runTask(player, () -> {
                    for (String service : services) {
                        if (ready(player)) {
                            pay(player, service);
                        } else {
                            store(name, service);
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

    private void pay(Player player, String service) {
        for (VoteReward reward : rewards) {
            try {
                reward.give(player, service);
            } catch (RuntimeException exception) {
                plugin.logWarning(FILE + ": a " + reward.type() + " reward for " + player.getName() + " failed: "
                        + exception.getMessage());
            }
        }
    }

    private void store(String name, String service) {
        long now = System.currentTimeMillis();
        database.run(() -> database.update("INSERT INTO " + table + " (name, service, voted_at) VALUES (?, ?, ?)",
                key(name), service, now));
    }

    /**
     * Removes the player's waiting votes and returns their services, oldest first. Only a vote
     * whose row this call deleted counts, so two servers sharing a database never both pay it.
     */
    private List<String> claim(String name) {
        List<Pending> waiting = database.query("SELECT id, service FROM " + table + " WHERE name = ? ORDER BY id",
                row -> new Pending(row.getLong(1), row.getString(2)), key(name));
        List<String> claimed = new ArrayList<>(waiting.size());
        for (Pending vote : waiting) {
            if (database.update("DELETE FROM " + table + " WHERE id = ?", vote.id()) > 0) {
                claimed.add(vote.service());
            }
        }
        return claimed;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private record Pending(long id, String service) {
    }
}
