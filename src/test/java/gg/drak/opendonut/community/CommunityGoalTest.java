package gg.drak.opendonut.community;

import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommunityGoalTest {
   private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000001");
   private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-000000000002");

   @Test
   void miningGoalOnlyScoresWhileRunningAndRanksPlayers() {
      CommunityGoal goal = new CommunityGoal(
         "ore", CommunityGoalType.MINING, CommunityGoalStatus.DRAFT, 1L, 0L, 0L
      );
      goal.setPointRule("stone", 5L);
      goal.setPointRule("cobblestone", 2L);

      assertFalse(goal.addPoints(FIRST, "First", 5L));
      assertEquals(5L, goal.pointValue("stone"));
      assertEquals(2L, goal.pointValue("cobblestone"));
      assertEquals(0L, goal.pointValue("dirt"));
      assertTrue(goal.start(2L));
      assertTrue(goal.addPoints(FIRST, "First", 5L));
      assertTrue(goal.addPoints(SECOND, "Second", 15L));

      assertEquals(SECOND, goal.leaderboard(10).get(0).uuid());
      assertEquals(15.0D, goal.leaderboard(10).get(0).score());
   }

   @Test
   void onlyTheMatchingGoalTargetCanBeConfigured() {
      CommunityGoal goal = new CommunityGoal(
         "mobs", CommunityGoalType.KILLING, CommunityGoalStatus.DRAFT, 1L, 0L, 0L
      );

      assertFalse(goal.setPointRule("block", 1L));
      assertTrue(goal.setPointRule("zombie", 2L));
      assertTrue(goal.start(2L));
      assertFalse(goal.start(3L));
   }

   @Test
   void timedGoalsKeepTheirScheduledEndAndDurationsSupportUnits() {
      CommunityGoal goal = new CommunityGoal(
         "timed", CommunityGoalType.MINING, CommunityGoalStatus.DRAFT, 1L, 0L, 0L
      );
      goal.setPointRule("stone", 1L);

      assertTrue(goal.start(100L, 200L));
      assertEquals(200L, goal.timedEndAt());
      assertEquals(10L * 24L * 60L * 60L * 1_000L, CommunityGoalsService.parseDurationMillis("10d"));
      assertEquals(0L, CommunityGoalsService.parseDurationMillis("0d"));
   }

   @Test
   void placedBlocksCreateDebtBeforeBreaksCanAwardPoints() {
      CommunityGoal goal = new CommunityGoal(
         "anti-exploit", CommunityGoalType.MINING, CommunityGoalStatus.DRAFT, 1L, 0L, 0L
      );
      goal.setPointRule("stone", 10L);
      assertTrue(goal.start(2L));

      assertTrue(goal.recordMiningPlace(FIRST, "First", "stone", 10L));
      assertTrue(goal.recordMiningBreak(FIRST, "First", "stone", 10L));
      assertTrue(goal.leaderboard(10).isEmpty());
      assertTrue(goal.recordMiningBreak(FIRST, "First", "stone", 10L));
      assertEquals(10.0D, goal.leaderboard(10).get(0).score());
      assertTrue(goal.recordMiningPlace(FIRST, "First", "stone", 10L));
      assertTrue(goal.leaderboard(10).isEmpty());
   }

   @Test
   void combinedGoalsKeepMiningAndKillingRulesSeparate() {
      CommunityGoal goal = new CommunityGoal(
         "combined", CommunityGoalType.BOTH, CommunityGoalStatus.DRAFT, 1L, 0L, 0L
      );

      assertTrue(goal.setPointRule(CommunityGoalType.MINING, "stone", 10L));
      assertTrue(goal.setPointRule(CommunityGoalType.KILLING, "zombie", 25L));
      assertEquals(10L, goal.pointValue(CommunityGoalType.MINING, "stone"));
      assertEquals(25L, goal.pointValue(CommunityGoalType.KILLING, "zombie"));
      assertEquals(0L, goal.pointValue(CommunityGoalType.MINING, "dirt"));
   }
}
