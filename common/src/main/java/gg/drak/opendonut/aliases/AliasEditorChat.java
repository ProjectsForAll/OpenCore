package gg.drak.opendonut.aliases;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.util.Text;
import gg.drak.opendonut.OpenDonut;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.entity.Player;

/**
 * The clickable chat views of {@code /aliaseditor}: the alias list, one alias's command
 * lines and its tab suggestions. Every button runs an {@code /aliaseditor} subcommand, so
 * the views and the typed commands share one code path. Text lives under
 * {@code aliases.editor} in messages.yml.
 */
final class AliasEditorChat {
    static final int PAGE_SIZE = 10;
    private static final int SHORTEN = 50;
    private static final String ROOT = "/aliaseditor ";

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final AliasModule aliases;

    AliasEditorChat(AliasModule aliases) {
        this.aliases = aliases;
    }

    void showList(Player player, int page) {
        List<String> names = new ArrayList<>(aliases.names());
        Collections.sort(names);
        int pages = Math.max(1, (names.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int current = Compat.clamp(page, 1, pages);
        Text.send(player, header(text("list-title")));
        int start = (current - 1) * PAGE_SIZE;
        for (int index = start; index < Math.min(names.size(), start + PAGE_SIZE); index++) {
            String name = names.get(index);
            Text.send(player, button("delete", hover("delete-hover", "target", "/" + name), ROOT + "confirmdelete " + name)
                    .append(Component.space())
                    .append(component("number", "number", number(index + 1)))
                    .append(button("alias", HoverEvent.showText(aliasHover(name)), ROOT + "info " + name, "alias", name)));
        }
        Text.send(player, button("add", hover("add-hover"), ROOT + "new")
                .append(Component.space())
                .append(component("number", "number", number(names.size() + 1))));
        if (pages > 1) {
            Text.send(player, button("prev", null, ROOT + "list " + Math.max(1, current - 1))
                    .append(component("page", "page", current, "pages", pages))
                    .append(button("next", null, ROOT + "list " + Math.min(pages, current + 1))));
        }
    }

    void showAlias(Player player, String name) {
        List<String> lines = aliases.lines(name);
        String permission = aliases.permissionOf(name);
        Text.send(player, header("/" + name));
        Text.send(player, toggle(aliases.enabled(name), "enabled", hover("enabled-hover"), ROOT + "toggle " + name)
                .append(toggle(!permission.isBlank(), "permission", permission.isBlank()
                        ? hover("permission-off-hover", "alias", name)
                        : hover("permission-on-hover", "permission", permission, "alias", name), ROOT + "toggleperm " + name))
                .append(toggle(!aliases.tabs(name).isEmpty(), "tabs", hover("tabs-hover"), ROOT + "tabs " + name)));
        Text.send(player, header(text("commands-title")));
        for (int index = 0; index < lines.size(); index++) {
            int number = index + 1;
            Text.send(player, button("delete", hover("delete-hover", "target", number), ROOT + "confirmdelete " + name + " " + number)
                    .append(Component.space())
                    .append(component("number", "number", number(number)))
                    .append(button("up", hover("up-hover"), ROOT + "moveup " + name + " " + number))
                    .append(button("down", hover("down-hover"), ROOT + "movedown " + name + " " + number))
                    .append(Component.space())
                    .append(button("line", hover("line-hover"), ROOT + "editline " + name + " " + number, "line", shorten(lines.get(index)))));
        }
        Text.send(player, button("add", hover("add-hover"), ROOT + "addline " + name)
                .append(Component.space())
                .append(component("number", "number", number(lines.size() + 1))));
        Text.send(player, button("back", hover("back-hover"), ROOT + "list"));
    }

    void showTabs(Player player, String name) {
        List<String> tabs = aliases.tabs(name);
        Text.send(player, header("/" + name));
        Text.send(player, header(text("tabs-title")));
        for (int index = 0; index < tabs.size(); index++) {
            int number = index + 1;
            Text.send(player, button("delete", hover("delete-hover", "target", tabs.get(index)),
                    ROOT + "confirmdeletetab " + name + " " + number)
                    .append(Component.space())
                    .append(component("number", "number", number(number)))
                    .append(component("line", "line", tabs.get(index))));
        }
        Text.send(player, button("add", hover("add-hover"), ROOT + "addtab " + name)
                .append(Component.space())
                .append(component("number", "number", number(tabs.size() + 1))));
        Text.send(player, button("back", hover("back-hover"), ROOT + "info " + name));
    }

    /** The click-to-confirm line before {@code command} removes {@code target}. */
    void confirm(Player player, String target, String command) {
        Text.send(player, button("confirm-delete", hover("confirm-hover"), command, "target", target));
    }

    /**
     * A button that pastes {@code current} into the chat box, shown with a line edit prompt.
     * A leading {@code /} is left off: sent with it, the line would run as a command instead
     * of answering the prompt, and alias lines run the same with or without it.
     */
    void paste(Player player, String current) {
        String text = current.startsWith("/") ? current.substring(1) : current;
        Text.send(player, component("paste").clickEvent(ClickEvent.suggestCommand(text)).hoverEvent(hover("paste-hover")));
    }

    private Component aliasHover(String name) {
        List<String> lines = aliases.lines(name);
        Component hover = component("alias-hover", "alias", name);
        if (lines.isEmpty()) {
            return hover.append(Component.newline()).append(component("no-commands"));
        }
        for (String line : lines) {
            hover = hover.append(Component.newline()).append(component("line", "line", shorten(line)));
        }
        return hover;
    }

    private Component header(String title) {
        return component("header", "title", title);
    }

    private Component toggle(boolean on, String label, HoverEvent<Component> hover, String command) {
        return component(on ? "active" : "inactive").append(component(label)).hoverEvent(hover).clickEvent(ClickEvent.runCommand(command));
    }

    private Component button(String key, HoverEvent<Component> hover, String command, Object... placeholders) {
        Component button = component(key, placeholders).clickEvent(ClickEvent.runCommand(command));
        return hover == null ? button : button.hoverEvent(hover);
    }

    private HoverEvent<Component> hover(String key, Object... placeholders) {
        return HoverEvent.showText(component(key, placeholders));
    }

    private Component component(String key, Object... placeholders) {
        return plugin.getMessages().component("aliases.editor." + key, placeholders);
    }

    private String text(String key) {
        return plugin.getMessages().raw("aliases.editor." + key);
    }

    private static String number(int number) {
        return number < 10 ? "0" + number : String.valueOf(number);
    }

    private static String shorten(String line) {
        String flat = line.replace('\n', ' ').trim();
        return flat.length() <= SHORTEN ? flat : flat.substring(0, SHORTEN) + "...";
    }
}
