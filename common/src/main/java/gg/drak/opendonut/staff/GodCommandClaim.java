package gg.drak.opendonut.staff;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.util.Compat;
import host.plas.bou.scheduling.TaskManager;
import java.util.Map;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.entity.Player;

/**
 * Makes {@code /god} OpenDonut's toggle. WorldGuard registers its own {@code /god} (which only
 * switches god mode on) and {@code /ungod} when it enables, which is before OpenDonut since
 * OpenDonut softdepends it, so the bare {@code god} label would otherwise go to WorldGuard and
 * OpenDonut's command would only answer to {@code /opendonut:god}. One tick after startup,
 * once every plugin has registered its commands, {@code god} is pointed at OpenDonut's command
 * and any other plugin's {@code ungod} is removed, since {@code /god} switches god mode both ways.
 * WorldGuard's own command stays reachable as {@code /worldguard:god}.
 */
@UtilityClass
class GodCommandClaim {
    private static final String GOD = "god";
    private static final String UNGOD = "ungod";

    static void schedule() {
        TaskManager.runTaskLater(GodCommandClaim::claim, 1L);
    }

    private static void claim() {
        OpenDonut plugin = OpenDonut.getInstance();
        PluginCommand own = plugin.getCommand(GOD);
        if (own == null) {
            return;
        }
        try {
            CommandMap map = Compat.commandMap();
            Map<String, Command> known = Compat.knownCommands(map);
            boolean changed = false;
            if (known.get(GOD) != own) {
                known.put(GOD, own);
                changed = true;
            }
            Command ungod = known.get(UNGOD);
            if (ungod != null && !ownedBy(ungod, plugin)) {
                ungod.unregister(map);
                known.values().removeIf(existing -> existing == ungod);
                changed = true;
            }
            if (changed) {
                Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
            }
        } catch (RuntimeException exception) {
            plugin.logWarning("Could not take over /god; another plugin's /god may answer instead. (" + exception + ")");
        }
    }

    private static boolean ownedBy(Command command, OpenDonut plugin) {
        return command instanceof PluginIdentifiableCommand identifiable && identifiable.getPlugin() == plugin;
    }
}
