package gg.drak.opendonut.back;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.locations.LocationService;

/** {@code /back} and {@code /dback}, backed by the shared {@link LocationService}. */
public final class BackModule implements Module {
    private final LocationService locations = OpenDonut.getInstance().getLocations();

    @Override
    public void enable() {
        new BackCommand(false);
        new BackCommand(true);
    }
}
