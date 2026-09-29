package gg.drak.opendonut.integration;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.OfflinePlayer;

/** The only class that references PlaceholderAPI's API. */
final class PapiHook {
    private PapiHook() {
    }

    static String apply(OfflinePlayer player, String text) {
        return PlaceholderAPI.setPlaceholders(player, text);
    }
}
