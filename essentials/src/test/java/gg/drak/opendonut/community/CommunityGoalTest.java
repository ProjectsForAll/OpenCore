package gg.drak.opendonut.community;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CommunityGoalTest {
    private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static CommunityGoal draft(String id, CommunityGoalType type) {
        return new CommunityGoal(id, type, CommunityGoalStatus.DRAFT, 1L, 0L, 0L, 0L);
    }

    @Test
    void scoresOnlyWhileRunningAndRanksPlayers() {
        CommunityGoal goal = draft("ore", CommunityGoalType.MINING);
        assertTrue(goal.setRule(CommunityGoalType.MINING, "stone", 5L));
        assertTrue(goal.setRule(CommunityGoalType.MINING, "cobblestone", 2L));

        assertFalse(goal.addPoints(FIRST, "First", 5L));
        assertEquals(5L, goal.pointValue(CommunityGoalType.MINING, "stone"));
        assertEquals(2L, goal.pointValue(CommunityGoalType.MINING, "minecraft:cobblestone"));
        assertEquals(0L, goal.pointValue(CommunityGoalType.MINING, "dirt"));
        assertTrue(goal.start(2L, 0L));
        assertTrue(goal.addPoints(FIRST, "First", 5L));
        assertTrue(goal.addPoints(SECOND, "Second", 15L));

        assertEquals(SECOND, goal.leaderboard(10).get(0).uuid());
        assertEquals(15L, goal.leaderboard(10).get(0).points());
    }

    @Test
    void catchAllRuleCoversUnlistedTargets() {
        CommunityGoal goal = draft("all", CommunityGoalType.MINING);
        goal.setRule(CommunityGoalType.MINING, "block", 1L);
        goal.setRule(CommunityGoalType.MINING, "diamond_ore", 50L);

        assertEquals(1L, goal.pointValue(CommunityGoalType.MINING, "dirt"));
        assertEquals(50L, goal.pointValue(CommunityGoalType.MINING, "diamond_ore"));
    }

    @Test
    void goalsOnlyAcceptTheirOwnKindAndStartOnce() {
        CommunityGoal goal = draft("mobs", CommunityGoalType.KILLING);

        assertFalse(goal.setRule(CommunityGoalType.MINING, "stone", 1L));
        assertFalse(goal.start(2L, 0L));
        assertTrue(goal.setRule(CommunityGoalType.KILLING, "zombie", 2L));
        assertTrue(goal.start(2L, 0L));
        assertFalse(goal.start(3L, 0L));
    }

    @Test
    void timedGoalsKeepTheirEndAndRejectPastEnds() {
        CommunityGoal goal = draft("timed", CommunityGoalType.MINING);
        goal.setRule(CommunityGoalType.MINING, "stone", 1L);

        assertFalse(goal.start(100L, 50L));
        assertTrue(goal.start(100L, 200L));
        assertEquals(200L, goal.getTimedEndAt());
        assertTrue(goal.finish(300L));
        assertFalse(goal.cancel(400L));
    }

    @Test
    void placedBlocksCreateDebtBeforeBreaksScore() {
        CommunityGoal goal = draft("anti-exploit", CommunityGoalType.MINING);
        goal.setRule(CommunityGoalType.MINING, "stone", 10L);
        goal.start(2L, 0L);

        assertTrue(goal.recordPlace(FIRST, "First", "stone", 10L));
        assertTrue(goal.recordBreak(FIRST, "First", "stone", 10L));
        assertTrue(goal.leaderboard(10).isEmpty());
        assertTrue(goal.recordBreak(FIRST, "First", "stone", 10L));
        assertEquals(10L, goal.leaderboard(10).get(0).points());
        assertTrue(goal.recordPlace(FIRST, "First", "stone", 10L));
        assertTrue(goal.leaderboard(10).isEmpty());
    }

    @Test
    void combinedGoalsKeepMiningAndKillingRulesApart() {
        CommunityGoal goal = draft("combined", CommunityGoalType.BOTH);

        assertTrue(goal.setRule(CommunityGoalType.MINING, "stone", 10L));
        assertTrue(goal.setRule(CommunityGoalType.KILLING, "zombie", 25L));
        assertEquals(10L, goal.pointValue(CommunityGoalType.MINING, "stone"));
        assertEquals(25L, goal.pointValue(CommunityGoalType.KILLING, "zombie"));
        assertEquals(0L, goal.pointValue(CommunityGoalType.KILLING, "stone"));
        assertEquals(new CommunityGoal.Rule(CommunityGoalType.MINING, "stone"), goal.decode("block:stone"));
    }

    @Test
    void drainingReportsChangedRowsOnce() {
        CommunityGoal goal = draft("dirty", CommunityGoalType.MINING);
        goal.setRule(CommunityGoalType.MINING, "stone", 3L);
        goal.start(2L, 0L);
        goal.recordBreak(FIRST, "First", "stone", 3L);

        assertEquals(1, goal.drainScores().size());
        assertEquals(1, goal.drainBalances().size());
        assertTrue(goal.drainScores().isEmpty());
        assertTrue(goal.forget(FIRST));
        assertEquals(0L, goal.score(FIRST));
    }
}
