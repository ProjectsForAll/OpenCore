package gg.drak.opencore.aliases;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.aliases.AliasLine.Token;
import gg.drak.opencore.economy.EconomyModule;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.util.Players;
import gg.drak.opencore.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Runs an alias's lines with CMI's specialized-command syntax (see {@link AliasLine}).
 *
 * <p>Each line's conditions are all checked before anything is charged, so a line whose
 * {@code moneycost:} passes but whose {@code item:} fails takes nothing. Charges and
 * cooldowns apply only once every condition on the line has passed. A line's target
 * player, used by conditions, {@code [playerName]} and placeholders, is the player who ran
 * the alias, or the {@code ptarget:} player when the console runs it.
 *
 * <p>{@code delay!} and {@code delayMs!} run the remaining lines later. While one is
 * pending, the same player cannot start that alias again.
 */
final class AliasScript {
    private static final Pattern ARG = Pattern.compile("\\$(\\d+)(-?)");
    private static final Pattern COMPARISON = Pattern.compile("(.*?)(==|!=|>=|<=|>|<)(.*)");

    /** Cooldown key to the time it ends, in epoch millis. */
    private static final Map<String, Long> COOLDOWNS = new ConcurrentHashMap<>();
    /** Delay name to the pending delays started with it; names are shared by every player. */
    private static final Map<String, Set<Pending>> NAMED = new ConcurrentHashMap<>();
    private static final Set<Pending> PENDING = ConcurrentHashMap.newKeySet();
    /** {@code <sender>:<alias>} to the number of delays it has pending. */
    private static final Map<String, Integer> BUSY = new ConcurrentHashMap<>();

    private final OpenCore plugin = OpenCore.getInstance();
    private final List<String> lines;
    private final CommandSender sender;
    private final String[] args;
    private final String source;
    private final Map<String, Boolean> statements = new HashMap<>();

    private enum Outcome { PASS, SKIP, STOP }

    /** A scheduled delay, with the name it can be stopped by and the busy entry it holds. */
    private static final class Pending {
        private final String name;
        private final String busyKey;
        private MyScheduledTask task;

        private Pending(String name, String busyKey) {
            this.name = name;
            this.busyKey = busyKey;
        }
    }

    private AliasScript(List<String> lines, CommandSender sender, String[] args, String source) {
        this.lines = lines;
        this.sender = sender;
        this.args = args;
        this.source = source;
    }

    /** Runs {@code lines} for {@code sender}; {@code source} names the alias, for cooldowns and delays. */
    static void run(List<String> lines, CommandSender sender, String[] args, String source) {
        new AliasScript(List.copyOf(lines), sender, args, source).runFrom(0);
    }

