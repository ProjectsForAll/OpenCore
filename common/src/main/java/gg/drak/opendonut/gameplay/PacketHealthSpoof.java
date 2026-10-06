package gg.drak.opendonut.gameplay;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import gg.drak.opendonut.OpenDonut;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * The only class that references packetevents; loaded only when it is installed.
 *
 * <p>Only players' health is rewritten. Metadata index 9 means different things on
 * different entity types (on interaction entities it is the hitbox height), so the
 * packet's entity id is checked against the online players first.
 */
final class PacketHealthSpoof extends PacketListenerAbstract implements Listener {
    /** A player's health is metadata index 9 (a float). */
    private static final int HEALTH_INDEX = 9;

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Set<Integer> playerIds = ConcurrentHashMap.newKeySet();

    private PacketHealthSpoof() {
        super(PacketListenerPriority.NORMAL);
    }

    static Object register() {
        OpenDonut plugin = OpenDonut.getInstance();
        PacketHealthSpoof listener = new PacketHealthSpoof();
        for (Player online : Bukkit.getOnlinePlayers()) {
            listener.playerIds.add(online.getEntityId());
        }
        plugin.registerListener((Listener) listener);
        return PacketEvents.getAPI().getEventManager().registerListener(listener);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        playerIds.add(event.getPlayer().getEntityId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        playerIds.remove(event.getPlayer().getEntityId());
    }

    static void unregister(Object listener) {
        if (listener instanceof PacketListenerCommon common) {
            PacketEvents.getAPI().getEventManager().unregisterListener(common);
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.ENTITY_METADATA
                || !plugin.getConf().bool("anti-health-indicator.enabled", true)
                || !(event.getPlayer() instanceof Player viewer)) {
            return;
        }
        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(event);
        int entityId = packet.getEntityId();
        if (entityId == viewer.getEntityId() || !playerIds.contains(entityId)) {
            return;
        }
        float fake = (float) plugin.getConf().decimal("anti-health-indicator.fake-health", 20.0);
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
