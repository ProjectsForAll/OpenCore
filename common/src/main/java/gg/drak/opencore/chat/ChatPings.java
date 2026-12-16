package gg.drak.opencore.chat;

import gg.drak.opencore.util.Text;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;

/**
 * Finds player names in a chat message and highlights them. Names match in any case, and
 * only as whole words: {@code Steve} is not found in {@code Steven}.
 *
 * @param <T> what a name belongs to (the player)
 */
final class ChatPings<T> {
    private final Map<String, String> shown = new TreeMap<>();
    private final Map<String, Set<T>> owners = new TreeMap<>();

    /** Adds a name of {@code owner}, without colour codes. Several owners may share a name. */
    void add(String name, T owner) {
        if (name.isBlank()) {
            return;
        }
        String key = name.toLowerCase(Locale.ROOT);
        shown.putIfAbsent(key, name);
        owners.computeIfAbsent(key, ignored -> new HashSet<>()).add(owner);
    }

    /**
     * {@code message} with every name shown as {@code format} ({@code %name%} is the name).
     *
     * @param literal text in which names are not looked for, or empty for none
     * @param pinged receives the owners of the names found
     */
    Component highlight(Component message, String format, String literal, Collection<? super T> pinged) {
        if (shown.isEmpty()) {
            return message;
        }
        // Longest first, so "Steve Jr" wins over "Steve".
        String names = shown.keySet().stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .map(Pattern::quote)
                .collect(Collectors.joining("|", "(?<![A-Za-z0-9_])(?:", ")(?![A-Za-z0-9_])"));
        String regex = literal.isEmpty() ? names : Pattern.quote(literal) + "|" + names;
        return message.replaceText(TextReplacementConfig.builder()
                .match(Pattern.compile(regex, Pattern.CASE_INSENSITIVE))
                .replacement((match, original) -> {
                    String key = match.group().toLowerCase(Locale.ROOT);
                    if (!shown.containsKey(key) || match.group().equalsIgnoreCase(literal)) {
                        return original;
                    }
                    pinged.addAll(owners.get(key));
                    // The empty parent takes over the surrounding style and children, which
                    // keeps the highlight's own style from reaching the text after it.
                    return Component.empty().append(Text.component(format.replace("%name%", shown.get(key))));
                })
                .build());
    }
}
