package gg.drak.opendonut.collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class CollectionCatalogTest {
    @Test
    void clayIsAMiningCollectionFedByBreakingClayBlocks() {
        assertEquals("clay", CollectionCatalog.getBlocks().get(Material.CLAY));
        assertEquals(CollectionCategory.MINING, CollectionCatalog.get("clay").category());
        assertNull(CollectionCatalog.getFish().get(Material.CLAY_BALL));
        assertNull(CollectionCatalog.getFish().get(Material.CLAY));
    }

    @Test
    void statCollectionsAreMiscellaneous() {
        assertEquals(8, CollectionCatalog.getStats().size());
        for (String id : CollectionCatalog.getStats().keySet()) {
            assertEquals(CollectionCategory.MISCELLANEOUS, CollectionCatalog.get(id).category(), id);
        }
        assertEquals(CollectionCatalog.getStats().size(), CollectionCatalog.in(CollectionCategory.MISCELLANEOUS).size());
    }

    @Test
    void everySourceFeedsADefinedCollection() {
        for (var source : new java.util.Map[]{CollectionCatalog.getBlocks(), CollectionCatalog.getDrops(),
                CollectionCatalog.getFish(), CollectionCatalog.getBuckets()}) {
            for (Object id : source.values()) {
                assertNotNull(CollectionCatalog.get((String) id), "no collection " + id);
            }
        }
    }

    @Test
    void tiersCountCompletedLevels() {
        CollectionDefinition wheat = CollectionCatalog.get("wheat");
        assertEquals(0, wheat.tier(49));
        assertEquals(1, wheat.tier(50));
        assertEquals(10, wheat.tier(50_000));
        assertEquals(100, wheat.next(60));
        assertEquals(50_000, wheat.next(99_999));
    }
}
