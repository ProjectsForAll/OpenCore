package gg.drak.opencore.time;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * {@code /time} and the {@code %opencore_time_...%} placeholders.
 *
 * <p>{@code /time set} moves to the next time the clock shows the given time, unless forced
 * ({@code -f}, or {@code time.defaults.same-day}), which sets the world's full time to that
 * exact tick counted from day 0. Changes play out smoothly in the sky unless skipped
 * ({@code -s}, or {@code time.defaults.smooth: false}). A smooth change jumps whole days
 * at once and animates only the part of a day that remains, at up to
 * {@code time.smooth.speed} ticks of world time per server tick.
 *
 * <p>Each named time is also its own command: {@code /noon (-s|-f|-sf|-fs)} runs
 * {@code /time set noon (-s|-f|-sf|-fs)}.
 */
public final class TimeModule implements Module {
    public static final String VIEW = "opencore.commands.time.default";
    public static final String CHANGE = "opencore.commands.time.set";
    private static final Pattern TOKEN = Pattern.compile("%(?:opencore|opendonut)_(time_[a-z0-9_]+)%");
    /** Named times that are also commands of their own. */
    private static final List<String> SHORTCUTS = List.of("noon", "midnight", "day", "dawn", "morning", "sundown", "dusk");
    private static final List<String> FLAGS = List.of("-s", "-f", "-sf");

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, MyScheduledTask> transitions = new ConcurrentHashMap<>();

    @Override
    public void enable() {
        TimeCommand time = new TimeCommand();
        for (String name : SHORTCUTS) {
            new ShortcutCommand(name, time);
        }
        plugin.getValues().addResolver(this::placeholderNames, (player, key) -> key.startsWith("time_") ? placeholder(world(player), key, 0) : null);
    }

    @Override
    public void disable() {
        transitions.values().forEach(MyScheduledTask::cancel);
        transitions.clear();
    }

    private static World world(CommandContext ctx) {
        return ctx.getCommandSender() instanceof Player player ? player.getWorld() : Bukkit.getWorlds().get(0);
    }

    private static World world(OfflinePlayer player) {
        Player online = player == null ? null : player.getPlayer();
        return online != null ? online.getWorld() : Bukkit.getWorlds().get(0);
    }

    // ---- changing time -------------------------------------------------------------------

    /** Moves {@code world} to {@code target} full time, smoothly or at once. Main thread. */
    public void moveTo(World world, long target, boolean smooth) {
        MyScheduledTask running = transitions.remove(world.getUID());
        if (running != null) {
            running.cancel();
        }
        long start = world.getFullTime();
        long delta = target - start;
        if (!smooth || delta == 0) {
            world.setFullTime(target);
            return;
        }
        // Whole days look the same in the sky, so only the remainder is animated.
        long rest = delta % TimeSpec.DAY;
        long from = target - rest;
        world.setFullTime(from);
        if (rest == 0) {
            return;
        }
        long speed = Math.max(1, plugin.getConf().integer("time.smooth.speed", 200));
        // Eased, so the peak speed is about twice the average.
        int steps = (int) Math.max(10, Math.ceil(Math.abs(rest) * 2.0 / speed));
        int[] step = {0};
        MyScheduledTask[] task = new MyScheduledTask[1];
        task[0] = TaskManager.runTaskTimer(() -> {
            step[0]++;
            double progress = Math.min(1.0, (double) step[0] / steps);
            double eased = progress * progress * (3 - 2 * progress);
            world.setFullTime(from + Math.round(rest * eased));
            if (progress >= 1.0) {
                task[0].cancel();
                transitions.remove(world.getUID(), task[0]);
            }
        }, 1L, 1L);
        transitions.put(world.getUID(), task[0]);
    }

    // ---- placeholders --------------------------------------------------------------------

