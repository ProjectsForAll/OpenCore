package gg.drak.opencore.placeholders;

import gg.drak.opencore.core.Module;
import gg.drak.opencore.integration.Integrations;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code /placeholders}, and the PlaceholderAPI expansions when PlaceholderAPI is installed:
 * {@code %opencore_...%}, plus {@code %opendonut_...%} with the same values for configs and
 * other plugins still written with the plugin's former name.
 */
public final class PlaceholdersModule implements Module {
    /** The identifier of the expansion kept for the plugin's former name. */
    static final String LEGACY_IDENTIFIER = "opendonut";

    private final List<Object> expansions = new ArrayList<>();

    @Override
    public void enable() {
        new PlaceholdersCommand();
        if (Integrations.placeholderApi()) {
            expansions.add(OpenCoreExpansion.create(null));
            expansions.add(OpenCoreExpansion.create(LEGACY_IDENTIFIER));
        }
    }

    @Override
    public void disable() {
        expansions.forEach(OpenCoreExpansion::remove);
        expansions.clear();
    }
}
