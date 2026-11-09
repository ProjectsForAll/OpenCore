package gg.drak.opendonut.crates;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.hologram.TextHologram;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/**
 * Crate holograms: the {@code hologram.lines} of {@code crates.yml} above each crate block.
 * The lines carry per-player values (a player's own balance), so every nearby player gets
 * their own hologram, hidden from everyone else. Holograms are not saved with the world
 * and are removed when the player leaves range (FancyHolograms ones: leaves the world),
 * leaves the server, or on reload.
 */
final class CrateHolograms {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private final CratesModule crates = OpenDonut.getInstance().getCrates();
    /** Per player: block key to their hologram there. */
    private final Map<UUID, Map<String, TextHologram>> shown = new ConcurrentHashMap<>();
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
        for (Map<String, TextHologram> holograms : shown.values()) {
            holograms.values().forEach(TextHologram::remove);
        }
        shown.clear();
    }

    void forget(Player player) {
        Map<String, TextHologram> holograms = shown.remove(player.getUniqueId());
        if (holograms != null) {
            holograms.values().forEach(TextHologram::remove);
        }
    }

    private void update() {
        double range = Math.max(1, plugin.getConf().integer("holograms.view-distance", 48));
        boolean on = plugin.getConf().feature("crates");
        for (Player player : Bukkit.getOnlinePlayers()) {
            Map<String, TextHologram> mine = shown.computeIfAbsent(player.getUniqueId(), ignored -> new ConcurrentHashMap<>());
            Set<String> wanted = new HashSet<>();
            if (on) {
                for (Map.Entry<String, String> position : crates.positions().entrySet()) {
                    Crate crate = crates.crate(position.getValue());
                    Block block = crate == null || !crate.enabled() || !crate.hologram() ? null : CratesModule.block(position.getKey());
                    if (block == null || !block.getWorld().equals(player.getWorld())) {
                        continue;
                    }
                    Location location = crates.hologramLocation(block);
                    if (!Compat.isChunkLoaded(location) || location.distanceSquared(player.getLocation()) > range * range) {
                        // One that hides itself by distance stays until the player leaves the world.
                        TextHologram kept = mine.get(position.getKey());
                        if (kept != null && kept.hidesByDistance()) {
                            wanted.add(position.getKey());
                        }
                        continue;
                    }
                    wanted.add(position.getKey());
                    show(player, mine, position.getKey(), location, (int) Math.ceil(range), text(player, crate));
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

    private void show(Player player, Map<String, TextHologram> mine, String key, Location location, int range, Component text) {
        TextHologram hologram = mine.get(key);
        if (hologram == null || !hologram.isValid()) {
            if (hologram != null) {
                hologram.remove();
            }
            hologram = TextHologram.spawn(location, player, range);
            mine.put(key, hologram);
        }
        hologram.text(text);
    }

    /**
     * The crate's {@code hologram-lines}, or {@code hologram.lines} when it sets none, with
     * {@code %crate%}, {@code %amount%}, {@code %currency%} and {@code <color>} filled in for the player.
     */
    private Component text(Player player, Crate crate) {
        List<String> lines = crate.hologramLines().isEmpty()
                ? crates.config().getStringList("hologram.lines") : crate.hologramLines();
        String amount = crates.balance(player, crate.type());
        String currency = crates.currency(crate.type(), crate.type().store().get(player.getUniqueId()));
        Component text = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                text = text.append(Component.newline());
            }
            String line = lines.get(i).replace("%crate%", crate.displayName()).replace("%amount%", amount)
                    .replace("%currency%", currency);
            text = text.append(Text.component(resolve(player, crate.colored(line))));
        }
        return text;
    }

    private String resolve(Player player, String line) {
        return Integrations.placeholders(player, plugin.getValues().apply(player, line));
    }
}
