package gg.drak.opendonut.rtp;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.selection.Cuboid;
import gg.drak.opendonut.selection.SelectionWand;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

/**
 * RTP zones: boxes where standing still for {@code rtp-zone.countdown-seconds} sends the
 * player to a random spot in the zone's destination. Zones live in
 * {@code data/rtpzones.yml} and are made with the selection wand and {@code /rtpzone}.
 */
final class RtpZones {
    private final DonutSMPCore plugin;
    private final RtpModule rtp;
    private final SelectionWand wand;
    private final Map<String, Zone> zones = new ConcurrentHashMap<>();
    private final Map<UUID, Countdown> countdowns = new ConcurrentHashMap<>();
    private YamlFile data;
    private MyScheduledTask ticker;

    RtpZones(DonutSMPCore plugin, RtpModule rtp, SelectionWand wand) {
        this.plugin = plugin;
        this.rtp = rtp;
        this.wand = wand;
    }

    void enable() {
        data = new YamlFile(plugin, "data/rtpzones.yml", false);
        load();
        new ZoneCommand();
        ticker = TaskManager.runTaskTimer(this::tick, 20L, 20L);
    }

    void disable() {
        if (ticker != null) {
            ticker.cancel();
        }
        zones.values().forEach(Zone::removeHologram);
    }

    void reload() {
        zones.values().forEach(Zone::removeHologram);
        data.reload();
        load();
    }

