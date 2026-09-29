package gg.drak.opendonut.homes;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/**
 * {@code /sethome (name)} — saves a home in the next free slot, or moves the home that
 * already has that name.
 */
final class SetHomeCommand extends OdCommand {
    private final HomesModule homes;

    SetHomeCommand(DonutSMPCore plugin, HomesModule homes) {
        super(plugin, "sethome", "homes");
        this.homes = homes;
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        String name = argCount(ctx) >= 1 ? joinFrom(ctx, 0).trim() : null;
        if (name != null) {
            if (name.length() > homes.maxNameLength() || !HomesModule.validName(name)) {
                msg(player, "homes.invalid-name", "max", homes.maxNameLength());
                return;
            }
            HomesModule.Home existing = homes.find(player.getUniqueId(), name);
            if (existing != null && existing.name() != null) {
                homes.set(player, existing.slot(), existing.name(), player.getLocation());
                msg(player, "homes.set-named", "name", existing.name());
                return;
            }
        }
        int slot = homes.nextFreeSlot(player);
        if (slot > homes.limit(player)) {
            msg(player, "homes.limit-reached");
            return;
        }
        homes.set(player, slot, name, player.getLocation());
        if (name == null) {
            msg(player, "homes.set", "number", slot);
        } else {
            msg(player, "homes.set-named", "name", name);
        }
    }
}
