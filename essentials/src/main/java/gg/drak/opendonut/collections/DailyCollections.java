package gg.drak.opendonut.collections;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.util.Numbers;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.bukkit.configuration.ConfigurationSection;

/**
 * The daily collection goals: {@code collections.daily.count} goals drawn from
 * {@code collections.daily.pool}, a new set every day at midnight UTC.
 *
 * <p>The draw is seeded by the UTC day number, so every server sharing a config shows the
 * same goals and a restart never changes them. A goal counts what its collection gains
 * during the day, and each completed goal is claimed once that day; goals not claimed by
 * midnight expire with the day.
 */
public final class DailyCollections {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private long cachedDay = Long.MIN_VALUE;
    private List<Goal> cached = List.of();

    /**
     * One daily goal: gather {@code amount} of a collection in a day.
     *
     * @param name the goal's display text, such as {@code Mine 250 Cobblestone}
     */
    public record Goal(String id, CollectionDefinition definition, long amount, String name) {
    }

    /** Today's UTC day number. */
    public static long today() {
        return LocalDate.now(ZoneOffset.UTC).toEpochDay();
    }

    /** Time left until the goals change, at the next midnight UTC. */
    public static Duration untilReset() {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        return Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC));
    }

    public boolean enabled() {
        return plugin.getConf().bool("collections.daily.enabled", true);
    }

    /** Forgets the drawn goals so the next look re-reads the pool. */
    public synchronized void reload() {
        cachedDay = Long.MIN_VALUE;
    }

    /** The goals of UTC day {@code day}, in menu order. */
    public synchronized List<Goal> goals(long day) {
        if (day != cachedDay) {
            cached = draw(pool(), plugin.getConf().integer("collections.daily.count", 10), day);
            cachedDay = day;
        }
        return cached;
    }

    /** Day {@code day}'s goal for collection {@code id}, or null when it has none. */
    public Goal goal(long day, String id) {
        for (Goal goal : goals(day)) {
            if (goal.id().equals(id)) {
                return goal;
            }
        }
        return null;
    }

    /** What claiming one completed daily goal pays ({@code collections.daily.rewards}). */
    public CollectionsModule.Reward reward() {
        return new CollectionsModule.Reward(
                Math.max(0L, plugin.getConf().number("collections.daily.rewards.karma", 25L)),
                Math.max(0L, plugin.getConf().number("collections.daily.rewards.xp", 50L)),
                Math.max(0L, plugin.getConf().number("collections.daily.rewards.points", 10L)));
    }

    /**
     * {@code count} distinct goals from {@code pool}, in a shuffle seeded by {@code day}.
     * The pool's order is part of the seed's input, so the same pool gives the same draw.
     */
    static List<Goal> draw(List<Goal> pool, int count, long day) {
        List<Goal> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, new Random(day * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L));
        return List.copyOf(shuffled.subList(0, Math.max(0, Math.min(count, shuffled.size()))));
    }

    /**
     * Every goal in {@code collections.daily.pool}: a collection id with either an amount
     * or a section holding {@code amount} and an optional {@code name}. Unknown collections
     * and amounts below 1 are skipped.
     */
    private List<Goal> pool() {
        ConfigurationSection section = plugin.getConf().yaml().getConfigurationSection("collections.daily.pool");
        List<Goal> goals = new ArrayList<>();
        if (section == null) {
            return goals;
        }
        for (String id : section.getKeys(false)) {
            CollectionDefinition definition = CollectionCatalog.get(id);
            if (definition == null) {
                plugin.logWarning("collections.daily.pool names an unknown collection: " + id);
                continue;
            }
            long amount;
            String name = null;
            if (section.isConfigurationSection(id)) {
                amount = section.getLong(id + ".amount", 0L);
                name = section.getString(id + ".name");
            } else {
                amount = section.getLong(id, 0L);
            }
            if (amount < 1) {
                continue;
            }
            String grouped = Numbers.grouped(amount);
            String text = name == null || name.isBlank()
                    ? Lang.text("menus.collections.daily.goal-name", "amount", grouped, "collection", definition.displayName())
                    : name.replace("%amount%", grouped).replace("%collection%", definition.displayName());
            goals.add(new Goal(id, definition, amount, text));
        }
        return goals;
    }
}
