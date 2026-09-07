package gg.drak.opendonut.stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatsRegistryTest {
   @Test
   void cleanContainersAreSkippedUnlessAReadThroughDomainIsForced() {
      assertFalse(StatsRegistry.shouldPersist(false, false, false));
      assertTrue(StatsRegistry.shouldPersist(false, true, false));
      assertTrue(StatsRegistry.shouldPersist(false, false, true));
      assertTrue(StatsRegistry.shouldPersist(true, false, false));
   }

   @Test
   void starAnnouncementsUseOnlyTheNewLevel() {
      assertTrue(PlayerStatsMiddleware.shouldAnnounceStarUp(0L, 7L));
      assertTrue(PlayerStatsMiddleware.shouldAnnounceStarUp(7L, 8L));
      assertFalse(PlayerStatsMiddleware.shouldAnnounceStarUp(-1L, 7L));
      assertFalse(PlayerStatsMiddleware.shouldAnnounceStarUp(7L, 7L));
      assertFalse(PlayerStatsMiddleware.shouldAnnounceStarUp(8L, 7L));
   }
}
