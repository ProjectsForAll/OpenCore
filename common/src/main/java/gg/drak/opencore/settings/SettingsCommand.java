package gg.drak.opencore.settings;

import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /settings} — opens the personal preferences menu. */
final class SettingsCommand extends OcCommand {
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
