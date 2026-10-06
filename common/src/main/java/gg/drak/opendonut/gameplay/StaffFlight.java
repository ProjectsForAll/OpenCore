package gg.drak.opendonut.gameplay;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.experimental.UtilityClass;

/**
 * Who has staff flight ({@code /fly}) switched on. Double jump also toggles
 * {@code allowFlight}, so it checks here before touching a player's flight flags;
 * the live flag alone cannot tell which feature set it.
 */
@UtilityClass
public class StaffFlight {
    private static final Set<UUID> FLYING = ConcurrentHashMap.newKeySet();

    public static boolean has(UUID uuid) {
        return FLYING.contains(uuid);
    }

    public static void set(UUID uuid, boolean enabled) {
        if (enabled) {
            FLYING.add(uuid);
        } else {
            FLYING.remove(uuid);
        }
    }
}
