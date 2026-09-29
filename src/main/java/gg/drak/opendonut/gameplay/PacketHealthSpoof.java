package gg.drak.opendonut.gameplay;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/** The only class that references packetevents; loaded only when it is installed. */
final class PacketHealthSpoof extends PacketListenerAbstract {
    /** Living entity health is metadata index 9 (a float). */
    private static final int HEALTH_INDEX = 9;

    private final DonutSMPCore plugin;

    private PacketHealthSpoof(DonutSMPCore plugin) {
        super(PacketListenerPriority.NORMAL);
        this.plugin = plugin;
    }

    static Object register(DonutSMPCore plugin) {
        PacketHealthSpoof listener = new PacketHealthSpoof(plugin);
        return PacketEvents.getAPI().getEventManager().registerListener(listener);
    }

    static void unregister(Object listener) {
        if (listener instanceof PacketListenerCommon common) {
            PacketEvents.getAPI().getEventManager().unregisterListener(common);
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.ENTITY_METADATA
                || !plugin.conf().bool("anti-health-indicator.enabled", true)
                || !(event.getPlayer() instanceof Player viewer)) {
            return;
        }
        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(event);
        int entityId = packet.getEntityId();
        Entity vehicle = viewer.getVehicle();
        if (entityId == viewer.getEntityId() || (vehicle != null && vehicle.getEntityId() == entityId)) {
            return;
        }
        float fake = (float) plugin.conf().decimal("anti-health-indicator.fake-health", 20.0);
        boolean changed = false;
        for (EntityData<?> data : packet.getEntityMetadata()) {
            if (data.getIndex() == HEALTH_INDEX && data.getValue() instanceof Float health && health > 0F) {
                @SuppressWarnings("unchecked")
                EntityData<Float> healthData = (EntityData<Float>) data;
                healthData.setValue(fake);
                changed = true;
            }
        }
        if (changed) {
            event.markForReEncode(true);
        }
    }
}
