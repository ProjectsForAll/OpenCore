package gg.drak.opendonut.collections;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CollectionsListenerTest {
   @Test
   void clayFishingAcceptsBothVanillaAndBlockItemForms() {
      assertEquals("clay", CollectionsListener.fishCollections().get(Material.CLAY_BALL));
      assertEquals("clay", CollectionsListener.fishCollections().get(Material.CLAY));
   }
}
