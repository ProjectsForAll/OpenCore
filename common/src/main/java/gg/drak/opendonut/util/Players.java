package gg.drak.opendonut.util;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * Player lookups by exact name. {@link Bukkit#getPlayer(String)} matches name prefixes,
 * which is wrong for anything that pays, bans or kills the result.
 */
@UtilityClass
public class Players {
    public static Player exact(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        return Bukkit.getPlayerExact(name);
    }

    /**
     * An online player, or else a player the server has seen before, by exact name.
     * Never triggers a Mojang profile lookup.
     */
    public static Optional<OfflinePlayer> known(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return Optional.of(online);
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null && (cached.hasPlayedBefore() || cached.isOnline())) {
            return Optional.of(cached);
        }
        return Optional.empty();
    }

    public static String name(UUID uuid) {
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        String name = player.getName();
        return name == null ? uuid.toString().substring(0, 8) : name;
    }

    public static List<String> onlineNames(String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(lower))
                .sorted(Comparator.comparing(name -> name.toLowerCase(Locale.ROOT)))
                .toList();
    }
}
