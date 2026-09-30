package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

/**
 * Crate holograms: the crate's display name and lore above each crate block. The lore
 * carries per-player placeholders (a player's own credits), so every nearby player gets
 * their own text display, hidden from everyone else. Displays are not saved with the
 * world and are removed when the player leaves range, leaves the server, or on reload.
 */
final class CrateHolograms {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private final CratesModule crates = OpenDonut.getInstance().getCrates();
    /** Per player: block key to their display there. */
    private final Map<UUID, Map<String, TextDisplay>> shown = new ConcurrentHashMap<>();
    private MyScheduledTask task;

    void start() {
        long ticks = Math.max(10L, crates.config().getLong("hologram.refresh-ticks", 20L));
        task = TaskManager.runTaskTimer(this::update, 20L, ticks);
    }

    void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Map<String, TextDisplay> displays : shown.values()) {
            displays.values().forEach(TextDisplay::remove);
        }
        shown.clear();
    }

    void forget(Player player) {
        Map<String, TextDisplay> displays = shown.remove(player.getUniqueId());
        if (displays != null) {
            displays.values().forEach(TextDisplay::remove);
        }
    }

    private void update() {
        double range = crates.config().getDouble("hologram.range", 24);
        boolean on = plugin.getConf().feature("crates");
        for (Player player : Bukkit.getOnlinePlayers()) {
            Map<String, TextDisplay> mine = shown.computeIfAbsent(player.getUniqueId(), ignored -> new ConcurrentHashMap<>());
            Set<String> wanted = new HashSet<>();
            if (on) {
                for (Map.Entry<String, String> position : crates.positions().entrySet()) {
                    Crate crate = crates.crate(position.getValue());
                    Block block = crate == null || !crate.enabled() || !crate.hologram() ? null : CratesModule.block(position.getKey());
                    if (block == null || !block.getWorld().equals(player.getWorld())) {
                        continue;
                    }
                    Location location = crates.hologramLocation(block);
                    if (!location.isChunkLoaded() || location.distanceSquared(player.getLocation()) > range * range) {
                        continue;
                    }
                    wanted.add(position.getKey());
                    show(player, mine, position.getKey(), location, text(player, crate));
                }
            }
            mine.entrySet().removeIf(entry -> {
                if (wanted.contains(entry.getKey()) && entry.getValue().isValid()) {
                    return false;
                }
                entry.getValue().remove();
                return true;
            });
        }
    }

    private void show(Player player, Map<String, TextDisplay> mine, String key, Location location, Component text) {
        TextDisplay display = mine.get(key);
        if (display == null || !display.isValid()) {
            display = location.getWorld().spawn(location, TextDisplay.class, entity -> {
                entity.setBillboard(Display.Billboard.CENTER);
                entity.setPersistent(false);
                entity.setVisibleByDefault(false);
            });
            player.showEntity(plugin, display);
            mine.put(key, display);
        }
        display.text(text);
    }

    private Component text(Player player, Crate crate) {
        Component text = Text.component(resolve(player, crate.colored(crate.displayName())));
        for (String line : crate.lore()) {
            text = text.append(Component.newline()).append(Text.component(resolve(player, crate.colored(line))));
        }
        return text;
    }

    private String resolve(Player player, String line) {
        return Integrations.placeholders(player, plugin.getValues().apply(player, line));
    }
}
