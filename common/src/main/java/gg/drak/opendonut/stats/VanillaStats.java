package gg.drak.opendonut.stats;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

/**
 * One player's vanilla statistics: the server's own record of what they have mined, used,
 * crafted, picked up and dropped, and its custom counters (playtime, jumps, distances...).
 *
 * <p>An online player's figures are read live through the Bukkit API, since their stats file
 * is only written on save. An offline player's figures come from
 * {@code <world>/players/stats/<uuid>.json} (or {@code <world>/stats/} on worlds older than
 * 26.1), parsed once, because Bukkit's offline {@code getStatistic} re-reads that file on
 * every call. The file uses vanilla ids, which differ from Bukkit's {@link Statistic} names
 * ({@code play_time} is {@link Statistic#PLAY_ONE_MINUTE}), so both are mapped here.
 */
public abstract class VanillaStats {
    /** Statistics counted per block or item. */
    @Getter
    @RequiredArgsConstructor
    public enum Typed {
        MINED("minecraft:mined", Statistic.MINE_BLOCK, true),
        USED("minecraft:used", Statistic.USE_ITEM, false),
        CRAFTED("minecraft:crafted", Statistic.CRAFT_ITEM, false),
        PICKED_UP("minecraft:picked_up", Statistic.PICKUP, false),
        DROPPED("minecraft:dropped", Statistic.DROP, false);

        private final String section;
        private final Statistic statistic;
        /** Whether the statistic is kept per block rather than per item. */
        private final boolean blocks;
    }

    /** Untyped counters from the {@code minecraft:custom} section. */
    @Getter
    @RequiredArgsConstructor
    public enum Custom {
        PLAY_TIME("play_time", Statistic.PLAY_ONE_MINUTE),
        JUMP("jump", Statistic.JUMP),
        WALK_ONE_CM("walk_one_cm", Statistic.WALK_ONE_CM),
        SPRINT_ONE_CM("sprint_one_cm", Statistic.SPRINT_ONE_CM),
        SWIM_ONE_CM("swim_one_cm", Statistic.SWIM_ONE_CM),
        AVIATE_ONE_CM("aviate_one_cm", Statistic.AVIATE_ONE_CM),
        FLY_ONE_CM("fly_one_cm", Statistic.FLY_ONE_CM),
        CROUCH_ONE_CM("crouch_one_cm", Statistic.CROUCH_ONE_CM),
        PLAYER_KILLS("player_kills", Statistic.PLAYER_KILLS),
        MOB_KILLS("mob_kills", Statistic.MOB_KILLS),
        FISH_CAUGHT("fish_caught", Statistic.FISH_CAUGHT),
        ENCHANT_ITEM("enchant_item", Statistic.ITEM_ENCHANTED),
        DROP("drop", Statistic.DROP_COUNT),
        LEAVE_GAME("leave_game", Statistic.LEAVE_GAME);

        private final String id;
        private final Statistic statistic;
    }

    private static final List<Material> BLOCKS = Arrays.stream(Material.values())
            .filter(material -> !material.isLegacy() && !material.isAir() && material.isBlock()).toList();
    private static final List<Material> ITEMS = Arrays.stream(Material.values())
            .filter(material -> !material.isLegacy() && !material.isAir() && material.isItem()).toList();

    public abstract long get(Custom custom);

    public abstract long get(Typed typed, Material material);

    /** How many of {@code type} the player has killed ({@code minecraft:killed}). */
    public abstract long killed(EntityType type);

    /** The statistic summed over every block or item {@code filter} accepts. */
    public abstract long sum(Typed typed, Predicate<Material> filter);

    public long sum(Typed typed) {
        return sum(typed, material -> true);
    }

    /** Live figures for an online player. Main thread. */
    public static VanillaStats of(Player player) {
        return new Live(player);
    }

