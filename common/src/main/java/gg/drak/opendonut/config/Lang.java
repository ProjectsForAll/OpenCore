package gg.drak.opendonut.config;

import gg.drak.opendonut.OpenDonut;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Menu and item text from {@code messages.yml}, for code that builds GUIs, item lore and
 * prompts rather than sending a chat message. Placeholders work as in {@link Messages}:
 * alternating name/value pairs written {@code %name%} in the file. A lore path may hold a
 * single line or a list.
 */
@UtilityClass
public class Lang {
    /** The text at {@code path} with placeholders applied, or an empty string. */
    public static String text(String path, Object... placeholders) {
        return OpenDonut.getInstance().getMessages().raw(path, placeholders);
    }

    /** The lines at {@code path}, for lore. */
    public static List<String> lines(String path, Object... placeholders) {
        return OpenDonut.getInstance().getMessages().lines(path, placeholders);
    }

    /** {@code path}'s text when {@code condition} holds, else {@code otherPath}'s. */
    public static String either(boolean condition, String path, String otherPath, Object... placeholders) {
        return text(condition ? path : otherPath, placeholders);
    }
}
