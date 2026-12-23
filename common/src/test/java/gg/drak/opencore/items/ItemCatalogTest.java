package gg.drak.opencore.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ItemCatalogTest {
    private static final List<String> IDS = List.of("brick", "create:brass_ingot", "create:wrench", "stone");

    @Test
    void emptyInputListsEverything() {
        assertEquals(IDS, ItemCatalog.matching(IDS, ""));
    }

    @Test
    void moddedItemsMatchWithOrWithoutNamespace() {
        assertEquals(List.of("create:brass_ingot", "create:wrench"), ItemCatalog.matching(IDS, "create:"));
        assertEquals(List.of("brick", "create:brass_ingot"), ItemCatalog.matching(IDS, "BR"));
    }

    @Test
    void minecraftNamespaceListsOnlyVanillaItems() {
        assertEquals(List.of("minecraft:brick"), ItemCatalog.matching(IDS, "minecraft:br"));
    }
}
