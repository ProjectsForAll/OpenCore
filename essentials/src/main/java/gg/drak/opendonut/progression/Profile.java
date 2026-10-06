package gg.drak.opendonut.progression;

import java.util.Map;
import java.util.UUID;

/**
 * A player's progression at one moment: each category's amount and each skill's XP.
 * Weighted totals and stars are derived by {@link ProgressionModule}, so they always use
 * the current weights.
 */
public record Profile(UUID uuid, String name, Map<ProgressionStat, Double> stats, Map<Skill, Double> skills) {
    public double amount(ProgressionStat stat) {
        return stats.getOrDefault(stat, 0.0D);
    }

    public double skillXp(Skill skill) {
        return skills.getOrDefault(skill, 0.0D);
    }
}
