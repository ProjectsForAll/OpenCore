package gg.drak.opencore.staff;

import gg.drak.opencore.items.ItemCatalog;
import lombok.experimental.UtilityClass;
import org.bukkit.GameMode;

/** Creates every staff command (each must be declared in {@code plugin.yml}). */
@UtilityClass
class StaffCommands {
    static void register() {
        new PlayerStateCommands.Restore("heal", StaffModule.Pending.HEAL);
        new PlayerStateCommands.Restore("feed", StaffModule.Pending.FEED);
        new PlayerStateCommands.Restore("extinguish", StaffModule.Pending.EXTINGUISH);
        new PlayerStateCommands.Restore("air", StaffModule.Pending.AIR);
        new PlayerStateCommands.Fly();
        new PlayerStateCommands.FlySpeed();
        new PlayerStateCommands.God();
        new PlayerStateCommands.NoTarget();
        new PlayerStateCommands.Gamemode("gmc", GameMode.CREATIVE);
        new PlayerStateCommands.Gamemode("gms", GameMode.SURVIVAL);
        new PlayerStateCommands.Gamemode("gma", GameMode.ADVENTURE);
        new PlayerStateCommands.Gamemode("gmsp", GameMode.SPECTATOR);

        new TeleportCommands.Tp("tp");
        new TeleportCommands.Tp("tpo");
        new TeleportCommands.TpHere("tphere");
        new TeleportCommands.TpHere("tpohere");
        new TeleportCommands.TpPos("tppos");
        new TeleportCommands.TpPos("tpopos");

        new LayerCommands("jump", LayerCommands.Kind.JUMP);
        new LayerCommands("top", LayerCommands.Kind.TOP);
        new LayerCommands("down", LayerCommands.Kind.DOWN);
        new LayerCommands("upper", LayerCommands.Kind.UPPER);

        ItemCatalog.refresh();
        new ItemCommands.Item();
        new ItemCommands.Give();
        new ItemCommands.Hat();
        new ItemCommands.Head();

        new ModerationCommands.Freeze();
        new ModerationCommands.Sudo();
        new ModerationCommands.Broadcast();
        new ModerationCommands.Near();
        new ModerationCommands.FindPlayer();
        new ModerationCommands.Kill();
        new WipeCommand();
        new InvSee.Command();
    }
}
