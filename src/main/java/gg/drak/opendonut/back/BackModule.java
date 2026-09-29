package gg.drak.opendonut.back;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.locations.LocationService;

/** {@code /back} and {@code /dback}, backed by the shared {@link LocationService}. */
public final class BackModule implements Module {
    private final DonutSMPCore plugin;
    private final LocationService locations;

    public BackModule(DonutSMPCore plugin, LocationService locations) {
        this.plugin = plugin;
        this.locations = locations;
    }

    @Override
    public void enable() {
        new BackCommand(plugin, locations, false);
        new BackCommand(plugin, locations, true);
    }
}
