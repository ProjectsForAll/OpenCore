package gg.drak.opendonut.placeholders;

import gg.drak.opendonut.DonutSMPCore;
import host.plas.bou.compat.papi.expansion.BetterExpansion;
import host.plas.bou.compat.papi.expansion.PlaceholderContext;
import org.jetbrains.annotations.Nullable;

/**
 * {@code %opendonut_<value>%} for PlaceholderAPI; the values are {@link PlayerValues}'s.
 * Only loaded when PlaceholderAPI is installed.
 */
final class OpenDonutExpansion extends BetterExpansion {
    private OpenDonutExpansion(DonutSMPCore plugin) {
        super(plugin, "opendonut", "MS STUDIOS", plugin.getPluginMeta().getVersion(), true, true);
    }

    static Object create(DonutSMPCore plugin) {
        return new OpenDonutExpansion(plugin);
    }

    static void remove(Object expansion) {
        if (expansion instanceof OpenDonutExpansion own) {
            own.unregister();
        }
    }

    @Override
    public @Nullable String replace(PlaceholderContext context) {
        DonutSMPCore plugin = DonutSMPCore.getInstance();
        if (plugin == null || plugin.values() == null) {
            return null;
        }
        return plugin.values().resolve(context.getPlayer(), context.getRawParams());
    }
}
