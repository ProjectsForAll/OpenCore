package gg.drak.opendonut.afk;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * AFK status: {@code /afk} toggles it, and a player idle for {@code afk.idle-seconds}
 * becomes AFK automatically. Only things the player does count as activity (looking
 * around, walking, chatting, commands, clicks), so AFK fishing farms still read as AFK.
 */
public final class AfkModule implements Module, Listener {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Map<UUID, Long> lastActive = new ConcurrentHashMap<>();
    private final Map<UUID, Long> afkSince = new ConcurrentHashMap<>();
    private final List<BiConsumer<UUID, Long>> endListeners = new CopyOnWriteArrayList<>();
    private final List<BiConsumer<Player, Boolean>> changeListeners = new CopyOnWriteArrayList<>();
    private final Set<UUID> speakingForThem = ConcurrentHashMap.newKeySet();
    private MyScheduledTask task;

    @Override
    public void enable() {
        plugin.registerListener(this);
        plugin.getDisplay().addTabSuffix(player -> isAfk(player) ? plugin.getMessages().raw("afk.tab-suffix") : null);
        task = TaskManager.runTaskTimer(this::checkIdle, 100L, 100L);
        new AfkCommand();
    }

    @Override
    public void disable() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public boolean isAfk(Player player) {
        return afkSince.containsKey(player.getUniqueId());
    }

    /** Called with a player's UUID and how long they were AFK, each time an AFK spell ends. */
    public void onAfkEnded(BiConsumer<UUID, Long> listener) {
        endListeners.add(listener);
    }

    /**
     * Called with a player and their new AFK state each time {@link #setAfk} changes it. Not
     * called when an AFK player quits; a player's quit handling covers that.
     */
    public void onAfkChanged(BiConsumer<Player, Boolean> listener) {
        changeListeners.add(listener);
    }

    /**
     * Runs {@code action} (such as {@link Player#chat}) without it counting as activity, for
     * things OpenDonut says on a player's behalf. {@code Player.chat} on the main thread fires
     * the chat event before it returns, so the mark covers it.
     */
    public void onBehalfOf(Player player, Runnable action) {
        speakingForThem.add(player.getUniqueId());
        try {
            action.run();
        } finally {
            speakingForThem.remove(player.getUniqueId());
        }
    }

    public void setAfk(Player player, boolean afk, boolean automatic) {
        if (afk == isAfk(player)) {
            return;
        }
        if (afk) {
            afkSince.put(player.getUniqueId(), System.currentTimeMillis());
            plugin.getMessages().send(player, automatic ? "afk.auto-enabled" : "afk.enabled");
        } else {
            Long since = afkSince.remove(player.getUniqueId());
            if (since != null) {
                long spent = System.currentTimeMillis() - since;
                endListeners.forEach(listener -> listener.accept(player.getUniqueId(), spent));
            }
            plugin.getMessages().send(player, "afk.disabled");
        }
        changeListeners.forEach(listener -> listener.accept(player, afk));
        plugin.getDisplay().refresh(player);
    }

    private void checkIdle() {
        if (!plugin.getConf().feature("afk")) {
            return;
        }
        long idle = Math.max(10, plugin.getConf().integer("afk.idle-seconds", 300)) * 1000L;
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            long last = lastActive.getOrDefault(player.getUniqueId(), now);
            if (!isAfk(player) && now - last >= idle) {
                setAfk(player, true, true);
            }
        }
    }

    private void active(Player player) {
        lastActive.put(player.getUniqueId(), System.currentTimeMillis());
        if (isAfk(player)) {
            TaskManager.runTask(player, () -> setAfk(player, false, false));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        lastActive.put(event.getPlayer().getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        Long since = afkSince.remove(uuid);
        if (since != null) {
            long spent = System.currentTimeMillis() - since;
            endListeners.forEach(listener -> listener.accept(uuid, spent));
        }
        lastActive.remove(uuid);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        boolean looked = from.getYaw() != to.getYaw() || from.getPitch() != to.getPitch();
        boolean walked = from.getBlockX() != to.getBlockX() || from.getBlockZ() != to.getBlockZ();
        if (looked || (walked && !event.getPlayer().isInsideVehicle() && !event.getPlayer().isInWater())) {
            active(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChat(AsyncPlayerChatEvent event) {
        if (speakingForThem.contains(event.getPlayer().getUniqueId())) {
            return;
        }
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String label = event.getMessage().toLowerCase(java.util.Locale.ROOT);
        if (!label.startsWith("/afk")) {
            active(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        active(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            active(player);
        }
    }

    /** {@code /afk} */
    private final class AfkCommand extends OdCommand {
        AfkCommand() {
            super("afk", "afk");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player != null) {
                lastActive.put(player.getUniqueId(), System.currentTimeMillis());
                setAfk(player, !isAfk(player), false);
            }
        }
    }
}
