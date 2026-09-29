package gg.drak.opendonut.gameplay;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import org.bukkit.Bukkit;

/**
 * Hides other entities' real health from clients (so health-indicator mods show
 * nothing useful) by rewriting the health value in outgoing entity metadata.
 * Needs the packetevents plugin; without it this does nothing.
 */
public final class AntiHealthIndicatorModule implements Module {
    private final DonutSMPCore plugin;
    private Object listener;

    public AntiHealthIndicatorModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        if (Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            try {
                listener = PacketHealthSpoof.register(plugin);
            } catch (Throwable throwable) {
                plugin.getLogger().warning("Anti health indicator is off: packetevents could not be hooked ("
                        + throwable.getMessage() + ").");
            }
        } else {
            plugin.getLogger().info("packetevents is not installed; the anti health indicator is off.");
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