    private void load() {
        zones.clear();
        ConfigurationSection section = data.yaml().getConfigurationSection("zones");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            Cuboid region = Cuboid.parse(section.getString(id + ".region"));
            if (region != null) {
                zones.put(id, new Zone(id, region, section.getString(id + ".destination",
                        plugin.conf().string("rtp-zone.destination", "overworld"))));
            }
        }
    }

    private void tick() {
        if (!plugin.conf().feature("rtp-zone")) {
            countdowns.clear();
            zones.values().forEach(Zone::removeHologram);
            return;
        }
        zones.values().forEach(Zone::ensureHologram);
        int seconds = Math.max(1, plugin.conf().integer("rtp-zone.countdown-seconds", 30));
        for (Player player : Bukkit.getOnlinePlayers()) {
            Zone zone = zoneAt(player.getLocation());
            Countdown current = countdowns.get(player.getUniqueId());
            if (zone == null) {
                if (current != null) {
                    countdowns.remove(player.getUniqueId());
                    player.clearTitle();
                }
                continue;
            }
            if (current == null || !current.zone.equals(zone.id)) {
                current = new Countdown(zone.id, seconds);
                countdowns.put(player.getUniqueId(), current);
            }
            if (current.remaining <= 0) {
                countdowns.remove(player.getUniqueId());
                send(player, zone);
                continue;
            }
            title(player, "rtp-zone.titles.countdown", "rtp-zone.titles.countdown-subtitle", current.remaining);
            current.remaining--;
        }
    }

    private void send(Player player, Zone zone) {
        RtpWorld destination = rtp.world(zone.destination);
        rtp.randomTeleportNow(player, destination, success -> {
            if (success) {
                title(player, "rtp-zone.titles.teleported", "rtp-zone.titles.teleported-subtitle", 0);
            } else {
                plugin.messages().send(player, "rtp.failed");
            }
        });
    }

    private void title(Player player, String titlePath, String subtitlePath, int countdown) {
        String countdownText = String.valueOf(countdown);
        player.showTitle(Title.title(
                Text.component(plugin.conf().string(titlePath, "").replace("%countdown%", countdownText)),
                Text.component(plugin.conf().string(subtitlePath, "").replace("%countdown%", countdownText)),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(1500), Duration.ofMillis(250))));
    }

    private Zone zoneAt(Location location) {
        for (Zone zone : zones.values()) {
            if (zone.region.contains(location)) {
                return zone;
            }
        }
        return null;
    }

    private static final class Countdown {
        private final String zone;
        private int remaining;

        private Countdown(String zone, int remaining) {
            this.zone = zone;
            this.remaining = remaining;
        }
    }

    private final class Zone {
        private final String id;
        private final Cuboid region;
        private final String destination;
        private TextDisplay hologram;

        private Zone(String id, Cuboid region, String destination) {
            this.id = id;
            this.region = region;
            this.destination = destination;
        }

        private void ensureHologram() {
            if (!plugin.conf().bool("rtp-zone.hologram.enabled", true)) {
                removeHologram();
                return;
            }
            if (hologram != null && hologram.isValid()) {
                return;
            }
            Location top = region.topCenter();
            if (top == null || !top.isChunkLoaded()) {
                return;
            }
            Location at = top.add(0, plugin.conf().decimal("rtp-zone.hologram.offset-y", 3.0), 0);
            Component text = Component.empty();
            List<String> lines = plugin.conf().yaml().getStringList("rtp-zone.hologram.lines");
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) {
                    text = text.append(Component.newline());
                }
                text = text.append(Text.component(lines.get(i)));
            }
            Component content = text;
            hologram = at.getWorld().spawn(at, TextDisplay.class, display -> {
                display.text(content);
                display.setBillboard(Display.Billboard.CENTER);
                display.setPersistent(false);
            });
        }

        private void removeHologram() {
            if (hologram != null && hologram.isValid()) {
                hologram.remove();
            }
            hologram = null;
        }
    }

    /** {@code /rtpzone <create <id> (destination)|delete <id>|list|info|reload|wand>} */
    private final class ZoneCommand extends OdCommand {
        ZoneCommand() {
            super(RtpZones.this.plugin, "rtpzone");
        }

        @Override
        protected void execute(CommandContext ctx) {
            String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
            switch (action) {
                case "create" -> {
                    Player player = player(ctx);
                    if (player == null) {
                        return;
                    }
                    String id = arg(ctx, 1).toLowerCase(Locale.ROOT);
                    if (!id.matches("[a-z0-9_-]+")) {
                        msg(player, "rtp.zone-usage");
                        return;
                    }
                    Cuboid selection = wand.selection(player);
                    if (selection == null) {
                        msg(player, "selection.missing");
                        return;
                    }
                    String destination = argCount(ctx) >= 3 ? arg(ctx, 2).toLowerCase(Locale.ROOT)
                            : plugin.conf().string("rtp-zone.destination", "overworld");
                    if (rtp.world(destination) == null) {
                        msg(player, "rtp.world-not-exist");
                        return;
                    }
                    Zone previous = zones.remove(id);
                    if (previous != null) {
                        previous.removeHologram();
                    }
                    data.yaml().set("zones." + id + ".region", selection.serialize());
                    data.yaml().set("zones." + id + ".destination", destination);
                    data.save();
                    zones.put(id, new Zone(id, selection, destination));
                    msg(player, "rtp.zone-created", "id", id, "region", selection.describe());
                }
                case "delete" -> {
                    String id = arg(ctx, 1).toLowerCase(Locale.ROOT);
                    Zone zone = zones.remove(id);
                    if (zone == null) {
                        msg(ctx, "rtp.zone-unknown", "id", id);
                        return;
                    }
                    zone.removeHologram();
                    data.yaml().set("zones." + id, null);
                    data.save();
                    msg(ctx, "rtp.zone-deleted", "id", id);
                }
                case "list", "info" -> {
                    if (zones.isEmpty()) {
                        msg(ctx, "rtp.zone-none");
                    }
                    for (Zone zone : zones.values()) {
                        msg(ctx, "rtp.zone-entry", "id", zone.id, "region", zone.region.describe(), "destination", zone.destination);
                    }
                }
                case "reload" -> {
                    reload();
                    msg(ctx, "general.reload-success");
                }
                case "wand" -> {
                    Player player = player(ctx);
                    if (player != null) {
                        player.getInventory().addItem(wand.wand());
                        msg(player, "selection.wand-given");
                    }
                }
                default -> msg(ctx, "rtp.zone-usage");
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                return filter(List.of("create", "delete", "list", "info", "reload", "wand"), arg(ctx, 0));
            }
            if (argCount(ctx) == 2 && arg(ctx, 0).equalsIgnoreCase("delete")) {
                return filter(List.copyOf(zones.keySet()), arg(ctx, 1));
            }
            if (argCount(ctx) == 3 && arg(ctx, 0).equalsIgnoreCase("create")) {
                return filter(rtp.worlds().stream().map(RtpWorld::key).toList(), arg(ctx, 2));
            }
            return List.of();
        }
    }
}
