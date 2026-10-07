package gg.drak.opendonut.ffa;

import gg.drak.opendonut.rules.Rule;
import gg.drak.opendonut.selection.Cuboid;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.GameMode;

/** A box where FFA rules apply, with the settings an admin changed from their defaults. */
final class FfaRegion {
    @Getter
    private final String id;
    @Getter @Setter
    private volatile Cuboid area;
    private final Map<RegionSetting, String> values = new ConcurrentHashMap<>();

    FfaRegion(String id, Cuboid area) {
        this.id = id;
        this.area = area;
    }

    String value(RegionSetting setting) {
        return values.getOrDefault(setting, setting.defaultValue());
    }

    /** Stores an already-normalized value; the default value clears the override. */
    void set(RegionSetting setting, String value) {
        if (value.equals(setting.defaultValue())) {
            values.remove(setting);
        } else {
            values.put(setting, value);
        }
    }

    boolean isSet(RegionSetting setting) {
        return values.containsKey(setting);
    }

    Rule rule(RegionSetting setting) {
        Rule rule = Rule.parse(value(setting));
        return rule == null ? Rule.UNSET : rule;
    }

    boolean bool(RegionSetting setting) {
        return Boolean.TRUE.equals(Rule.parseBoolean(value(setting)));
    }

    /** The gamemode players are put in on entering, or null when the region leaves it alone. */
    GameMode gamemode() {
        try {
            return GameMode.valueOf(value(RegionSetting.GAMEMODE).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /** Whether entering changes the player's gamemode or flight, which must then be put back on leaving. */
    boolean changesPlayerState() {
        return gamemode() != null || rule(RegionSetting.FLYABLE_FLIGHT) != Rule.UNSET;
    }
}
