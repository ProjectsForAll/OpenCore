package gg.drak.opendonut.hologram;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.integration.Integrations;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * A floating text hologram. Backed by FancyHolograms when that plugin is installed, and by
 * a non-persistent {@link org.bukkit.entity.TextDisplay} otherwise. Either way the
 * background follows {@link #TRANSPARENT_TOGGLE} from {@code config.yml}.
 */
public abstract class TextHologram {
    /** On: holograms have no background. Off: the vanilla translucent grey box. */
    public static final String TRANSPARENT_TOGGLE = "features.hologram-transparent-background-enabled";

    private static final Set<TextHologram> LIVE = ConcurrentHashMap.newKeySet();
    /** Set once FancyHolograms fails to create a hologram, so the rest of the session uses text displays. */
    private static volatile boolean fancyBroken;

    /** A hologram at {@code location} that everyone nearby sees. */
    public static TextHologram spawn(Location location) {
        return spawn(location, null, OpenDonut.getInstance().getConf().integer("holograms.view-distance", 48));
    }

    /**
     * A hologram at {@code location}, seen only by {@code viewer} when one is given, and
     * only within {@code viewDistance} blocks when FancyHolograms draws it.
     */
    public static TextHologram spawn(Location location, Player viewer, int viewDistance) {
        LIVE.removeIf(hologram -> !hologram.isValid());
        TextHologram hologram = null;
        if (!fancyBroken && Integrations.fancyHolograms()) {
            try {
                hologram = new FancyTextHologram(location, viewer, viewDistance);
            } catch (LinkageError | RuntimeException exception) {
                fancyBroken = true;
                OpenDonut.getInstance().logWarning("FancyHolograms could not create a hologram; using text displays instead: " + exception);
            }
        }
        if (hologram == null) {
            hologram = new DisplayTextHologram(location, viewer);
        }
        LIVE.add(hologram);
        return hologram;
    }

    public static boolean transparentBackground() {
        return OpenDonut.getInstance().getConf().bool(TRANSPARENT_TOGGLE, false);
    }

    /** Applies the current background setting to every live hologram. */
    public static void refreshBackgrounds() {
        boolean transparent = transparentBackground();
        for (TextHologram hologram : LIVE) {
            if (hologram.isValid()) {
                hologram.background(transparent);
            }
        }
    }

    /** Sets the text, and the background from the current setting. */
    public final void text(Component text) {
        background(transparentBackground());
        setText(text);
    }

    public final void remove() {
        LIVE.remove(this);
        despawn();
    }

    public abstract boolean isValid();

    /**
     * True when the hologram hides itself from viewers beyond its view distance, so it can be
     * kept while a viewer is away instead of being removed and spawned again.
     */
    public abstract boolean hidesByDistance();

    protected abstract void setText(Component text);

    protected abstract void background(boolean transparent);

    protected abstract void despawn();
}
