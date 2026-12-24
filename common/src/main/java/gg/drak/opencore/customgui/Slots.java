package gg.drak.opencore.customgui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.bukkit.configuration.ConfigurationSection;

/** Reads the slots a custom GUI item fills: {@code slot: 13} or {@code slots: [10, "12-16"]}. */
@UtilityClass
class Slots {
    /** The most slots a chest menu has. */
    static final int MAX = 54;

    private static final Pattern RANGE = Pattern.compile("(\\d{1,2})(?:\\s*-\\s*(\\d{1,2}))?");

    /**
     * Every slot of {@code item} inside a menu of {@code size} slots, in the order written.
     * Entries that are not slots of the menu are described in {@code problems}.
     */
    static Set<Integer> of(ConfigurationSection item, int size, List<String> problems) {
        List<String> entries = new ArrayList<>();
        for (String key : List.of("slot", "slots")) {
            if (item.isList(key)) {
                entries.addAll(item.getStringList(key));
            } else if (item.contains(key)) {
                entries.add(String.valueOf(item.get(key)));
            }
        }
        Set<Integer> slots = new LinkedHashSet<>();
        for (String entry : entries) {
            Matcher matcher = RANGE.matcher(entry.trim());
            if (!matcher.matches()) {
                problems.add("'" + entry + "' is not a slot");
                continue;
            }
            int from = Integer.parseInt(matcher.group(1));
            int to = matcher.group(2) == null ? from : Integer.parseInt(matcher.group(2));
            if (from > to || to >= size) {
                problems.add("slot " + entry + " is outside 0-" + (size - 1));
                continue;
            }
            for (int slot = from; slot <= to; slot++) {
                slots.add(slot);
            }
        }
        if (entries.isEmpty()) {
            problems.add("it has no slot");
        }
        return slots;
    }
}