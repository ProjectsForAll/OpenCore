package gg.drak.opencore.util;

import java.util.Locale;
import lombok.experimental.UtilityClass;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;

/** Sounds and sound categories named in config files. */
@UtilityClass
public class Sounds {
    /**
     * A sound by constant name ({@code ENTITY_FIREWORK_ROCKET_LAUNCH}) or key
     * ({@code entity.firework_rocket.launch}), or null when the server has no such sound.
     * The constant is read by reflection because {@code Sound} is an enum on older servers
     * and an interface of registry constants on newer ones.
     */
    public static Sound byName(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        try {
            Object constant = Sound.class.getField(name.toUpperCase(Locale.ROOT)).get(null);
            if (constant instanceof Sound sound) {
                return sound;
            }
        } catch (ReflectiveOperationException ignored) {
            // Not a constant name; try it as a registry key below.
        }
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return key == null ? null : Registry.SOUNDS.get(key);
    }

    /** A sound category by name ({@code MASTER}, {@code players} ...), or {@code fallback} when there is none. */
    public static SoundCategory category(String name, SoundCategory fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        try {
            return SoundCategory.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return fallback;
        }
    }
}
