package gg.drak.opendonut.collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** The shipped {@code collections.daily} and {@code collections.shop} settings, and the daily draw. */
class CollectionsConfigTest {
    private static final YamlConfiguration CONFIG =
            YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
    private static final java.util.Set<String> NEWER =
            java.util.Set.of("FLOW_ARMOR_TRIM_SMITHING_TEMPLATE", "BOLT_ARMOR_TRIM_SMITHING_TEMPLATE");

    @Test
    void everyDailyPoolEntryIsACollection() {
        ConfigurationSection pool = CONFIG.getConfigurationSection("collections.daily.pool");
        assertNotNull(pool);
        assertTrue(pool.getKeys(false).size() >= CONFIG.getInt("collections.daily.count"));
        for (String id : pool.getKeys(false)) {
            assertNotNull(CollectionCatalog.get(id), "no collection " + id);
            assertTrue(pool.getLong(id + ".amount") > 0, id);
        }
    }

    @Test
    void everyShopItemIsAMaterialAndNoNetheriteUpgrade() {
        ConfigurationSection items = CONFIG.getConfigurationSection("collections.shop.items");
        assertNotNull(items);
        for (String id : items.getKeys(false)) {
            String name = items.getString(id + ".material");
            Material material = Material.matchMaterial(name);
            if (material == null) {
                // 1.21 trims are missing from the 1.20.1 API this compiles against; the shop skips them there.
                assertTrue(NEWER.contains(name), id + ": " + name);
                continue;
            }
            assertNotEquals(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, material, id);
            assertTrue(items.getLong(id + ".price") > 0, id);
        }
        assertEquals(5, items.getLong("experience-bottle.price"));
        assertEquals(200, items.getLong("sniffer-egg.price"));
        assertEquals(5, CONFIG.getLong("collections.shop.points-per-money"));
    }

    @Test
    void dailyDrawIsDistinctAndStablePerDay() {
        List<DailyCollections.Goal> pool = new ArrayList<>();
        for (CollectionDefinition definition : CollectionCatalog.getDefinitions().values()) {
            pool.add(new DailyCollections.Goal(definition.id(), definition, 10L, definition.displayName()));
        }
        List<DailyCollections.Goal> first = DailyCollections.draw(pool, 10, 20_000L);
        assertEquals(10, first.size());
        assertEquals(10, new HashSet<>(first.stream().map(DailyCollections.Goal::id).toList()).size());
        assertEquals(first, DailyCollections.draw(pool, 10, 20_000L));
        assertFalse(first.equals(DailyCollections.draw(pool, 10, 20_001L)));
        assertEquals(3, DailyCollections.draw(pool.subList(0, 3), 10, 1L).size());
    }
}
