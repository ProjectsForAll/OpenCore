package gg.drak.opendonut.placeholders;

import gg.drak.opendonut.OpenDonut;
import host.plas.bou.compat.papi.expansion.BetterExpansion;
import host.plas.bou.compat.papi.expansion.PlaceholderContext;
import org.jetbrains.annotations.Nullable;

/**
 * {@code %opendonut_<value>%} for PlaceholderAPI; the values are {@link PlayerValues}'s.
 * Only loaded when PlaceholderAPI is installed.
 */
final class OpenDonutExpansion extends BetterExpansion {
    private OpenDonutExpansion() {
        super(
                OpenDonut.getInstance(),
                OpenDonut.getInstance().getPluginMeta().getName(),
                OpenDonut.getInstance().getPluginMeta().getAuthors().getFirst(),
                OpenDonut.getInstance().getPluginMeta().getVersion(),
                true,
                true
        );
    }

    static Object create() {
        return new OpenDonutExpansion();
    }

    static void remove(Object expansion) {
        if (expansion instanceof OpenDonutExpansion own) {
            own.unregister();
        }
    }

    @Override
    public @Nullable String replace(PlaceholderContext context) {
        OpenDonut plugin = OpenDonut.getInstance();
        if (plugin == null || plugin.getValues() == null) {
            return null;
        }
        return plugin.getValues().resolve(context.getPlayer(), context.getRawParams());
    }
}
