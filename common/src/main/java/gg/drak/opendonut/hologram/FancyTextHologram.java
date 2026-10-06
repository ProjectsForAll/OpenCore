package gg.drak.opendonut.hologram;

import de.oliver.fancyholograms.api.FancyHologramsPlugin;
import de.oliver.fancyholograms.api.HologramManager;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.data.property.Visibility;
import de.oliver.fancyholograms.api.hologram.Hologram;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

/**
 * The only class that references FancyHolograms' API. Holograms are packet-only and never
 * saved by FancyHolograms. FancyHolograms' own update task sends text and background
 * changes to viewers, since its data setters mark the hologram as changed.
 */
final class FancyTextHologram extends TextHologram {
    private final HologramManager manager = FancyHologramsPlugin.get().getHologramManager();
    private final TextHologramData data;
    private final Hologram hologram;
    /** The only player who sees this hologram, or null when everyone nearby does. */
    private final UUID viewer;

    FancyTextHologram(Location location, Player viewer, int viewDistance) {
        this.viewer = viewer == null ? null : viewer.getUniqueId();
        data = new TextHologramData("opendonut-" + UUID.randomUUID(), location);
        data.setBillboard(Display.Billboard.CENTER);
        data.setPersistent(false);
        data.setVisibilityDistance(Math.max(1, viewDistance));
        if (viewer != null) {
            data.setVisibility(Visibility.MANUAL);
        }
        data.setText(List.of(""));
        hologram = manager.create(data);
        allowViewer();
        manager.addHologram(hologram);
    }

    /**
     * FancyHolograms shows a MANUAL hologram to its "distant viewers" once they come in range,
     * and drops the player from that set as soon as it is shown. Any later hide that does not
     * put them back (a teleport, a respawn, a lost write to its unsynchronised multimap) would
     * leave the hologram hidden for good, so the viewer is re-added on every refresh. The set
     * is only safe to change on FancyHolograms' hologram thread.
     */
    private void allowViewer() {
        if (viewer != null) {
            FancyHologramsPlugin.get().getHologramThread().submit(() -> Visibility.ManualVisibility.addDistantViewer(hologram, viewer));
        }
    }

    /** False once FancyHolograms dropped the hologram, for example on its own reload. */
    @Override
    public boolean isValid() {
        return manager.getHologram(data.getName()).isPresent();
    }

    @Override
    protected void setText(Component text) {
        data.setText(List.of(MiniMessage.miniMessage().serialize(text)));
        allowViewer();
    }

    @Override
    protected void background(boolean transparent) {
        // A null background is the vanilla default.
        data.setBackground(transparent ? Hologram.TRANSPARENT : null);
    }

    @Override
    public boolean hidesByDistance() {
        return true;
    }

    /** FancyHolograms rewrites its holograms file on every removal, so callers keep holograms where they can. */
    @Override
    protected void despawn() {
        manager.removeHologram(hologram);
        FancyHologramsPlugin.get().getHologramThread().submit(() -> Visibility.ManualVisibility.remove(hologram));
    }
}
