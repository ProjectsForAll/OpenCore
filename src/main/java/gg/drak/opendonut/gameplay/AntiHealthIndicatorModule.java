package gg.drak.opendonut.gameplay;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import org.bukkit.Bukkit;

/**
 * Hides other players' real health from clients (so health-indicator mods show
 * nothing useful) by rewriting the health value in outgoing entity metadata.
 * Needs the packetevents plugin; without it this does nothing.
 */
public final class AntiHealthIndicatorModule implements Module {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private Object listener;

    @Override
    public void enable() {
        if (Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            try {
                listener = PacketHealthSpoof.register();
            } catch (Throwable throwable) {
                plugin.logWarning("Anti health indicator is off: packetevents could not be hooked ("
                        + throwable.getMessage() + ").");
            }
        } else {
            plugin.logInfo("packetevents is not installed; the anti health indicator is off.");
        }
    }

    @Override
    public void disable() {
        if (listener != null) {
            PacketHealthSpoof.unregister(listener);
            listener = null;
        }
    }
}
