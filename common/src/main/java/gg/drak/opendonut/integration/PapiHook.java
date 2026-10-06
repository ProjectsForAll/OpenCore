package gg.drak.opendonut.integration;

import lombok.experimental.UtilityClass;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.OfflinePlayer;

/** The only class that references PlaceholderAPI's API. */
@UtilityClass
class PapiHook {
    static String apply(OfflinePlayer player, String text) {
        return PlaceholderAPI.setPlaceholders(player, text);
    }
}
