package gg.drak.opendonut.combat;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.util.Text;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
 * {@code combat.duration-seconds}. While tagged, most commands and OpenDonut teleports
 * are blocked, and logging out can kill the player ({@code combat.kill-on-combat-log}).
 * {@code donutsmpcore.combat.bypass} ignores the command and teleport blocks.
 */
public final class CombatModule implements Module, Listener {
    public static final String BYPASS = "donutsmpcore.combat.bypass";

    private final DonutSMPCore plugin;
    private final Map<UUID, Long> taggedUntil = new ConcurrentHashMap<>();

    public CombatModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        plugin.registerListener(this);
        plugin.teleports().addGuard(player -> isTagged(player) && plugin.conf().bool("combat.block-teleports", true)
                && !player.hasPermission(BYPASS) ? "teleport.combat-blocked" : null);
        TaskManager.runTaskTimer(this::tick, 20L, 20L);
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

    public void tag(Player player) {
        long duration = Math.max(1, plugin.conf().integer("combat.duration-seconds", 10)) * 1000L;
        taggedUntil.put(player.getUniqueId(), System.currentTimeMillis() + duration);
    }

    public void clear(Player player) {
        taggedUntil.remove(player.getUniqueId());
    }

    private void tick() {
        long now = System.currentTimeMillis();
        taggedUntil.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                return true;
            }
            if (entry.getValue() <= now) {
                plugin.messages().actionBar(player, "combat.ended");
                return true;
            }
            plugin.messages().actionBar(player, "combat.actionbar-timer", "seconds", secondsLeft(player));
            return false;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !plugin.conf().feature("combat")) {
            return;
        }
        Player attacker = attacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        boolean fresh = !isTagged(victim);
        tag(victim);
        tag(attacker);
        if (fresh) {
            plugin.teleports().cancel(victim, true);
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
        if (!isTagged(player) || !plugin.conf().bool("combat.block-commands", true) || player.hasPermission(BYPASS)) {
            return;
        }
        String label = event.getMessage().split(" ", 2)[0].toLowerCase(Locale.ROOT);
        int colon = label.indexOf(':');
        if (colon > 0) {
            label = "/" + label.substring(colon + 1);
        }
        List<String> allowed = plugin.conf().yaml().getStringList("combat.allowed-commands");
        for (String entry : allowed) {
            if (entry.equalsIgnoreCase(label)) {
                return;
            }
        }
        event.setCancelled(true);
        plugin.messages().send(player, "combat.command-blocked");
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
        if (plugin.conf().bool("combat.kill-on-combat-log", true) && !player.hasPermission(BYPASS)) {
            player.setHealth(0);
            String broadcast = plugin.messages().raw("combat.log-broadcast", "player", player.getName());
            if (!broadcast.isEmpty()) {
                Bukkit.broadcast(Text.component(broadcast));
            }
        }
    }
}
