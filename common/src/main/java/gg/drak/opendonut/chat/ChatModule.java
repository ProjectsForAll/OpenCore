package gg.drak.opendonut.chat;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.display.DisplayModule;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.placeholders.PlayerValues;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.util.Text;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Public chat. Players who switched public chat off in {@code /settings} stop receiving
 * it; players in team-chat mode talk to their team instead. With the chat feature on,
 * messages use {@code chat.format}, and hovering the sender shows the {@code chat.hover}
 * card from {@code messages.yml}.
 */
public final class ChatModule implements Module, Listener {
    private static final String COLOR_PERMISSION = "donutsmpcore.chat.color";

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final DisplayModule display = OpenDonut.getInstance().getDisplay();
    private final PlayerValues values = OpenDonut.getInstance().getValues();
    private final Map<String, Function<Player, String>> tokens = new ConcurrentHashMap<>();

    @Override
    public void enable() {
        plugin.registerListener(this);
    }

    /**
     * Fills {@code %name%} in {@code chat.format} with {@code value} for the sender. Tokens no
     * feature provides are left in the format as written.
     */
    public void addToken(String name, Function<Player, String> value) {
        tokens.put("%" + name + "%", value);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTeamChat(AsyncChatEvent event) {
        Player sender = event.getPlayer();
        if (plugin.getTeams() != null && plugin.getTeams().isChatMode(sender.getUniqueId())) {
            event.setCancelled(true);
            String text = Text.plain(event.message());
            plugin.getTeams().teamChat(sender, text);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player sender = event.getPlayer();
        event.viewers().removeIf(viewer -> viewer instanceof Player player && !player.equals(sender)
                && !plugin.getPlayerSettings().is(player, Setting.PUBLIC_CHAT));
        if (!plugin.getConf().feature("chat")) {
            return;
        }
        // Player text is only ever parsed for colours with permission, and is spliced in
        // as a finished component, so it can't inject formatting or click actions.
        Component message = sender.hasPermission(COLOR_PERMISSION)
                ? Text.component(Text.plain(event.message()))
                : Component.text(Text.plain(event.message()));
        Component line = format(sender, message);
        event.renderer((source, sourceDisplayName, ignored, viewer) -> line);
    }

    /** {@code chat.format} for {@code sender}, with {@code message} spliced in at {@code %message%}. */
    public Component format(Player sender, Component message) {
        String tag = plugin.getTags() == null ? "" : plugin.getTags().activeDisplay(sender);
        String format = plugin.getConf().string("chat.format", "%displayname%%tag-left% &8» &r%message%")
                .replace("%prefix%", Integrations.prefix(sender))
                .replace("%suffix%", Integrations.suffix(sender))
                .replace("%player%", sender.getName())
                .replace("%displayname%", display.displayNameRaw(sender))
                .replace("%tag-left%", tag.isEmpty() ? "" : " " + tag)
                .replace("%tag-right%", tag.isEmpty() ? "" : tag + " ")
                .replace("%tag%", tag);
        for (Map.Entry<String, Function<Player, String>> token : tokens.entrySet()) {
            if (format.contains(token.getKey())) {
                format = format.replace(token.getKey(), token.getValue().apply(sender));
            }
        }
        int split = format.indexOf("%message%");
        String before = split < 0 ? format : format.substring(0, split);
        String after = split < 0 ? "" : format.substring(split + "%message%".length());
        Component head = Text.component(Integrations.placeholders(sender, before));
        if (plugin.getConf().bool("chat.hover-enabled", true)) {
            head = head.hoverEvent(HoverEvent.showText(hover(sender)))
                    .clickEvent(ClickEvent.suggestCommand("/msg " + sender.getName() + " "));
        }
        Component line = head.append(message);
        if (!after.isEmpty()) {
            line = line.append(Text.component(Integrations.placeholders(sender, after)));
        }
        return line;
    }

    private Component hover(Player player) {
        List<String> lines = plugin.getMessages().lines("chat.hover",
                "prefix", Integrations.prefix(player),
                "player", player.getName(),
                "money", values.money(player),
                "kills", values.kills(player),
                "deaths", values.deaths(player),
                "playtime", values.playtime(player),
                "shards", values.shards(player));
        Component hover = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                hover = hover.append(Component.newline());
            }
            hover = hover.append(Text.component(lines.get(i)));
        }
        return hover;
    }
}
