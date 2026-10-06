package gg.drak.opendonut.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Turns the colour syntax used across OpenDonut's configs into Adventure components.
 *
 * <p>Accepted syntax, freely mixed: {@code &a}-style codes, {@code §a}-style codes,
 * {@code #RRGGBB}, {@code &#RRGGBB}, and the Bukkit {@code &x&R&R&G&G&B&B} hex form.
 * Text that contains MiniMessage tags ({@code <gradient:...>}, {@code <#RRGGBB>},
 * {@code <bold>} ...) is parsed as MiniMessage, with any legacy codes in it translated
 * to the matching tags first; LuckPerms prefixes commonly look like that.
 */
@UtilityClass
public class Text {
    private static final Pattern BARE_HEX = Pattern.compile("(?<![&<:])#([0-9A-Fa-f]{6})");
    private static final Pattern SPACED_HEX = Pattern.compile("&[xX]((?:&[0-9A-Fa-f]){6})");
    private static final Pattern MINI_TAG = Pattern.compile(
            "<(/?)(#[0-9A-Fa-f]{6}|gradient|rainbow|transition|bold|b|italic|i|underlined|u|strikethrough|st|obfuscated|obf|reset|"
                    + "black|dark_blue|dark_green|dark_aqua|dark_red|dark_purple|gold|gray|grey|dark_gray|dark_grey|blue|green|aqua|red|"
                    + "light_purple|yellow|white|color|colour|c|shadow|hover|click|font)[:>]");
    private static final Pattern AMPERSAND_HEX = Pattern.compile("&#([0-9A-Fa-f]{6})");
    private static final String LEGACY_CODES = "0123456789abcdefklmnor";
    private static final String[] LEGACY_TAGS = {
            "<reset><black>", "<reset><dark_blue>", "<reset><dark_green>", "<reset><dark_aqua>", "<reset><dark_red>",
            "<reset><dark_purple>", "<reset><gold>", "<reset><gray>", "<reset><dark_gray>", "<reset><blue>",
            "<reset><green>", "<reset><aqua>", "<reset><red>", "<reset><light_purple>", "<reset><yellow>", "<reset><white>",
            "<obfuscated>", "<bold>", "<strikethrough>", "<underlined>", "<italic>", "<reset>"};

    private static final LegacyComponentSerializer AMPERSAND = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .build();
    private static final LegacyComponentSerializer SECTION = LegacyComponentSerializer.builder()
            .character('§')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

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
        String normalized = normalize(input);
        if (normalized.indexOf('<') >= 0 && MINI_TAG.matcher(normalized).find()) {
            try {
                return MiniMessage.miniMessage().deserialize(legacyToMiniMessage(normalized));
            } catch (RuntimeException exception) {
                // Not valid MiniMessage after all; fall back to legacy parsing below.
            }
        }
        return AMPERSAND.deserialize(normalized);
    }

    /** Rewrites {@code &}-codes and {@code &#RRGGBB} into MiniMessage tags. */
    private static String legacyToMiniMessage(String normalized) {
        String text = AMPERSAND_HEX.matcher(normalized).replaceAll("<reset><#$1>");
        StringBuilder out = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '&' && i + 1 < text.length()) {
                int code = LEGACY_CODES.indexOf(Character.toLowerCase(text.charAt(i + 1)));
                if (code >= 0) {
                    out.append(LEGACY_TAGS[code]);
                    i++;
                    continue;
                }
            }
            out.append(ch);
        }
        String result = out.toString();
        return result.startsWith("<reset>") ? result.substring("<reset>".length()) : result;
    }

    /**
     * Parses {@code template} and puts {@code value} where {@code token} appears. The value
     * is inserted as a finished component, so player-written text inside it is never read
     * as colour codes or MiniMessage tags.
     */
    public static Component splice(String template, String token, Component value) {
        int at = template.indexOf(token);
        if (at < 0) {
            return component(template);
        }
        Component before = component(template.substring(0, at));
        String rest = template.substring(at + token.length());
        return rest.isEmpty() ? before.append(value) : before.append(value).append(component(rest));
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