    /** Whether {@code player} meets every condition on {@code raw}, which must hold only conditions. Charges nothing. */
    static boolean meets(String raw, Player player) {
        AliasLine line = AliasLine.parse(raw);
        if (!line.onlyConditions()) {
            return false;
        }
        AliasScript script = new AliasScript(List.of(), player, new String[0], "");
        for (Token token : line.tokens()) {
            if (script.test(token, script.fill(token.value(), player, true), player, raw) == token.invert()) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code sender} has delayed lines of {@code source} still waiting to run. */
    static boolean busy(CommandSender sender, String source) {
        return BUSY.containsKey(busyKey(sender, source));
    }

    /** Cancels every pending delay. */
    static void cancelAll() {
        List.copyOf(PENDING).forEach(pending -> release(pending, true));
    }

    /** Forgets {@code pending}, cancelling its task when {@code cancel}, and frees its busy entry. Safe to call twice. */
    private static void release(Pending pending, boolean cancel) {
        if (!PENDING.remove(pending)) {
            return;
        }
        if (cancel && pending.task != null) {
            pending.task.cancel();
        }
        if (!pending.name.isEmpty()) {
            NAMED.computeIfPresent(pending.name, (name, set) -> {
                set.remove(pending);
                return set.isEmpty() ? null : set;
            });
        }
        BUSY.computeIfPresent(pending.busyKey, (key, count) -> count <= 1 ? null : count - 1);
    }

    private void runFrom(int start) {
        for (int index = start; index < lines.size(); index++) {
            AliasLine line = AliasLine.parse(lines.get(index));
            if (line.isEmpty()) {
                continue;
            }
            Player target = sender instanceof Player player ? player : null;
            Token ptarget = line.find("ptarget");
            if (ptarget != null && !(sender instanceof Player)) {
                target = Players.exact(fill(ptarget.value(), null, false));
                if (target == null) {
                    continue;
                }
            }
            Token statement = line.find("statement");
            if (statement != null) {
                Outcome outcome = check(line, target, lines.get(index));
                statements.put(statement.value().trim().toLowerCase(Locale.ROOT), outcome == Outcome.PASS);
                if (outcome == Outcome.STOP) {
                    return;
                }
                continue;
            }
            Outcome outcome = check(line, target, lines.get(index));
            if (outcome == Outcome.STOP) {
                return;
            }
            if (outcome == Outcome.SKIP) {
                continue;
            }
            Token delay = line.has("delayms") ? line.find("delayms") : line.find("delay");
            if (delay != null) {
                delay(line.command(), delay.keyword().equals("delayms"), index + 1);
                return;
            }
            perform(line, target);
            if (line.tokens().stream().anyMatch(Token::stop)) {
                return;
            }
        }
    }

    /** Checks every condition on {@code line}, then charges costs and starts cooldowns if all passed. */
    private Outcome check(AliasLine line, Player target, String raw) {
        List<Map.Entry<Token, String>> charged = new ArrayList<>();
        for (Token token : line.tokens()) {
            if (!token.isCondition()) {
                continue;
            }
            String value = fill(token.value(), target, true);
            boolean passed = test(token, value, target, raw) != token.invert();
            if (!passed) {
                if (token.tell()) {
                    notifyFailure(token, value, target, raw);
                }
                return token.cancel() ? Outcome.STOP : Outcome.SKIP;
            }
            if (!token.invert()) {
                charged.add(Map.entry(token, value));
            }
        }
        for (Map.Entry<Token, String> entry : charged) {
            charge(entry.getKey(), entry.getValue(), target, raw);
        }
        return Outcome.PASS;
    }

    private boolean test(Token token, String value, Player target, String raw) {
        return switch (token.keyword()) {
            case "perm" -> PermissionHelper.has(target != null ? target : sender, value.trim());
            case "bperm", "click" -> true;
            case "votes" -> false;
            case "if" -> statements.getOrDefault(value.trim().toLowerCase(Locale.ROOT), false);
            case "moneycost", "hasmoney" -> {
                EconomyModule economy = plugin.getEconomy();
                double amount = number(value, -1);
                yield target != null && amount >= 0 && economy != null && economy.available() && economy.has(target, amount);
            }
            case "expcost", "hasexp" -> {
                double amount = number(value, -1);
                yield target != null && amount >= 0 && Compat.totalExperience(target) >= amount;
            }
            case "item", "exactitem", "hasitem", "hasexactitem" -> {
                ItemNeed need = ItemNeed.parse(value);
                yield target != null && need != null
                        && count(target, need.material(), token.keyword().contains("exact")) >= need.amount();
            }
            case "ifonline" -> Players.exact(value.trim()) != null;
            case "ifoffline" -> Players.exact(value.trim()) == null;
            case "ifempty" -> target != null && empty(target, value.trim().toLowerCase(Locale.ROOT));
            case "ifinworld" -> target != null && anyOf(value, target.getWorld().getName());
            case "ifingamemode" -> target != null && anyOf(value, target.getGameMode().name());
            case "ifhashealth" -> target != null && target.getHealth() >= number(value, Double.MAX_VALUE);
            case "ifhashunger" -> target != null && target.getFoodLevel() >= number(value, Double.MAX_VALUE);
            case "ifhasair" -> target != null && target.getRemainingAir() >= number(value, Double.MAX_VALUE);
            case "check" -> compare(value);
            case "contains" -> {
                int split = value.indexOf("=>");
                yield split >= 0 && value.substring(0, split).contains(value.substring(split + 2));
            }
            case "cooldown", "ucooldown", "gcooldown" -> cooldownLeft(cooldownKey(token, target, raw)) <= 0;
            default -> true;
        };
    }

    private void charge(Token token, String value, Player target, String raw) {
        switch (token.keyword()) {
            case "moneycost" -> plugin.getEconomy().withdraw(target, number(value, 0));
            case "expcost" -> Compat.setTotalExperience(target,
                    Math.max(0, Compat.totalExperience(target) - (int) number(value, 0)));
            case "item", "exactitem" -> {
                ItemNeed need = ItemNeed.parse(value);
                remove(target, need.material(), need.amount(), token.keyword().equals("exactitem"));
            }
            case "cooldown", "ucooldown", "gcooldown" -> {
                double seconds = number(value, 0);
                if (seconds > 0) {
                    COOLDOWNS.put(cooldownKey(token, target, raw), System.currentTimeMillis() + (long) (seconds * 1000));
                }
            }
            default -> {
            }
        }
    }

    private void notifyFailure(Token token, String value, Player target, String raw) {
        String key = switch (token.keyword()) {
            case "perm" -> "permission";
            case "moneycost", "hasmoney" -> "money";
            case "expcost", "hasexp" -> "exp";
            case "item", "exactitem", "hasitem", "hasexactitem" -> "item";
            case "ifinworld" -> "world";
            case "ifempty" -> "empty";
            case "cooldown", "ucooldown", "gcooldown" -> "cooldown";
            default -> "default";
        };
        long left = (cooldownLeft(cooldownKey(token, target, raw)) + 999) / 1000;
        String path = "aliases.conditions." + key;
        if (plugin.getMessages().raw(path).isEmpty()) {
            path = "aliases.conditions.default";
        }
        plugin.getMessages().send(sender, path, "value", value, "seconds", left);
    }

    /** The cooldown's key: {@code cooldown:} per player and line, {@code ucooldown:} also per alias, {@code gcooldown:} per alias and line for everyone. */
    private String cooldownKey(Token token, Player target, String raw) {
        String who = target != null ? target.getUniqueId().toString() : "console";
        return switch (token.keyword()) {
            case "cooldown" -> who + "\n" + raw;
            case "ucooldown" -> who + "\n" + source + "\n" + raw;
            case "gcooldown" -> "global\n" + source + "\n" + raw;
            default -> "";
        };
    }

    private static long cooldownLeft(String key) {
        Long until = COOLDOWNS.get(key);
        if (until == null) {
            return 0;
        }
        long left = until - System.currentTimeMillis();
        if (left <= 0) {
            COOLDOWNS.remove(key, until);
        }
        return left;
    }

    private void perform(AliasLine line, Player target) {
        if (line.has("closeinv") && target != null) {
            target.closeInventory();
        }
        Token stop = line.find("stopdelay");
        if (stop != null) {
            Set<Pending> named = NAMED.get(fill(stop.value(), target, false).trim().toLowerCase(Locale.ROOT));
            if (named != null) {
                List.copyOf(named).forEach(pending -> release(pending, true));
            }
        }
        boolean rawColors = line.has("ch");
        String command = fill(line.command(), target, !line.has("ph"));
        String action = line.action();
        if (action == null) {
            dispatch(sender, command);
            return;
        }
        switch (action) {
            case "asconsole" -> dispatch(Bukkit.getConsoleSender(), command);
            case "asplayer" -> {
                if (target != null) {
                    dispatch(target, command);
                }
            }
            case "asfakeop" -> {
                if (target != null) {
                    boolean wasOp = target.isOp();
                    try {
                        target.setOp(true);
                        dispatch(target, command);
                    } finally {
                        target.setOp(wasOp);
                    }
                }
            }
            case "allplayers" -> {
                for (Player online : List.copyOf(Bukkit.getOnlinePlayers())) {
                    dispatch(sender, command.replace("[allPlayers]", online.getName()).replace("[allplayers]", online.getName()));
                }
            }
            case "msg" -> {
                int space = command.indexOf(' ');
                Player to = Players.exact(space < 0 ? command : command.substring(0, space));
                if (to != null && space >= 0) {
                    Text.send(to, message(command.substring(space + 1), rawColors));
                }
            }
            case AliasLine.SENDER_MESSAGE -> Text.send(sender, message(command, rawColors));
            case "broadcast" -> Text.broadcast(message(command, rawColors));
            case "actionbar" -> Bukkit.getOnlinePlayers().forEach(online -> Text.actionBar(online, message(command, rawColors)));
            case "title" -> Bukkit.getOnlinePlayers().forEach(online -> Text.title(online, Title.title(message(command, rawColors), Component.empty())));
            case "subtitle" -> Bukkit.getOnlinePlayers().forEach(online -> Text.title(online, Title.title(Component.empty(), message(command, rawColors))));
            case "kickall" -> List.copyOf(Bukkit.getOnlinePlayers()).forEach(online -> online.kickPlayer(Text.legacy(message(command, rawColors))));
            default -> dispatch(sender, command);
        }
    }

    private static Component message(String text, boolean rawColors) {
        return rawColors ? Component.text(text) : Text.component(text);
    }

    private static void dispatch(CommandSender executor, String command) {
        String trimmed = command.trim();
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        if (!trimmed.isEmpty()) {
            Bukkit.dispatchCommand(executor, trimmed);
        }
    }

    /**
     * Schedules lines {@code next} onward. {@code spec} is {@code <amount> (name)}: seconds,
     * fractions allowed, or milliseconds for {@code delayMs!}. {@code stopdelay:<name>!}
     * cancels every pending delay with that name, whoever started it.
     */
    private void delay(String spec, boolean millis, int next) {
        String[] parts = fill(spec, null, false).trim().split("\\s+", 2);
        double amount = number(parts[0], -1);
        if (amount < 0) {
            plugin.logWarning("alias '" + source + "': '" + spec + "' is not a delay amount");
            runFrom(next);
            return;
        }
        long ticks = (long) Math.ceil(millis ? amount / 50.0 : amount * 20.0);
        if (ticks <= 0) {
            runFrom(next);
            return;
        }
        Pending pending = new Pending(parts.length > 1 ? parts[1].trim().toLowerCase(Locale.ROOT) : "", busyKey(sender, source));
        PENDING.add(pending);
        BUSY.merge(pending.busyKey, 1, Integer::sum);
        if (!pending.name.isEmpty()) {
            NAMED.computeIfAbsent(pending.name, name -> ConcurrentHashMap.newKeySet()).add(pending);
        }
        pending.task = TaskManager.runTaskLater(() -> {
            if (!PENDING.contains(pending)) {
                return;
            }
            release(pending, false);
            if (!(sender instanceof Player player) || player.isOnline()) {
                runFrom(next);
            }
        }, ticks);
    }

    private static String busyKey(CommandSender sender, String source) {
        return (sender instanceof Player player ? player.getUniqueId().toString() : sender.getName()) + ":" + source;
    }

    /**
     * Fills {@code [playerName]}, {@code [currentX|Y|Z|World]}, {@code [randomPlayer]},
     * {@code $N} and {@code $N-}, then OpenCore's and PlaceholderAPI's placeholders for the
     * target when {@code placeholders}.
     */
    private String fill(String text, Player target, boolean placeholders) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String out = text;
        Player subject = target != null ? target : sender instanceof Player player ? player : null;
        String name = subject != null ? subject.getName() : sender.getName();
        out = out.replace("[playerName]", name).replace("[playername]", name);
        if (subject != null) {
            out = out.replace("[currentX]", String.valueOf(subject.getLocation().getBlockX()))
                    .replace("[currentY]", String.valueOf(subject.getLocation().getBlockY()))
                    .replace("[currentZ]", String.valueOf(subject.getLocation().getBlockZ()))
                    .replace("[currentWorld]", subject.getWorld().getName());
        }
        if (out.contains("[randomPlayer]")) {
            List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
            if (!online.isEmpty()) {
                out = out.replace("[randomPlayer]", online.get(ThreadLocalRandom.current().nextInt(online.size())).getName());
            }
        }
        Matcher matcher = ARG.matcher(out);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1)) - 1;
            String replacement;
            if (index < 0 || index >= args.length) {
                replacement = "";
            } else if (!matcher.group(2).isEmpty()) {
                replacement = String.join(" ", List.of(args).subList(index, args.length));
            } else {
                replacement = args[index];
            }
            matcher.appendReplacement(builder, Matcher.quoteReplacement(replacement));
        }
        out = matcher.appendTail(builder).toString();
        return placeholders && subject != null ? Integrations.placeholders(subject, plugin.getValues().apply(subject, out)) : out;
    }

    /**
     * {@code check:<a><op><b>}. {@code ==} and {@code !=} compare text, ignoring case, and
     * accept {@code |}-separated alternatives on the right; {@code null} or {@code [empty]}
     * stands for an empty value. The other operators compare numbers.
     */
    private static boolean compare(String value) {
        Matcher matcher = COMPARISON.matcher(value);
        if (!matcher.matches()) {
            return false;
        }
        String left = matcher.group(1).trim();
        String operator = matcher.group(2);
        String right = matcher.group(3).trim();
        if (operator.equals("==") || operator.equals("!=")) {
            boolean match = false;
            for (String option : right.split("\\|", -1)) {
                String expected = option.trim();
                if (expected.equalsIgnoreCase("null") || expected.equalsIgnoreCase("[empty]")) {
                    expected = "";
                }
                match |= left.equalsIgnoreCase(expected);
            }
            return operator.equals("==") == match;
        }
        double a = number(left, Double.NaN);
        double b = number(right, Double.NaN);
        if (Double.isNaN(a) || Double.isNaN(b)) {
            return false;
        }
        return switch (operator) {
            case ">" -> a > b;
            case ">=" -> a >= b;
            case "<" -> a < b;
            default -> a <= b;
        };
    }

    private static boolean anyOf(String options, String actual) {
        for (String option : options.split("\\|")) {
            if (option.trim().equalsIgnoreCase(actual)) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code ifempty:<area>(-N)}: without {@code -N} every slot of the area is empty, with it
     * at least N are. Areas are {@code hand}, {@code offhand}, {@code quickbar} (9 slots),
     * {@code subinv} (the 27 storage slots), {@code maininv} (quickbar and storage),
     * {@code armor}, {@code inv} (everything) and {@code ender}.
     */
    private static boolean empty(Player player, String spec) {
        int dash = spec.lastIndexOf('-');
        String area = dash < 0 ? spec : spec.substring(0, dash);
        PlayerInventory inventory = player.getInventory();
        List<ItemStack> slots = new ArrayList<>();
        switch (area) {
            case "hand" -> slots.add(inventory.getItemInMainHand());
            case "offhand" -> slots.add(inventory.getItemInOffHand());
            case "quickbar" -> range(inventory, 0, 9, slots);
            case "subinv" -> range(inventory, 9, 36, slots);
            case "maininv" -> range(inventory, 0, 36, slots);
            case "armor" -> slots.addAll(List.of(inventory.getArmorContents()));
            case "inv" -> slots.addAll(List.of(inventory.getContents()));
            case "ender" -> slots.addAll(List.of(player.getEnderChest().getContents()));
            default -> {
                return false;
            }
        }
        long free = slots.stream().filter(item -> item == null || item.getType().isAir()).count();
        return dash < 0 ? free == slots.size() : free >= number(spec.substring(dash + 1), Double.MAX_VALUE);
    }

    private static void range(PlayerInventory inventory, int from, int to, List<ItemStack> into) {
        for (int slot = from; slot < to; slot++) {
            into.add(inventory.getItem(slot));
        }
    }

    /** A clean item has no custom name and no lore; {@code exactitem:} and {@code hasexactitem:} count only those. */
    private static boolean matches(ItemStack item, Material material, boolean clean) {
        if (item == null || item.getType() != material) {
            return false;
        }
        if (!clean || !item.hasItemMeta()) {
            return true;
        }
        ItemMeta meta = item.getItemMeta();
        return !meta.hasDisplayName() && !meta.hasLore();
    }

    private static int count(Player player, Material material, boolean clean) {
        int total = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (matches(item, material, clean)) {
                total += item.getAmount();
            }
        }
        return total;
    }

    private static void remove(Player player, Material material, int amount, boolean clean) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getStorageContents();
        int left = amount;
        for (int slot = 0; slot < contents.length && left > 0; slot++) {
            ItemStack item = contents[slot];
            if (!matches(item, material, clean)) {
                continue;
            }
            int take = Math.min(left, item.getAmount());
            item.setAmount(item.getAmount() - take);
            left -= take;
            inventory.setItem(slot, item.getAmount() <= 0 ? null : item);
        }
    }

    private static double number(String value, double fallback) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException | NullPointerException exception) {
            return fallback;
        }
    }

    /** CMI's short item form {@code <material>(;<amount>)}, e.g. {@code coal;12}. */
    private record ItemNeed(Material material, int amount) {
        static ItemNeed parse(String value) {
            String[] parts = value.trim().split(";");
            Material material = Material.matchMaterial(parts[0]);
            if (material == null || material.isAir()) {
                return null;
            }
            int amount = parts.length > 1 ? (int) number(parts[1], -1) : 1;
            return amount > 0 ? new ItemNeed(material, amount) : null;
        }
    }
}
