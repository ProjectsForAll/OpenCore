package gg.drak.opendonut.staff;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.GameMode;

/** Creates every staff command (each must be declared in {@code plugin.yml}). */
final class StaffCommands {
    private StaffCommands() {
    }

    static void register(DonutSMPCore plugin, StaffModule staff) {
        new PlayerStateCommands.Restore(plugin, staff, "heal", StaffModule.Pending.HEAL);
        new PlayerStateCommands.Restore(plugin, staff, "feed", StaffModule.Pending.FEED);
        new PlayerStateCommands.Restore(plugin, staff, "extinguish", StaffModule.Pending.EXTINGUISH);
        new PlayerStateCommands.Restore(plugin, staff, "air", StaffModule.Pending.AIR);
        new PlayerStateCommands.Fly(plugin, staff);
        new PlayerStateCommands.FlySpeed(plugin, staff);
        new PlayerStateCommands.God(plugin, staff);
        new PlayerStateCommands.Gamemode(plugin, staff, "gmc", GameMode.CREATIVE);
        new PlayerStateCommands.Gamemode(plugin, staff, "gms", GameMode.SURVIVAL);
        new PlayerStateCommands.Gamemode(plugin, staff, "gma", GameMode.ADVENTURE);
        new PlayerStateCommands.Gamemode(plugin, staff, "gmsp", GameMode.SPECTATOR);

        new TeleportCommands.Tp(plugin, staff, "tp");
        new TeleportCommands.Tp(plugin, staff, "tpo");
        new TeleportCommands.TpHere(plugin, staff, "tphere");
        new TeleportCommands.TpHere(plugin, staff, "tpohere");
        new TeleportCommands.TpPos(plugin, staff, "tppos");
        new TeleportCommands.TpPos(plugin, staff, "tpopos");

        new LayerCommands(plugin, staff, "jump", LayerCommands.Kind.JUMP);
        new LayerCommands(plugin, staff, "top", LayerCommands.Kind.TOP);
        new LayerCommands(plugin, staff, "down", LayerCommands.Kind.DOWN);
        new LayerCommands(plugin, staff, "upper", LayerCommands.Kind.UPPER);

        new ItemCommands.Give(plugin, staff);
        new ItemCommands.Hat(plugin, staff);
        new ItemCommands.Head(plugin, staff);

        new ModerationCommands.Freeze(plugin, staff);
        new ModerationCommands.Sudo(plugin, staff);
        new ModerationCommands.Broadcast(plugin);
        new ModerationCommands.Near(plugin, staff);
        new ModerationCommands.FindPlayer(plugin);
        new ModerationCommands.Kill(plugin);
        new WipeCommand(plugin);

        InvSee invSee = new InvSee(plugin, plugin.inventories());
        plugin.registerListener(invSee);
        new InvSee.Command(plugin, staff, invSee);
    }
}
