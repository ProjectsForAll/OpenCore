package gg.drak.opencore.combat;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * The combat tag. Hitting or being hit by another player tags both for
 * {@code combat.duration-seconds}. While tagged, most commands and OpenCore teleports
 * are blocked, and logging out can kill the player ({@code combat.kill-on-combat-log}).
 * {@code opencore.combat.bypass} ignores the command and teleport blocks. Fights involving
 * an {@linkplain #addExemption exempt} player tag no one.
 */
public final class CombatModule implements Module, Listener {
    public static final String BYPASS = "opencore.combat.bypass";

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, Long> taggedUntil = new ConcurrentHashMap<>();
    /** The player who last hit, or was last hit by, each tagged player. */
    private final Map<UUID, UUID> opponents = new ConcurrentHashMap<>();
    /** Players any of these match are never tagged, and neither is whoever they fight. */
    private final List<Predicate<Player>> exemptions = new CopyOnWriteArrayList<>();
    private MyScheduledTask task;

    @Override
    public void enable() {
        plugin.registerListener(this);
        plugin.getTeleports().addGuard(player -> isTagged(player) && plugin.getConf().bool("combat.block-teleports", true)
                && !PermissionHelper.has(player, BYPASS) ? "teleport.combat-blocked" : null);
        task = TaskManager.runTaskTimer(this::tick, 20L, 20L);
    }

    @Override
    public void disable() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public boolean isTagged(Player player) {
        Long until = taggedUntil.get(player.getUniqueId());
        return until != null && until > System.currentTimeMillis();
    }

    public int secondsLeft(Player player) {
        Long until = taggedUntil.get(player.getUniqueId());
        if (until == null) {
            return 0;
        }
        return (int) Math.max(0, Math.ceil((until - System.currentTimeMillis()) / 1000.0D));
    }

    /** The player this one last fought while still tagged, or null. */
    public Player opponent(Player player) {
        UUID opponent = isTagged(player) ? opponents.get(player.getUniqueId()) : null;
        return opponent == null ? null : Bukkit.getPlayer(opponent);
    }

    /** Keeps players matching {@code exemption} out of combat tags, for example pacifists. */
    public void addExemption(Predicate<Player> exemption) {
        exemptions.add(exemption);
    }

    public boolean isExempt(Player player) {
        for (Predicate<Player> exemption : exemptions) {
            if (exemption.test(player)) {
                return true;
            }
        }
        return false;
    }

    public void tag(Player player) {
        long duration = Math.max(1, plugin.getConf().integer("combat.duration-seconds", 10)) * 1000L;
        taggedUntil.put(player.getUniqueId(), System.currentTimeMillis() + duration);
    }

    public void clear(Player player) {
        taggedUntil.remove(player.getUniqueId());
        opponents.remove(player.getUniqueId());
    }

    private void tick() {
        long now = System.currentTimeMillis();
        taggedUntil.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                opponents.remove(entry.getKey());
                return true;
            }
            if (entry.getValue() <= now) {
                opponents.remove(entry.getKey());
                plugin.getMessages().actionBar(player, "combat.ended");
                return true;
            }
            plugin.getMessages().actionBar(player, "combat.actionbar-timer", "seconds", secondsLeft(player));
            return false;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !plugin.getConf().feature("combat")) {
            return;
        }
        Player attacker = attacker(event.getDamager());
        if (attacker == null || attacker.equals(victim) || isExempt(victim) || isExempt(attacker)) {
            return;
        }
        boolean fresh = !isTagged(victim);
        tag(victim);
        tag(attacker);
        opponents.put(victim.getUniqueId(), attacker.getUniqueId());
        opponents.put(attacker.getUniqueId(), victim.getUniqueId());
        if (fresh) {
            plugin.getTeleports().cancel(victim, true);
        }
    }

    private static Player attacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!isTagged(player) || !plugin.getConf().bool("combat.block-commands", true) || PermissionHelper.has(player, BYPASS)) {
            return;
        }
        String label = event.getMessage().split(" ", 2)[0].toLowerCase(Locale.ROOT);
        int colon = label.indexOf(':');
        if (colon > 0) {
            label = "/" + label.substring(colon + 1);
        }
        List<String> allowed = plugin.getConf().yaml().getStringList("combat.allowed-commands");
        for (String entry : allowed) {
            if (entry.equalsIgnoreCase(label)) {
                return;
            }
        }
        event.setCancelled(true);
        plugin.getMessages().send(player, "combat.command-blocked");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        clear(event.getEntity());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (!isTagged(player)) {
            return;
        }
        clear(player);
        if (plugin.getConf().bool("combat.kill-on-combat-log", true) && !PermissionHelper.has(player, BYPASS)) {
            player.setHealth(0);
            String broadcast = plugin.getMessages().raw("combat.log-broadcast", "player", player.getName());
            if (!broadcast.isEmpty()) {
                Text.broadcast(Text.component(broadcast));
            }
        }
    }
}
