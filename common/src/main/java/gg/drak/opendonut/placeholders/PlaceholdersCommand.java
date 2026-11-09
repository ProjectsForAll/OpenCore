package gg.drak.opendonut.placeholders;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.entity.Player;

/**
 * {@code /placeholders (<page>|<search> (page))}: every {@code %opendonut_*%} placeholder with
 * its value for the player running it, a page at a time. Clicking one copies it; hovering
 * shows the value as written, before colour codes are applied.
 */
final class PlaceholdersCommand extends OdCommand {
    private static final int PAGE_SIZE = 12;

    PlaceholdersCommand() {
        super("placeholders");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        String search = "";
        int page = 1;
        if (argCount(ctx) >= 1) {
            if (arg(ctx, 0).matches("\\d+")) {
                page = ctx.getIntArg(0).orElse(1);
            } else {
                search = arg(ctx, 0).toLowerCase(Locale.ROOT).replace("%", "").replaceFirst("^opendonut_", "");
                page = ctx.getIntArg(1).orElse(1);
            }
        }
        String filter = search;
        List<String> names = plugin.getValues().names().stream().filter(name -> name.contains(filter)).toList();
        if (names.isEmpty()) {
            msg(player, "placeholders.none", "search", search);
            return;
        }
        int pages = (names.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        int current = Compat.clamp(page, 1, pages);
        msg(player, "placeholders.header", "page", current, "pages", pages, "count", names.size());
        int start = (current - 1) * PAGE_SIZE;
        for (String name : names.subList(start, Math.min(names.size(), start + PAGE_SIZE))) {
            Text.send(player, line(player, name));
        }
        if (pages > 1) {
            String root = "/placeholders " + (search.isEmpty() ? "" : search + " ");
            Text.send(player, plugin.getMessages().component("placeholders.prev")
                    .clickEvent(ClickEvent.runCommand(root + Math.max(1, current - 1)))
                    .append(plugin.getMessages().component("placeholders.page", "page", current, "pages", pages))
                    .append(plugin.getMessages().component("placeholders.next")
                            .clickEvent(ClickEvent.runCommand(root + Math.min(pages, current + 1)))));
        }
    }

    private Component line(Player player, String name) {
        String token = "%opendonut_" + name + "%";
        String value = plugin.getValues().resolve(player, name);
        String raw = value == null ? "" : value;
        Component shown = Text.component(raw);
        if (Text.plain(shown).isBlank() && !raw.isBlank()) {
            // A value that is only colour codes (the colors_ placeholders) renders as nothing,
            // so it is shown as a swatch in that colour beside its code.
            shown = Text.component(raw + "■ ").append(Component.text(raw));
        }
        Component hover = plugin.getMessages().component("placeholders.hover").append(Component.text(raw));
        return Text.splice(plugin.getMessages().raw("placeholders.line", "placeholder", token), "%value%", shown)
                .hoverEvent(HoverEvent.showText(hover))
                .clickEvent(ClickEvent.copyToClipboard(token));
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? filter(plugin.getValues().names(), arg(ctx, 0)) : List.of();
    }
}
