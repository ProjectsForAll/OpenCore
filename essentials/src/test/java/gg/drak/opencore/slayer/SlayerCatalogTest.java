package gg.drak.opencore.slayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.Test;

class SlayerCatalogTest {
    @Test
    void everyLivingMobHasATrack() {
        for (EntityType type : EntityType.values()) {
            Class<?> entity = type.getEntityClass();
            if (entity == null || !LivingEntity.class.isAssignableFrom(entity) || SlayerCatalog.EXCLUDED.contains(type)) {
                continue;
            }
            assertNotNull(SlayerCatalog.get(type), "no slayer track for " + type);
        }
    }

    @Test
    void excludedTypesHaveNoTrack() {
        for (EntityType type : SlayerCatalog.EXCLUDED) {
            assertEquals(null, SlayerCatalog.get(type), type.name());
        }
    }

    @Test
    void requestedCategoryPlacements() {
        assertEquals(SlayerCategory.MONSTERS, SlayerCatalog.get(EntityType.SPIDER).category());
        assertEquals(SlayerCategory.PASSIVE, SlayerCatalog.get(EntityType.IRON_GOLEM).category());
        assertEquals(SlayerCategory.PASSIVE, SlayerCatalog.get("snow_golem").category());
        assertEquals(SlayerCategory.BOSSES, SlayerCatalog.get(EntityType.ENDER_DRAGON).category());
        assertEquals(SlayerCategory.NETHER, SlayerCatalog.get(EntityType.BLAZE).category());
        assertEquals(SlayerCategory.AQUATIC, SlayerCatalog.get(EntityType.DOLPHIN).category());
        assertEquals(SlayerCategory.PETS, SlayerCatalog.get(EntityType.WOLF).category());
    }

    @Test
    void idsAreVanillaIdsAndEveryCategoryHasMobs() {
        assertEquals("zombified_piglin", SlayerCatalog.get(EntityType.ZOMBIFIED_PIGLIN).id());
        assertEquals("Zombified Piglin", SlayerCatalog.get("ZOMBIFIED_PIGLIN").displayName());
        for (SlayerCategory category : SlayerCategory.values()) {
            if (category != SlayerCategory.MYTHIC) {
                assertTrue(!SlayerCatalog.in(category).isEmpty(), category.name());
            }
        }
    }

    @Test
    void mythicTracksLoadFromConfig() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(String.join("\n",
                "tracks:",
                "  skeleton_king:",
                "    mobs: [SkeletonKing, SkeletonKingEnraged]",
                "    icon: WITHER_SKELETON_SKULL",
                "    category: bosses",
                "  goblin:",
                "    mobs: [Goblin, skeletonking]",
                "    tiers: [5, 20, 3]",
                "  zombie:",
                "    mobs: [FakeZombie]",
                "  empty:",
                "    mobs: []"));
        List<String> warnings = new ArrayList<>();
        try {
            assertEquals(2, SlayerCatalog.loadMythic(yaml.getConfigurationSection("tracks"), warnings::add));
            SlayerDefinition king = SlayerCatalog.getMythic("skeletonkingENRAGED");
            assertNotNull(king);
            assertEquals("skeleton_king", king.id());
            assertEquals("Skeleton King", king.displayName());
            assertEquals(SlayerCategory.BOSSES, king.category());
            assertEquals(Material.WITHER_SKELETON_SKULL, king.icon());
            assertNull(king.type());
            assertEquals(1, king.tier(1));
            assertSame(king, SlayerCatalog.get("skeleton_king"));
            assertTrue(SlayerCatalog.in(SlayerCategory.BOSSES).contains(king));

            SlayerDefinition goblin = SlayerCatalog.getMythic("goblin");
            assertEquals(SlayerCategory.MYTHIC, goblin.category());
            assertEquals(Material.SPAWNER, goblin.icon());
            assertEquals(0, goblin.tier(9));
            assertSame(king, SlayerCatalog.getMythic("SkeletonKing"));
            assertTrue(SlayerCatalog.categories().contains(SlayerCategory.MYTHIC));

            assertEquals(EntityType.ZOMBIE, SlayerCatalog.get("zombie").type());
            assertNull(SlayerCatalog.getMythic("FakeZombie"));
            assertEquals(4, warnings.size(), warnings.toString());
        } finally {
            SlayerCatalog.loadMythic(null, warnings::add);
        }
        assertNull(SlayerCatalog.get("skeleton_king"));
        assertNull(SlayerCatalog.getMythic("goblin"));
        assertTrue(!SlayerCatalog.in(SlayerCategory.BOSSES).isEmpty());
        assertTrue(!SlayerCatalog.categories().contains(SlayerCategory.MYTHIC));
    }

    @Test
    void bossesLevelSooner() {
        SlayerDefinition dragon = SlayerCatalog.get(EntityType.ENDER_DRAGON);
        assertEquals(1, dragon.tier(1));
        SlayerDefinition zombie = SlayerCatalog.get(EntityType.ZOMBIE);
        assertEquals(0, zombie.tier(9));
        assertEquals(1, zombie.tier(10));
        assertEquals(10, zombie.tier(25_000));
        assertEquals(50, zombie.next(10));
    }
}
