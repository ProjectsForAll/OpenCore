package gg.drak.opendonut.settings;

import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /settings} — opens the personal preferences menu. */
final class SettingsCommand extends OdCommand {
    SettingsCommand() {
        super("settings", "settings");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null) {
            new SettingsMenu(player).open();
        }
    }
}
