package gg.drak.opendonut.hologram;

import gg.drak.opendonut.OpenDonut;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

/**
 * A hologram drawn by a real text display entity. The entity is not saved with the world,
 * so it disappears when its chunk unloads and {@link #isValid()} turns false.
 */
final class DisplayTextHologram extends TextHologram {
    private static final Color TRANSPARENT = Color.fromARGB(0, 0, 0, 0);
    /** The vanilla text display background: black at a quarter opacity. */
    private static final Color DEFAULT = Color.fromARGB(0x40000000);

    private final TextDisplay display;

    DisplayTextHologram(Location location, Player viewer) {
        display = location.getWorld().spawn(location, TextDisplay.class, entity -> {
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setPersistent(false);
            entity.setDefaultBackground(false);
            if (viewer != null) {
                entity.setVisibleByDefault(false);
            }
        });
        if (viewer != null) {
            viewer.showEntity(OpenDonut.getInstance(), display);
        }
    }

    @Override
    public boolean isValid() {
        return display.isValid();
    }

    @Override
    protected void setText(Component text) {
        display.text(text);
    }

    @Override
    protected void background(boolean transparent) {
        display.setBackgroundColor(transparent ? TRANSPARENT : DEFAULT);
    }

    @Override
    public boolean hidesByDistance() {
        return false;
    }

    @Override
    protected void despawn() {
        display.remove();
    }
}
