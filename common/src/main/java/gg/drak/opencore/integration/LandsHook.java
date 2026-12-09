package gg.drak.opencore.integration;

import gg.drak.opencore.OpenCore;
import me.angeschossen.lands.api.LandsIntegration;
import me.angeschossen.lands.api.player.LandPlayer;
import me.angeschossen.lands.api.player.combat.CombatTag;
import org.bukkit.entity.Player;

/** The only class that references Lands' API; it is only loaded when Lands is installed. */
final class LandsHook {
    private static LandsIntegration integration;

    private LandsHook() {
    }

    private static LandsIntegration integration() {
        if (integration == null) {
            integration = LandsIntegration.of(OpenCore.getInstance());
        }
        return integration;
    }

    /**
     * Removes the player's Lands combat tag. A tag is shared by both fighters, so this also
     * ends it for the other side; tags the other side holds with someone else stay.
     */
    static void clearCombatTag(Player player) {
        LandPlayer landPlayer = integration().getLandPlayer(player.getUniqueId());
        if (landPlayer == null) {
            return;
        }
        CombatTag tag = landPlayer.getCombatTag();
        if (tag != null) {
            tag.remove();
        }
    }
}
