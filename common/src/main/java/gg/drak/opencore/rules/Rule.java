package gg.drak.opencore.rules;

import java.util.Locale;
import org.bukkit.event.Cancellable;

/**
 * A three-way rule shared by {@code /serversettings} and FFA regions: {@link #DENY}
 * cancels the event, {@link #ALLOW} un-cancels it (overriding whatever blocked it
 * earlier), and {@link #UNSET} leaves it to vanilla and other plugins.
 */
public enum Rule {
    ALLOW("a", "&#00FC88"),
    DENY("d", "&#FF5555"),
    UNSET("u", "&#AAAAAA");

    private final String code;
    private final String color;

    Rule(String code, String color) {
        this.code = code;
        this.color = color;
    }

    public String code() {
        return code;
    }

    /** The lower-case name, coloured for menus. */
    public String colored() {
        return color + name().toLowerCase(Locale.ROOT);
    }

    /** Applies this rule to {@code event}; does nothing for {@link #UNSET}. */
    public void apply(Cancellable event) {
        if (this == DENY) {
            event.setCancelled(true);
        } else if (this == ALLOW) {
            event.setCancelled(false);
        }
    }

    public Rule next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public Rule previous() {
        return values()[(ordinal() + values().length - 1) % values().length];
    }

    /** {@code a}/{@code allow}, {@code d}/{@code deny} or {@code u}/{@code unset}; null for anything else. */
    public static Rule parse(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim().toLowerCase(Locale.ROOT);
        for (Rule rule : values()) {
            if (rule.code.equals(value) || rule.name().toLowerCase(Locale.ROOT).equals(value)) {
                return rule;
            }
        }
        return null;
    }

    /** {@code t}/{@code true} or {@code f}/{@code false}; null for anything else. */
    public static Boolean parseBoolean(String text) {
        if (text == null) {
            return null;
        }
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "t", "true", "on", "yes" -> true;
            case "f", "false", "off", "no" -> false;
            default -> null;
        };
    }
}
