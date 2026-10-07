package gg.drak.opendonut.toggles;

import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.util.Durations;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;

/**
 * {@code /<toggle> <on|off|status|temp> (duration)} for a {@link ServerToggle}. Messages
 * come from {@code <messages>.*} in {@code messages.yml}; the permission is set on the
 * command in {@code plugin.yml}.
 */
final class ToggleCommand extends OdCommand {
    private final ServerToggle toggle;
    private final String messages;

    ToggleCommand(String name, ServerToggle toggle, String messages) {
        super(name);
        this.toggle = toggle;
        this.messages = messages;
    }

    @Override
    protected void execute(CommandContext ctx) {
        switch (arg(ctx, 0).toLowerCase(Locale.ROOT)) {
            case "on" -> {
                toggle.set(true);
                msg(ctx, messages + ".turned-on");
            }
            case "off" -> {
                toggle.set(false);
                msg(ctx, messages + ".turned-off");
            }
            case "status" -> msg(ctx, messages + ".status", "status", toggle.describe());
            case "temp" -> {
                long millis = Durations.tryParseMillis(arg(ctx, 1));
                if (millis <= 0) {
                    msg(ctx, "toggles.invalid-duration");
                    return;
                }
                toggle.enableFor(millis);
                msg(ctx, messages + ".temp", "duration", Durations.format(Math.max(1000, millis)));
            }
            default -> msg(ctx, messages + ".usage");
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return filter(List.of("on", "off", "status", "temp"), arg(ctx, 0));
        }
        if (argCount(ctx) == 2 && arg(ctx, 0).equalsIgnoreCase("temp")) {
            return filter(List.of("30t", "10s", "5m", "1h", "1d"), arg(ctx, 1));
        }
        return List.of();
    }
}
