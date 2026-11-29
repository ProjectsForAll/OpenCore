package gg.drak.opencore.back;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.locations.LocationService;

/** {@code /back} and {@code /dback}, backed by the shared {@link LocationService}. */
public final class BackModule implements Module {
    private final LocationService locations = OpenCore.getInstance().getLocations();

    @Override
    public void enable() {
        new BackCommand(false);
        new BackCommand(true);
    }
}
