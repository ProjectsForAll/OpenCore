package gg.drak.opendonut.leaderboards;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.stats.StatsModule;
import gg.drak.opendonut.util.StoredLocation;
import gg.drak.opendonut.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;

/**
 * Leaderboard holograms: text displays showing a board's top players, kept in
 * {@code data/holograms.yml}. The entities are not saved with the world; they are
 * (re)spawned whenever their chunk is loaded and refreshed on a timer.
 */
final class Holograms {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private final LeaderboardsModule module = OpenDonut.getInstance().getLeaderboards();
    private final Map<String, Hologram> holograms = new ConcurrentHashMap<>();
    private YamlFile data;
    private MyScheduledTask task;

    record Hologram(String id, Board board, StoredLocation location, TextDisplay[] entity) {
    }

    void enable() {
        data = new YamlFile("data/holograms.yml", false);
        load();
        long seconds = Math.max(5, plugin.getConf().integer("leaderboard-hologram.refresh-seconds", 60));
        task = TaskManager.runTaskTimer(this::refreshAll, 40L, seconds * 20L);
    }

    void disable() {
        if (task != null) {
            task.cancel();
        }
        holograms.values().forEach(this::despawn);
    }

    void reload() {
        disable();
        data.reload();
        enable();
    }

    private void load() {
        holograms.clear();
        ConfigurationSection section = data.getYaml().getConfigurationSection("holograms");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            Board board = Board.byId(section.getString(id + ".board"));
            StoredLocation location = StoredLocation.parse(section.getString(id + ".location"));
            if (board != null && location != null) {
                holograms.put(id, new Hologram(id, board, location, new TextDisplay[1]));
            }
        }
    }

    List<Hologram> all() {
        return new ArrayList<>(holograms.values());
    }

    Hologram get(String id) {
        return holograms.get(id);
    }

    void create(String id, Board board, Location location) {
        Hologram previous = holograms.remove(id);
        if (previous != null) {
            despawn(previous);
        }
        Hologram hologram = new Hologram(id, board, StoredLocation.of(location), new TextDisplay[1]);
        holograms.put(id, hologram);
        data.getYaml().set("holograms." + id + ".board", board.id());
        data.getYaml().set("holograms." + id + ".location", hologram.location().serialize());
        data.save();
        render(hologram);
    }

    boolean remove(String id) {
        Hologram hologram = holograms.remove(id);
        if (hologram == null) {
            return false;
        }
        despawn(hologram);
        data.getYaml().set("holograms." + id, null);
        data.save();
        return true;
    }

    void refreshAll() {
        holograms.values().forEach(this::render);
    }

    private void render(Hologram hologram) {
        Location location = hologram.location().toLocation();
        if (location == null || !location.isChunkLoaded()) {
            return;
        }
        Component text = text(hologram.board());
        TextDisplay display = hologram.entity()[0];
        if (display == null || !display.isValid()) {
            display = location.getWorld().spawn(location, TextDisplay.class, entity -> {
                entity.setBillboard(Display.Billboard.CENTER);
                entity.setPersistent(false);
            });
            hologram.entity()[0] = display;
        }
        display.text(text);
    }

    private Component text(Board board) {
        int size = Math.max(1, plugin.getConf().integer("leaderboard-hologram.size", 10));
        Component text = Text.component(board.getTitle() + " &7ʟᴇᴀᴅᴇʀʙᴏᴀʀᴅ");
        List<StatsModule.Ranked> top = module.top(board);
        for (int i = 0; i < size; i++) {
            text = text.append(Component.newline());
            if (i < top.size()) {
                StatsModule.Ranked entry = top.get(i);
                text = text.append(Text.component("#FFD700#" + (i + 1) + " &f" + entry.name() + " &7- #00FC88" + board.format(entry.value())));
            } else {
                text = text.append(Text.component("#FFD700#" + (i + 1) + " &7---"));
            }
        }
        return text;
    }

    private void despawn(Hologram hologram) {
        TextDisplay display = hologram.entity()[0];
        if (display != null && display.isValid()) {
            display.remove();
        }
        hologram.entity()[0] = null;
    }
}