    /**
     * A {@code time_...} placeholder for {@code world}, read from {@code time.placeholders.<name>}
     * (the name after {@code time_}, with {@code -} for {@code _}). Formats may use other time
     * placeholders and {@code {hour12}}, {@code {hour24}}, {@code {minute}}, {@code {second}},
     * {@code {sign}}, {@code {ticks}}, {@code {daytime}} and {@code {day}}.
     */
    public String placeholder(World world, String key, int depth) {
        String name = key.substring("time_".length());
        String format = plugin.getConf().string("time.placeholders." + name.replace('_', '-'), defaultFormat(name));
        if (format == null || depth > 8) {
            return null;
        }
        long fullTime = world.getFullTime();
        TimeSpec.Clock clock = TimeSpec.Clock.of(fullTime);
        String text = format
                .replace("{hour12}", clock.hour24() == 0 ? plugin.getConf().string("time.midnight.12hr-hour", "12")
                        : String.valueOf(clock.hour12()))
                .replace("{hour24}", clock.hour24() == 0 ? plugin.getConf().string("time.midnight.24hr-hour", "00")
                        : String.format(Locale.ROOT, "%02d", clock.hour24()))
                .replace("{minute}", String.format(Locale.ROOT, "%02d", clock.minute()))
                .replace("{second}", String.format(Locale.ROOT, "%02d", clock.second()))
                .replace("{sign}", "%opencore_time_" + (clock.am() ? "am" : "pm") + "%")
                .replace("{ticks}", String.valueOf(fullTime))
                .replace("{daytime}", String.valueOf(Math.floorMod(fullTime, TimeSpec.DAY)))
                .replace("{day}", String.valueOf(fullTime / TimeSpec.DAY));
        Matcher matcher = TOKEN.matcher(text);
        StringBuilder out = new StringBuilder(text.length());
        while (matcher.find()) {
            String value = placeholder(world, matcher.group(1), depth + 1);
            matcher.appendReplacement(out, Matcher.quoteReplacement(value == null ? matcher.group() : value));
        }
        return matcher.appendTail(out).toString();
    }

    private static final List<String> DEFAULT_NAMES = List.of("am", "pm", "sign", "12hr_hours", "12hr_minutes",
            "12hr_seconds", "12hr_formatted", "12hr_full", "24hr_hours", "24hr_minutes", "24hr_seconds",
            "24hr_formatted", "24hr_full", "ticks", "daytime", "day");

    /** The default {@code time_...} names plus any added under {@code time.placeholders}. */
    private List<String> placeholderNames() {
        List<String> names = new ArrayList<>();
        for (String name : DEFAULT_NAMES) {
            names.add("time_" + name);
        }
        var custom = plugin.getConf().yaml().getConfigurationSection("time.placeholders");
        if (custom != null) {
            for (String key : custom.getKeys(false)) {
                String name = "time_" + key.replace('-', '_');
                if (!names.contains(name)) {
                    names.add(name);
                }
            }
        }
        return names;
    }

    private static String defaultFormat(String name) {
        return switch (name) {
            case "am" -> "AM";
            case "pm" -> "PM";
            case "sign" -> "{sign}";
            case "12hr_hours" -> "{hour12}";
            case "12hr_minutes" -> "{minute}";
            case "12hr_seconds" -> "{second}";
            case "12hr_formatted" -> "%opencore_time_12hr_hours%:%opencore_time_12hr_minutes% %opencore_time_sign%";
            case "12hr_full" -> "%opencore_time_12hr_hours%:%opencore_time_12hr_minutes%:%opencore_time_12hr_seconds% %opencore_time_sign%";
            case "24hr_hours" -> "{hour24}";
            case "24hr_minutes" -> "%opencore_time_12hr_minutes%";
            case "24hr_seconds" -> "%opencore_time_12hr_seconds%";
            case "24hr_formatted" -> "%opencore_time_24hr_hours%:%opencore_time_24hr_minutes% %opencore_time_sign%";
            case "24hr_full" -> "%opencore_time_24hr_hours%:%opencore_time_24hr_minutes%:%opencore_time_24hr_seconds% %opencore_time_sign%";
            case "ticks" -> "{ticks}";
            case "daytime" -> "{daytime}";
            case "day" -> "{day}";
            default -> null;
        };
    }

    private String value(World world, String name) {
        String value = placeholder(world, "time_" + name, 0);
        return value == null ? "" : value;
    }

    // ---- command -------------------------------------------------------------------------

    /**
     * {@code /time set <time> (-s|-f|-sf|-fs)}, {@code /time <add|remove> <amount> (-s|-f|-sf|-fs)}
     * and {@code /time get (days|12hr|24hr|ticks|full)}.
     */
    private final class TimeCommand extends OcCommand {
        TimeCommand() {
            super("time", "time");
        }

        @Override
        protected void execute(CommandContext ctx) {
            World world = world(ctx);
            String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
            switch (sub) {
                case "", "get" -> {
                    if (permitted(ctx, VIEW)) {
                        get(ctx, world, arg(ctx, 1).toLowerCase(Locale.ROOT));
                    }
                }
                case "set", "add", "remove" -> {
                    if (permitted(ctx, CHANGE)) {
                        List<String> args = new ArrayList<>();
                        for (int i = 1; i < argCount(ctx); i++) {
                            args.add(arg(ctx, i));
                        }
                        change(ctx, world, sub, args);
                    }
                }
                default -> msg(ctx, "time.usage");
            }
        }

