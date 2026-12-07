package gg.drak.opencore.items;

import gg.drak.opencore.util.PermissionHelper;
import java.util.Map;
import lombok.experimental.UtilityClass;
import org.bukkit.permissions.Permissible;

/**
 * Removes the colour and style codes a player may not use in {@code /rename}.
 *
 * <p>{@code opencore.items.rename.color.<name>} unlocks a named colour ({@code green},
 * {@code dark_red} ...), {@code opencore.items.rename.color.hex} unlocks {@code #RRGGBB} forms,
 * and {@code opencore.items.rename.style.<bold|italic|underline|strikethrough|magic>} unlocks a
 * style. MiniMessage tags are never kept.
 */
@UtilityClass
class RenameFilter {
    private static final Map<Character, String> COLORS = Map.ofEntries(
            Map.entry('0', "black"), Map.entry('1', "dark_blue"), Map.entry('2', "dark_green"),
            Map.entry('3', "dark_aqua"), Map.entry('4', "dark_red"), Map.entry('5', "dark_purple"),
            Map.entry('6', "gold"), Map.entry('7', "gray"), Map.entry('8', "dark_gray"), Map.entry('9', "blue"),
            Map.entry('a', "green"), Map.entry('b', "aqua"), Map.entry('c', "red"), Map.entry('d', "light_purple"),
            Map.entry('e', "yellow"), Map.entry('f', "white"));
    private static final Map<Character, String> STYLES = Map.of(
            'k', "magic", 'l', "bold", 'm', "strikethrough", 'n', "underline", 'o', "italic");

    static String apply(Permissible who, String input) {
        StringBuilder out = new StringBuilder(input.length());
        boolean hex = PermissionHelper.has(who, "opencore.commands.rename.color.hex");
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (c == '<') {
                int end = input.indexOf('>', i);
                if (end > i) {
                    i = end + 1;
                    continue;
                }
            }
            if (c == '#' && isHex(input, i + 1)) {
                if (hex) {
                    out.append(input, i, i + 7);
                }
                i += 7;
                continue;
            }
            if ((c == '&' || c == '§') && i + 1 < input.length()) {
                char code = Character.toLowerCase(input.charAt(i + 1));
                if (code == '#' && isHex(input, i + 2)) {
                    if (hex) {
                        out.append(input, i, i + 8);
                    }
                    i += 8;
                    continue;
                }
                if (code == 'r') {
                    out.append("&r");
                    i += 2;
                    continue;
                }
                String color = COLORS.get(code);
                String style = STYLES.get(code);
                if (color != null || style != null) {
                    boolean allowed = color != null
                            ? PermissionHelper.has(who, "opencore.commands.rename.color." + color)
                            : PermissionHelper.has(who, "opencore.commands.rename.style." + style);
                    if (allowed) {
                        out.append('&').append(code);
                    }
                    i += 2;
                    continue;
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static boolean isHex(String text, int start) {
        if (start + 6 > text.length()) {
            return false;
        }
        for (int i = start; i < start + 6; i++) {
            if (Character.digit(text.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }
}
