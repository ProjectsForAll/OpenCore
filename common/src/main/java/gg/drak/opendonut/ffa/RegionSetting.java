package gg.drak.opendonut.ffa;

import gg.drak.opendonut.rules.Rule;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.GameMode;

/**
 * One setting of an FFA region, set with {@code /ffa region edit <region-id> setting <setting> <value>}.
 * A region stores only the settings changed from {@link #defaultValue()}.
 */
enum RegionSetting {
    DROP_ITEMS_ON_DEATH("drop-items-on-death", Kind.BOOLEAN, "f"),
    KEEP_INVENTORY("keep-inventory", Kind.BOOLEAN, "f"),
    ITEM_DURABILITY("item-durability", Kind.BOOLEAN, "f"),
    BREAK_BLOCKS("break-blocks", Kind.RULE, "u"),
    PLACE_BLOCKS("place-blocks", Kind.RULE, "u"),
    ITEM_DROP("item-drop", Kind.RULE, "d"),
    ITEM_PICKUP("item-pickup", Kind.RULE, "d"),
    EXP_DROP("exp-drop", Kind.RULE, "u"),
    EXP_PICKUP("exp-pickup", Kind.RULE, "u"),
    ELYTRA_FLIGHT("elytra-flight", Kind.RULE, "d"),
    FLYABLE_FLIGHT("flyable-flight", Kind.RULE, "u"),
    GAMEMODE("gamemode", Kind.GAMEMODE, "adventure");

    enum Kind { BOOLEAN, RULE, GAMEMODE }

    private final String key;
    private final Kind kind;
    private final String defaultValue;

    RegionSetting(String key, Kind kind, String defaultValue) {
        this.key = key;
        this.kind = kind;
        this.defaultValue = defaultValue;
    }

    String key() {
        return key;
    }

    Kind kind() {
        return kind;
    }

    String defaultValue() {
        return defaultValue;
    }

    /** The canonical stored form of {@code input}, or null when it isn't valid for this setting. */
    String normalize(String input) {
        if (input == null) {
            return null;
        }
        return switch (kind) {
            case BOOLEAN -> {
                Boolean value = Rule.parseBoolean(input);
                yield value == null ? null : value ? "t" : "f";
            }
            case RULE -> {
                Rule rule = Rule.parse(input);
                yield rule == null ? null : rule.code();
            }
            case GAMEMODE -> {
                String value = input.trim().toLowerCase(Locale.ROOT);
                if (value.equals("u") || value.equals("unset")) {
                    yield "unset";
                }
                yield Arrays.stream(GameMode.values()).anyMatch(mode -> mode.name().equalsIgnoreCase(value)) ? value : null;
            }
        };
    }

    /** The values offered in tab completion. */
    List<String> suggestions() {
        return switch (kind) {
            case BOOLEAN -> List.of("true", "false");
            case RULE -> List.of("allow", "deny", "unset");
            case GAMEMODE -> List.of("adventure", "survival", "creative", "spectator", "unset");
        };
    }

    static RegionSetting byKey(String key) {
        for (RegionSetting setting : values()) {
            if (setting.key.equalsIgnoreCase(key)) {
                return setting;
            }
        }
        return null;
    }
}
