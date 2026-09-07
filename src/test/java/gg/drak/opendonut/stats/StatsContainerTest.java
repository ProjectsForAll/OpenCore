package gg.drak.opendonut.stats;

import gg.drak.opendonut.progression.ProgressionStatType;
import gg.drak.opendonut.progression.SkillType;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatsContainerTest {
   private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

   @Test
   void readThroughValuesDoNotMakeTheContainerDirty() {
      StatsContainer container = new StatsContainer(PLAYER_ID, "Tester");
      container.setProgression(ProgressionStatType.CHAT_MESSAGES, 7.0D);
      container.setCollection("diamond", 3L);
      container.markClean();

      container.applyProgressionReadThrough(
         Map.of(
            ProgressionStatType.CHAT_MESSAGES, 99.0D,
            ProgressionStatType.KILLS, 42.0D
         ),
         true
      );
      container.applyCollectionsReadThrough(Map.of("diamond", 99L));

      assertEquals(7.0D, container.getProgression(ProgressionStatType.CHAT_MESSAGES));
      assertEquals(42.0D, container.getProgression(ProgressionStatType.KILLS));
      assertEquals(99L, container.getCollection("diamond"));
      assertFalse(container.isDirty());
   }

   @Test
   void invalidProgressionInputsAreIgnoredOrClamped() {
      StatsContainer container = new StatsContainer(PLAYER_ID, "Tester");
      container.markClean();

      container.setProgression(ProgressionStatType.KILLS, Double.NaN);
      container.setSkillXp(SkillType.MINING, Double.POSITIVE_INFINITY);
      container.addProgression(ProgressionStatType.KILLS, Double.NaN);
      container.addSkillXp(SkillType.MINING, Double.NEGATIVE_INFINITY);

      assertEquals(0.0D, container.getProgression(ProgressionStatType.KILLS));
      assertEquals(0.0D, container.getSkillXp(SkillType.MINING));
      assertFalse(container.isDirty());
   }

   @Test
   void finiteAdditionsCannotOverflowToInfinity() {
      StatsContainer container = new StatsContainer(PLAYER_ID, "Tester");
      container.setProgression(ProgressionStatType.KILLS, Double.MAX_VALUE);
      container.setSkillXp(SkillType.MINING, Double.MAX_VALUE);
      container.markClean();

      container.addProgression(ProgressionStatType.KILLS, Double.MAX_VALUE);
      container.addSkillXp(SkillType.MINING, Double.MAX_VALUE);

      assertEquals(Double.MAX_VALUE, container.getProgression(ProgressionStatType.KILLS));
      assertEquals(Double.MAX_VALUE, container.getSkillXp(SkillType.MINING));
      assertTrue(Double.isFinite(container.getProgression(ProgressionStatType.KILLS)));
      assertTrue(Double.isFinite(container.getSkillXp(SkillType.MINING)));
   }

   @Test
   void starBaselineIsCachedAndMarkedForPersistence() {
      StatsContainer container = new StatsContainer(PLAYER_ID, "Tester");
      container.markClean();

      container.setLastStarLevel(7L);

      assertEquals(7L, container.getLastStarLevel());
      assertTrue(container.isDirty());
   }
}
