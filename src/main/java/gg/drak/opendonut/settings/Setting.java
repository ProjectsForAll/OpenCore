package gg.drak.opendonut.settings;

import java.util.Locale;

/**
 * A per-player on/off preference from {@code /settings}. The id is the key used in
 * {@code guis/settings.yml} and in the database.
 */
public enum Setting {
    PUBLIC_CHAT(true),
    PRIVATE_MESSAGES(true),
    SERVER_MESSAGES(true),
    PAY_ALERTS(true),
    PAYMENTS(true),
    CHAINMAIL_ON_RESPAWN(true),
    DISABLE_MOB_SPAWNS(false),
    PLAYER_VISIBILITY(true),
    SCOREBOARD(true),
    TPA_CONFIRM_MENUS(true),
    TPA_REQUESTS(true),
    TPA_HERE_REQUESTS(true),
    TPA_AUTO_ACCEPT(false),
    TEAM_INVITES(true),
    TEAM_CHAT(true),
    SOUND_NOTIFICATIONS(true);

    private final boolean defaultValue;

    Setting(boolean defaultValue) {
        this.defaultValue = defaultValue;
    }

    public boolean defaultValue() {
        return defaultValue;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Setting byId(String id) {
        if (id == null) {
            return null;
        }
        try {
            return valueOf(id.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
