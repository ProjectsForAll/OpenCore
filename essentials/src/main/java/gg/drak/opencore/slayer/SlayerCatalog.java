package gg.drak.opencore.slayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

/**
 * Every mob a player can slay, grouped into {@link SlayerCategory categories}. A vanilla track's
 * id is the entity's vanilla id ({@code zombie}, {@code ender_dragon}). MythicMobs tracks come
 * from {@code slayer.mythic-mobs.tracks} and are replaced by {@link #loadMythic}.
 */
@UtilityClass
public class SlayerCatalog {
    /** Levels complete at these kill counts for every mob but the bosses. */
    public static final long[] DEFAULT_TIERS = {10L, 50L, 100L, 250L, 500L, 1_000L, 2_500L, 5_000L, 10_000L, 25_000L};
    /** Bosses take far longer to find and kill, so their levels come much sooner. */
    public static final long[] BOSS_TIERS = {1L, 3L, 5L, 10L, 25L, 50L, 100L, 250L, 500L, 1_000L};

    /**
     * Living entity types that are not mobs a player slays: players themselves and
     * decorative bodies.
     */
    public static final Set<EntityType> EXCLUDED = Collections.unmodifiableSet(types("player", "armor_stand", "mannequin"));

    @Getter
    private static final Map<String, SlayerDefinition> definitions = new LinkedHashMap<>();
    @Getter
    private static final Map<EntityType, SlayerDefinition> byType = new EnumMap<>(EntityType.class);
    private static final Map<SlayerCategory, List<SlayerDefinition>> byCategory = new EnumMap<>(SlayerCategory.class);
    /** MythicMobs internal names, lower-cased, to the track their kills count toward. */
    private static final Map<String, SlayerDefinition> byMythic = new LinkedHashMap<>();
    private static final Pattern TRACK_ID = Pattern.compile("[a-z0-9_]{1,64}");

    static {
        for (SlayerCategory category : SlayerCategory.values()) {
            byCategory.put(category, new ArrayList<>());
        }
        // Spider sits with the monsters even though it is neutral by day.
        define(SlayerCategory.MONSTERS, "zombie", "husk", "zombie_villager", "skeleton", "stray", "bogged", "parched",
                "creeper", "spider", "cave_spider", "enderman", "endermite", "silverfish", "slime", "sulfur_cube", "witch",
                "phantom", "shulker", "breeze", "creaking", "pillager", "vindicator", "evoker", "vex", "ravager",
                "illusioner");
        define(SlayerCategory.NETHER, "blaze", "ghast", "magma_cube", "piglin", "piglin_brute", "zombified_piglin",
                "hoglin", "zoglin", "strider", "wither_skeleton");
        define(SlayerCategory.AQUATIC, "cod", "salmon", "pufferfish", "tropical_fish", "squid", "glow_squid", "dolphin",
                "turtle", "axolotl", "tadpole", "guardian", "drowned", "nautilus", "zombie_nautilus");
        // Iron and snow golems are built by players and never attack them unprovoked.
        define(SlayerCategory.PASSIVE, "chicken", "cow", "mooshroom", "pig", "sheep", "rabbit", "bat", "bee", "fox",
                "ocelot", "panda", "polar_bear", "goat", "frog", "sniffer", "armadillo", "allay", "villager",
                "wandering_trader", "iron_golem", "snow_golem", "copper_golem");
        // Mobs a player can tame or ride.
        define(SlayerCategory.PETS, "wolf", "cat", "parrot", "horse", "donkey", "mule", "llama", "trader_llama", "camel",
                "camel_husk", "skeleton_horse", "zombie_horse", "happy_ghast");
        define(SlayerCategory.BOSSES, "ender_dragon", "wither", "warden", "elder_guardian", "giant");
    }

    /**
     * The entity types with these vanilla ids that this server has. Mobs from newer
     * Minecraft versions are skipped on older servers.
     */
    private static Set<EntityType> types(String... ids) {
        Map<String, EntityType> known = new java.util.HashMap<>();
        for (EntityType type : EntityType.values()) {
            if (type != EntityType.UNKNOWN) {
                known.put(id(type), type);
            }
        }
        Set<EntityType> types = new java.util.LinkedHashSet<>();
        for (String id : ids) {
            EntityType type = known.get(id);
            if (type != null) {
                types.add(type);
            }
        }
        return types;
    }

    /** The vanilla id, which stays the same where Bukkit's constant names differ between versions. */
    static String id(EntityType type) {
        return type.getKey().getKey();
    }

    private static void define(SlayerCategory category, String... ids) {
        long[] tiers = category == SlayerCategory.BOSSES ? BOSS_TIERS : DEFAULT_TIERS;
        for (EntityType type : types(ids)) {
            String id = id(type);
            SlayerDefinition definition = new SlayerDefinition(id, category, type, icon(type), displayName(type), tiers);
            definitions.put(id, definition);
            byType.put(type, definition);
            byCategory.get(category).add(definition);
        }
    }

    /** The mob's spawn egg, or a stand-in for the few mobs without one. */
    static Material icon(EntityType type) {
        Material egg = Material.matchMaterial(id(type) + "_spawn_egg");
        if (egg != null) {
            return egg;
        }
        return switch (type) {
            case ENDER_DRAGON -> Material.DRAGON_HEAD;
            case WITHER -> Material.WITHER_SKELETON_SKULL;
            case GIANT -> Material.ZOMBIE_HEAD;
            case ILLUSIONER -> Material.BOW;
            default -> Material.SKELETON_SKULL;
        };
    }