        private void get(CommandContext ctx, World world, String mode) {
            String key = switch (mode) {
                case "", "12hr" -> "12hr";
                case "24hr", "days", "ticks", "full" -> mode;
                default -> null;
            };
            if (key == null) {
                msg(ctx, "time.get-usage");
                return;
            }
            msg(ctx, "time.get-" + key, "world", world.getName(), "time", value(world, switch (key) {
                case "24hr" -> "24hr_formatted";
                case "full" -> "12hr_full";
                default -> "12hr_formatted";
            }), "time24", value(world, "24hr_full"), "days", world.getFullTime() / TimeSpec.DAY,
                    "ticks", world.getFullTime(), "daytime", Math.floorMod(world.getFullTime(), TimeSpec.DAY));
        }

        /** {@code args} are what follows the action: the time or amount, then any flags. */
        void change(CommandContext ctx, World world, String action, List<String> args) {
            List<String> values = new ArrayList<>();
            boolean smooth = plugin.getConf().bool("time.defaults.smooth", true);
            boolean force = plugin.getConf().bool("time.defaults.same-day", false);
            for (String arg : args) {
                if (arg.length() > 1 && arg.startsWith("-") && arg.substring(1).chars().allMatch(c -> c == 's' || c == 'f')) {
                    smooth &= !arg.contains("s");
                    force |= arg.contains("f");
                } else {
                    values.add(arg);
                }
            }
            // "3 PM" reads the same as "3PM".
            String input = String.join("", values);
            OptionalLong parsed = action.equals("set") ? TimeSpec.target(input) : TimeSpec.amount(input);
            if (input.isEmpty() || parsed.isEmpty()) {
                msg(ctx, input.isEmpty() ? "time." + action + "-usage" : "time.invalid", "input", input);
                return;
            }
            long now = world.getFullTime();
            long target = switch (action) {
                case "set" -> force ? parsed.getAsLong() : TimeSpec.next(now, parsed.getAsLong());
                case "add" -> now + parsed.getAsLong();
                default -> Math.max(0, now - parsed.getAsLong());
            };
            moveTo(world, target, smooth);
            TimeSpec.Clock clock = TimeSpec.Clock.of(target);
            msg(ctx, "time." + action, "world", world.getName(), "input", input, "ticks", target,
                    "days", target / TimeSpec.DAY, "time", String.format(Locale.ROOT, "%d:%02d %s", clock.hour12(), clock.minute(),
                            value(world, clock.am() ? "am" : "pm")),
                    "mode", plugin.getMessages().raw(smooth ? "time.mode-smooth" : "time.mode-skip"));
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            boolean change = PermissionHelper.has(ctx.getCommandSender(), CHANGE);
            if (argCount(ctx) == 1) {
                return filter(change ? List.of("get", "set", "add", "remove") : List.of("get"), arg(ctx, 0));
            }
            String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
            if (sub.equals("get")) {
                return argCount(ctx) == 2 ? filter(List.of("days", "12hr", "24hr", "ticks", "full"), arg(ctx, 1)) : List.of();
            }
            if (!change || !List.of("set", "add", "remove").contains(sub)) {
                return List.of();
            }
            if (argCount(ctx) == 2) {
                List<String> options = new ArrayList<>(sub.equals("set")
                        ? List.of("noon", "midnight", "day", "dawn", "morning", "sundown", "dusk", "6AM", "12PM", "6PM", "6000t", "1d")
                        : List.of("1000t", "1d", "1H", "30M", "60s", "5m", "1h"));
                return filter(options, arg(ctx, 1));
            }
            return filter(FLAGS, arg(ctx, argCount(ctx) - 1));
        }
    }

    /** {@code /<name> (-s|-f|-sf|-fs)}: {@code /time set <name>} for one named time. */
    private final class ShortcutCommand extends OcCommand {
        private final String name;
        private final TimeCommand time;

        ShortcutCommand(String name, TimeCommand time) {
            super(name, "time");
            this.name = name;
            this.time = time;
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (!permitted(ctx, CHANGE)) {
                return;
            }
            List<String> args = new ArrayList<>(List.of(name));
            for (int i = 0; i < argCount(ctx); i++) {
                args.add(arg(ctx, i));
            }
            time.change(ctx, world(ctx), "set", args);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return PermissionHelper.has(ctx.getCommandSender(), CHANGE) ? filter(FLAGS, arg(ctx, argCount(ctx) - 1)) : List.of();
        }
    }
}
