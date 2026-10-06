package gg.drak.opendonut.gameplay;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.registry.FlagConflictException;
import com.sk89q.worldguard.protection.flags.registry.FlagRegistry;
import lombok.experimental.UtilityClass;
import org.bukkit.entity.Player;

/**
 * The {@code double-jump-allowed} WorldGuard flag. The only class that references
 * WorldGuard's API; it is only loaded when WorldGuard is installed. The flag must be
 * registered while plugins load, before WorldGuard enables.
 */
@UtilityClass
class DoubleJumpFlag {
    static final String NAME = "double-jump-allowed";
    private static StateFlag flag;

    static void register() {
        FlagRegistry registry = WorldGuard.getInstance().getFlagRegistry();
        StateFlag created = new StateFlag(NAME, false);
        try {
            registry.register(created);
            flag = created;
        } catch (FlagConflictException conflict) {
            Flag<?> existing = registry.get(NAME);
            flag = existing instanceof StateFlag state ? state : null;
        }
    }

    static boolean allows(Player player) {
        if (flag == null) {
            Flag<?> existing = WorldGuard.getInstance().getFlagRegistry().get(NAME);
            flag = existing instanceof StateFlag state ? state : null;
            if (flag == null) {
                return false;
            }
        }
        return WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery()
                .testState(BukkitAdapter.adapt(player.getLocation()), WorldGuardPlugin.inst().wrapPlayer(player), flag);
    }
}