    /**
     * Figures saved in a player's stats file, or empty when the server has none for them.
     * Blocking; call off the main thread.
     */
    public static Optional<VanillaStats> read(UUID uuid) {
        File folder = folder();
        if (folder == null) {
            return Optional.empty();
        }
        File file = new File(folder, uuid + ".json");
        if (!file.isFile()) {
            return Optional.empty();
        }
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            return Optional.of(Saved.parse(JsonParser.parseReader(reader)));
        } catch (IOException | RuntimeException exception) {
            return Optional.empty();
        }
    }

    /** Every player the server keeps a stats file for. */
    public static List<UUID> savedPlayers() {
        File folder = folder();
        File[] files = folder == null ? null : folder.listFiles((dir, name) -> name.endsWith(".json"));
        if (files == null) {
            return List.of();
        }
        List<UUID> out = new ArrayList<>(files.length);
        for (File file : files) {
            try {
                out.add(UUID.fromString(file.getName().substring(0, file.getName().length() - ".json".length())));
            } catch (IllegalArgumentException ignored) {
                // Not a player's file.
            }
        }
        return out;
    }

    /**
     * The folder of the main world's stats files: {@code players/stats} from 26.1 on, else
     * {@code stats}. The main world's folder may be a dimension folder inside the save, so
     * its parents are searched too. Null when none exists.
     */
    public static File folder() {
        List<World> worlds = Bukkit.getWorlds();
        File dir = worlds.isEmpty() ? Bukkit.getWorldContainer() : worlds.get(0).getWorldFolder();
        for (int depth = 0; dir != null && depth < 5; depth++, dir = dir.getAbsoluteFile().getParentFile()) {
            for (String candidate : new String[]{"players/stats", "stats"}) {
                File folder = new File(dir, candidate);
                if (folder.isDirectory()) {
                    return folder;
                }
            }
        }
        return null;
    }

    private static List<Material> materials(Typed typed) {
        return typed.isBlocks() ? BLOCKS : ITEMS;
    }

    private static final class Live extends VanillaStats {
        private final Player player;

        private Live(Player player) {
            this.player = player;
        }

        @Override
        public long get(Custom custom) {
            try {
                return Math.max(0, player.getStatistic(custom.getStatistic()));
            } catch (RuntimeException exception) {
                return 0L;
            }
        }

        @Override
        public long get(Typed typed, Material material) {
            try {
                return Math.max(0, player.getStatistic(typed.getStatistic(), material));
            } catch (RuntimeException exception) {
                return 0L;
            }
        }

        @Override
        public long killed(EntityType type) {
            try {
                return Math.max(0, player.getStatistic(Statistic.KILL_ENTITY, type));
            } catch (RuntimeException exception) {
                return 0L;
            }
        }

        @Override
        public long sum(Typed typed, Predicate<Material> filter) {
            long total = 0;
            for (Material material : materials(typed)) {
                if (filter.test(material)) {
                    total += get(typed, material);
                }
            }
            return total;
        }
    }

    private static final class Saved extends VanillaStats {
        private final Map<Custom, Long> custom = new EnumMap<>(Custom.class);
        private final Map<Typed, Map<Material, Long>> typed = new EnumMap<>(Typed.class);
        private final Map<EntityType, Long> killed = new EnumMap<>(EntityType.class);

        static Saved parse(JsonElement root) {
            Saved saved = new Saved();
            JsonObject stats = root.isJsonObject() && root.getAsJsonObject().has("stats")
                    ? root.getAsJsonObject().getAsJsonObject("stats") : new JsonObject();
            JsonObject customs = section(stats, "minecraft:custom");
            for (Custom entry : Custom.values()) {
                JsonElement value = customs.get("minecraft:" + entry.getId());
                if (value != null && value.isJsonPrimitive()) {
                    saved.custom.put(entry, Math.max(0, value.getAsLong()));
                }
            }
            for (Typed entry : Typed.values()) {
                Map<Material, Long> counts = new HashMap<>();
                for (Map.Entry<String, JsonElement> value : section(stats, entry.getSection()).entrySet()) {
                    Material material = Material.matchMaterial(value.getKey().toLowerCase(Locale.ROOT));
                    if (material != null && value.getValue().isJsonPrimitive()) {
                        counts.merge(material, Math.max(0, value.getValue().getAsLong()), Long::sum);
                    }
                }
                saved.typed.put(entry, counts);
            }
            // Keys are vanilla entity ids ("minecraft:zombie"), which match EntityType's constant names.
            for (Map.Entry<String, JsonElement> value : section(stats, "minecraft:killed").entrySet()) {
                String key = value.getKey();
                String path = key.substring(key.indexOf(':') + 1).toUpperCase(Locale.ROOT);
                if (!value.getValue().isJsonPrimitive()) {
                    continue;
                }
                try {
                    saved.killed.merge(EntityType.valueOf(path), Math.max(0, value.getValue().getAsLong()), Long::sum);
                } catch (IllegalArgumentException ignored) {
                    // An entity this server version does not know.
                }
            }
            return saved;
        }

        private static JsonObject section(JsonObject stats, String key) {
            JsonElement section = stats.get(key);
            return section != null && section.isJsonObject() ? section.getAsJsonObject() : new JsonObject();
        }

        @Override
        public long get(Custom custom) {
            return this.custom.getOrDefault(custom, 0L);
        }

        @Override
        public long get(Typed typed, Material material) {
            return this.typed.getOrDefault(typed, Collections.emptyMap()).getOrDefault(material, 0L);
        }

        @Override
        public long killed(EntityType type) {
            return killed.getOrDefault(type, 0L);
        }

        @Override
        public long sum(Typed typed, Predicate<Material> filter) {
            long total = 0;
            for (Map.Entry<Material, Long> entry : this.typed.getOrDefault(typed, Collections.emptyMap()).entrySet()) {
                if (filter.test(entry.getKey())) {
                    total += entry.getValue();
                }
            }
            return total;
        }
    }
}
