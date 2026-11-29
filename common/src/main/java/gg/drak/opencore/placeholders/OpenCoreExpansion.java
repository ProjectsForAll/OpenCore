package gg.drak.opencore.placeholders;

import gg.drak.opencore.OpenCore;
import host.plas.bou.compat.papi.expansion.BetterExpansion;
import host.plas.bou.compat.papi.expansion.PlaceholderContext;
import org.jetbrains.annotations.Nullable;

/**
 * {@code %<identifier>_<value>%} for PlaceholderAPI, by default {@code %opencore_<value>%};
 * the values are {@link PlayerValues}'s. Only loaded when PlaceholderAPI is installed.
 */
final class OpenCoreExpansion extends BetterExpansion {
    private OpenCoreExpansion(String identifier) {
        super(
                OpenCore.getInstance(),
                identifier,
                OpenCore.getInstance().getDescription().getAuthors().get(0),
                OpenCore.getInstance().getDescription().getVersion(),
                true,
                true
        );
    }

    /** @param identifier the placeholder prefix, or null for the plugin's name */
    static Object create(String identifier) {
        return new OpenCoreExpansion(identifier != null ? identifier : OpenCore.getInstance().getDescription().getName());
    }

    static void remove(Object expansion) {
        if (expansion instanceof OpenCoreExpansion own) {
            own.unregister();
        }
    }

    @Override
    public @Nullable String replace(PlaceholderContext context) {
        OpenCore plugin = OpenCore.getInstance();
        if (plugin == null || plugin.getValues() == null) {
            return null;
        }
        return plugin.getValues().resolve(context.getPlayer(), context.getRawParams());
    }
}
