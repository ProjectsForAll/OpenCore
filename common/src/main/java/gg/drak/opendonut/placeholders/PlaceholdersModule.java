package gg.drak.opendonut.placeholders;

import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.integration.Integrations;

/** {@code /placeholders}, and the {@code %opendonut_...%} PlaceholderAPI expansion when PlaceholderAPI is installed. */
public final class PlaceholdersModule implements Module {
    private Object expansion;

    @Override
    public void enable() {
        new PlaceholdersCommand();
        if (Integrations.placeholderApi()) {
            expansion = OpenDonutExpansion.create();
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