    /** {@code ZOMBIFIED_PIGLIN} as "Zombified Piglin". */
    static String displayName(EntityType type) {
        return displayName(id(type));
    }

    /** {@code skeleton_king} as "Skeleton King". */
    static String displayName(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    public static SlayerDefinition get(String id) {
        return id == null ? null : definitions.get(id.toLowerCase(Locale.ROOT));
    }

    public static SlayerDefinition get(EntityType type) {
        return type == null ? null : byType.get(type);
    }

    public static List<SlayerDefinition> in(SlayerCategory category) {
        return Collections.unmodifiableList(byCategory.get(category));
    }

    /** The categories that have at least one track, in menu order. */
    public static List<SlayerCategory> categories() {
        List<SlayerCategory> shown = new ArrayList<>();
        for (SlayerCategory category : SlayerCategory.values()) {
            if (!byCategory.get(category).isEmpty()) {
                shown.add(category);
            }
        }
        return shown;
    }

    /** The track a MythicMobs mob's kills count toward, by its internal name (any case); null when none. */
    public static SlayerDefinition getMythic(String mythicType) {
        return mythicType == null ? null : byMythic.get(mythicType.toLowerCase(Locale.ROOT));
    }

    /**
     * Replaces the MythicMobs tracks with the ones in {@code tracks}, where each key is a track
     * id and each value holds {@code mobs} (MythicMobs internal names), and optionally
     * {@code name}, {@code icon}, {@code category} and {@code tiers}. A track without valid mobs,
     * or whose id is taken, is skipped with a message to {@code warn}.
     *
     * @return the number of tracks loaded
     */
    public static int loadMythic(ConfigurationSection tracks, Consumer<String> warn) {
        for (SlayerDefinition old : byMythic.values()) {
            definitions.remove(old.id());
            byCategory.get(old.category()).remove(old);
        }
        byMythic.clear();
        if (tracks == null) {
            return 0;
        }
        int loaded = 0;
        for (String key : tracks.getKeys(false)) {
            ConfigurationSection track = tracks.getConfigurationSection(key);
            String id = key.toLowerCase(Locale.ROOT);
            if (track == null) {
                warn.accept("slayer.mythic-mobs.tracks." + key + " is not a section; skipped.");
                continue;
            }
            if (!TRACK_ID.matcher(id).matches()) {
                warn.accept("Slayer track id '" + key + "' may only hold letters, digits and _; skipped.");
                continue;
            }
            if (definitions.containsKey(id)) {
                warn.accept("Slayer track id '" + key + "' is already taken; skipped.");
                continue;
            }
            List<String> mobs = new ArrayList<>();
            for (String mob : track.getStringList("mobs")) {
                String name = mob.trim().toLowerCase(Locale.ROOT);
                if (name.isEmpty() || mobs.contains(name)) {
                    continue;
                }
                if (byMythic.containsKey(name)) {
                    warn.accept("MythicMobs mob '" + mob + "' already counts toward slayer track '"
                            + byMythic.get(name).id() + "'; left out of '" + id + "'.");
                    continue;
                }
                mobs.add(name);
            }
            if (mobs.isEmpty()) {
                warn.accept("Slayer track '" + key + "' lists no MythicMobs mobs under 'mobs'; skipped.");
                continue;
            }
            SlayerCategory category = SlayerCategory.MYTHIC;
            String rawCategory = track.getString("category");
            if (rawCategory != null) {
                category = categoryById(rawCategory);
                if (category == null) {
                    warn.accept("Slayer track '" + key + "' has unknown category '" + rawCategory + "'; using mythic.");
                    category = SlayerCategory.MYTHIC;
                }
            }
            Material icon = Material.SPAWNER;
            String rawIcon = track.getString("icon");
            if (rawIcon != null) {
                Material matched = Material.matchMaterial(rawIcon);
                if (matched != null && matched.isItem() && !matched.isAir()) {
                    icon = matched;
                } else {
                    warn.accept("Slayer track '" + key + "' has unknown item '" + rawIcon + "' as icon; using a spawner.");
                }
            }
            long[] tiers = tiers(track.getLongList("tiers"));
            if (tiers == null) {
                if (track.contains("tiers")) {
                    warn.accept("Slayer track '" + key + "' needs ascending, positive tiers; using the defaults.");
                }
                tiers = category == SlayerCategory.BOSSES ? BOSS_TIERS : DEFAULT_TIERS;
            }
            String name = track.getString("name", displayName(id));
            SlayerDefinition definition = new SlayerDefinition(id, category, null, icon, name, tiers);
            definitions.put(id, definition);
            byCategory.get(category).add(definition);
            for (String mob : mobs) {
                byMythic.put(mob, definition);
            }
            loaded++;
        }
        return loaded;
    }

    /** Ascending positive kill counts, or null when the list is empty or not ascending. */
    private static long[] tiers(List<Long> raw) {
        if (raw.isEmpty()) {
            return null;
        }
        long[] tiers = new long[raw.size()];
        long previous = 0L;
        for (int i = 0; i < tiers.length; i++) {
            long value = raw.get(i);
            if (value <= previous) {
                return null;
            }
            tiers[i] = value;
            previous = value;
        }
        return tiers;
    }

    /** Matches a category's id or enum name, any case, without reading {@code messages.yml}. */
    private static SlayerCategory categoryById(String raw) {
        for (SlayerCategory category : SlayerCategory.values()) {
            if (category.name().equalsIgnoreCase(raw.trim())) {
                return category;
            }
        }
        return null;
    }
}
