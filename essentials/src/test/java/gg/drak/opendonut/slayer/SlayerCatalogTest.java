package gg.drak.opendonut.slayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertEquals(SlayerCategory.PASSIVE, SlayerCatalog.get(EntityType.SNOW_GOLEM).category());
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
            assertTrue(!SlayerCatalog.in(category).isEmpty(), category.name());
        }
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
