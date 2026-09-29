package gg.drak.opendonut.placeholders;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.integration.Integrations;

/** Registers the {@code %opendonut_...%} PlaceholderAPI expansion when PlaceholderAPI is installed. */
public final class PlaceholdersModule implements Module {
    private final DonutSMPCore plugin;
    private Object expansion;

    public PlaceholdersModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        if (Integrations.placeholderApi()) {
            expansion = OpenDonutExpansion.create(plugin);
        }
    }

    @Override
    public void disable() {
        if (expansion != null) {
            OpenDonutExpansion.remove(expansion);
            expansion = null;
        }
    }
}
