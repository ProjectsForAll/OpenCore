package gg.drak.opendonut.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Turns the colour syntax used across OpenDonut's configs into Adventure components.
 *
 * <p>Accepted syntax, freely mixed: {@code &a}-style codes, {@code §a}-style codes,
 * {@code #RRGGBB}, {@code &#RRGGBB}, and the Bukkit {@code &x&R&R&G&G&B&B} hex form.
 */
public final class Text {
    private static final Pattern BARE_HEX = Pattern.compile("(?<!&)#([0-9A-Fa-f]{6})");
    private static final Pattern SPACED_HEX = Pattern.compile("&[xX]((?:&[0-9A-Fa-f]){6})");

    private static final LegacyComponentSerializer AMPERSAND = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .build();
    private static final LegacyComponentSerializer SECTION = LegacyComponentSerializer.builder()
            .character('§')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private Text() {
    }

    /** Rewrites every supported colour form into {@code &}-codes and {@code &#RRGGBB}. */
    public static String normalize(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String text = input.replace('§', '&');
        if (text.indexOf('x') >= 0 || text.indexOf('X') >= 0) {
            Matcher spaced = SPACED_HEX.matcher(text);
            StringBuilder builder = new StringBuilder(text.length());
            while (spaced.find()) {
                String digits = spaced.group(1).replace("&", "");
                spaced.appendReplacement(builder, Matcher.quoteReplacement("&#" + digits));
            }
            text = spaced.appendTail(builder).toString();
        }
        if (text.indexOf('#') >= 0) {
            text = BARE_HEX.matcher(text).replaceAll("&#$1");
        }
        return text;
    }

    public static Component component(String input) {
        return AMPERSAND.deserialize(normalize(input));
    }

    /** A component for item names and lore, which the client renders italic unless told otherwise. */
    public static Component item(String input) {
        return component(input).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static List<Component> itemLines(List<String> lines) {
        List<Component> out = new ArrayList<>(lines == null ? 0 : lines.size());
        if (lines != null) {
            for (String line : lines) {
                out.add(item(line));
            }
        }
        return out;
    }

    /** Section-sign legacy text, for the few APIs that still take a coloured {@link String}. */
    public static String legacy(String input) {
        return SECTION.serialize(component(input));
    }

    public static String legacy(Component component) {
        return SECTION.serialize(component);
    }

    public static String plain(Component component) {
        return component == null ? "" : PlainTextComponentSerializer.plainText().serialize(component);
    }

    /** Drops every colour and format code, leaving the visible characters. */
    public static String strip(String input) {
        return plain(component(input));
    }
}
