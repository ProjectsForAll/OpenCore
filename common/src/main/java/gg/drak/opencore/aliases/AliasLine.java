package gg.drak.opencore.aliases;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One alias line split into its leading CMI specialized-command tokens and the command
 * text after them, e.g. {@code perm:vip?#! asConsole! give [playerName] diamond}.
 *
 * <p>Tokens are {@code keyword(:value)(modifiers)!} and may come in any order. Parsing
 * stops at the first word that is not a known keyword, so the command text keeps any
 * {@code !} of its own. Modifiers are any run of {@code @} (invert), {@code ?} (notify on
 * failure), {@code #} (cancel the remaining lines on failure) and {@code ~} (stop after
 * this line when it runs). Lines starting with {@code console:} or {@code msg:} use the
 * short OpenCore forms of {@code asConsole!} and a message to the user.
 *
 * <p>Parsing happens on the raw configured line, before arguments and placeholders are
 * filled in, so nothing a player types can add tokens.
 */
record AliasLine(List<Token> tokens, String command) {
    /** Keyword of the {@code msg:} short form: a message to whoever ran the alias. */
    static final String SENDER_MESSAGE = "sendermsg";

    static final Set<String> ACTIONS = Set.of("msg", "broadcast", "actionbar", "title", "subtitle", "kickall",
            "asplayer", "asconsole", "asfakeop", "allplayers");
    static final Set<String> CONDITIONS = Set.of("perm", "bperm", "moneycost", "hasmoney", "expcost", "hasexp",
            "item", "exactitem", "hasitem", "hasexactitem", "ifonline", "ifoffline", "ifempty", "ifinworld",
            "ifingamemode", "ifhashealth", "ifhashunger", "ifhasair", "check", "contains", "votes", "click",
            "cooldown", "ucooldown", "gcooldown", "if");
    private static final Set<String> OTHERS = Set.of("closeinv", "ph", "ch", "delay", "delayms", "stopdelay",
            "statement", "ptarget");

    private static final Pattern TOKEN = Pattern.compile("\\s*([A-Za-z]+)(?::([^!]*?))?([@?#~]*)!");

    /** A {@code keyword(:value)(modifiers)!} token; {@code value} is empty when there is none. */
    record Token(String keyword, String value, boolean invert, boolean tell, boolean cancel, boolean stop) {
        boolean isCondition() {
            return CONDITIONS.contains(keyword);
        }

        boolean isAction() {
            return ACTIONS.contains(keyword) || keyword.equals(SENDER_MESSAGE);
        }
    }

    static AliasLine parse(String raw) {
        String line = raw == null ? "" : raw.trim();
        if (line.regionMatches(true, 0, "console:", 0, 8)) {
            return new AliasLine(List.of(plain("asconsole")), line.substring(8).trim());
        }
        if (line.regionMatches(true, 0, "msg:", 0, 4)) {
            return new AliasLine(List.of(plain(SENDER_MESSAGE)), line.substring(4).trim());
        }
        List<Token> tokens = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(line);
        int at = 0;
        while (matcher.find(at) && matcher.start() == at) {
            String keyword = matcher.group(1).toLowerCase(Locale.ROOT);
            if (!ACTIONS.contains(keyword) && !CONDITIONS.contains(keyword) && !OTHERS.contains(keyword)) {
                break;
            }
            String modifiers = matcher.group(3);
            tokens.add(new Token(keyword, matcher.group(2) == null ? "" : matcher.group(2),
                    modifiers.indexOf('@') >= 0, modifiers.indexOf('?') >= 0,
                    modifiers.indexOf('#') >= 0, modifiers.indexOf('~') >= 0));
            at = matcher.end();
        }
        return new AliasLine(List.copyOf(tokens), line.substring(at).trim());
    }

    private static Token plain(String keyword) {
        return new Token(keyword, "", false, false, false, false);
    }

    boolean isEmpty() {
        return tokens.isEmpty() && command.isEmpty();
    }

    /** Whether the line is made of conditions alone, with at least one. */
    boolean onlyConditions() {
        return command.isEmpty() && !tokens.isEmpty() && tokens.stream().allMatch(Token::isCondition);
    }

    /** The first token with this keyword, or null. */
    Token find(String keyword) {
        for (Token token : tokens) {
            if (token.keyword().equals(keyword)) {
                return token;
            }
        }
        return null;
    }

    boolean has(String keyword) {
        return find(keyword) != null;
    }

    /** The line's action; with several, the last one counts, as in CMI. Null runs the command as the user. */
    String action() {
        String action = null;
        for (Token token : tokens) {
            if (token.isAction()) {
                action = token.keyword();
            }
        }
        return action;
    }
}
