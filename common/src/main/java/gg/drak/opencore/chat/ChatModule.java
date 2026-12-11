package gg.drak.opencore.chat;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.display.DisplayModule;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.placeholders.PlayerValues;
import gg.drak.opencore.settings.Setting;
import gg.drak.opencore.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Public chat. Players who switched public chat off in {@code /settings} stop receiving
 * it; players in team-chat mode talk to their team instead. With the chat feature on,
 * messages use {@code chat.format}, and hovering the sender shows the {@code chat.hover}
 * card from {@code messages.yml}.
 *
 * <p>Formatted lines are components (hover card, click to message), which the Bukkit chat
 * event cannot carry. So once the event has gone through every other listener, OpenCore
 * sends the line to its recipients itself, leaves the event no recipients, and sets the
 * format to the line's legacy-coloured form for the console log.
 *
 * <p>With {@code chat.item.enabled}, typing {@code [item]} shows the held item in the line
 * (see {@link ItemShowcase}).
 */
public final class ChatModule implements Module, Listener {
    private static final String COLOR_PERMISSION = "opencore.chat.color";
    private static final String ITEM_PERMISSION = "opencore.chat.item";

    private final OpenCore plugin = OpenCore.getInstance();
    private final DisplayModule display = OpenCore.getInstance().getDisplay();
    private final PlayerValues values = OpenCore.getInstance().getValues();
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
    public void onTeamChat(AsyncPlayerChatEvent event) {
        Player sender = event.getPlayer();
        if (plugin.getTeams() != null && plugin.getTeams().isChatMode(sender.getUniqueId())) {
            event.setCancelled(true);
            plugin.getTeams().teamChat(sender, event.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChatRecipients(AsyncPlayerChatEvent event) {
        Player sender = event.getPlayer();
        event.getRecipients().removeIf(player -> !player.equals(sender)
                && !plugin.getPlayerSettings().is(player, Setting.PUBLIC_CHAT));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!plugin.getConf().feature("chat")) {
            return;
        }
        Player sender = event.getPlayer();
        // Player text is only ever parsed for colours with permission, and is spliced in
        // as a finished component, so it can't inject formatting or click actions.
        Component message = PermissionHelper.has(sender, COLOR_PERMISSION)
                ? Text.component(event.getMessage())
                : Component.text(event.getMessage());
        message = showcaseItem(sender, message);
        Component line = format(sender, message);
        List<Player> recipients = new ArrayList<>(event.getRecipients());
        event.getRecipients().clear();
        event.setFormat(Text.legacy(line).replace("%", "%%"));
        for (Player recipient : recipients) {
            Text.send(recipient, line);
        }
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

    /**
     * Replaces {@code chat.item.placeholder} (any case) in {@code message} with the item in
     * the sender's main hand, named per {@code chat.item.format} and hoverable for its
     * tooltip. Left as typed when the showcase is off, the sender lacks
     * {@code opencore.chat.item}, or the hand is empty.
     */
    private Component showcaseItem(Player sender, Component message) {
        if (!plugin.getConf().bool("chat.item.enabled", false)
                || !PermissionHelper.has(sender, ITEM_PERMISSION)) {
            return message;
        }
        String placeholder = plugin.getConf().string("chat.item.placeholder", "[item]");
        if (placeholder.isEmpty()) {
            return message;
        }
        ItemStack item = sender.getInventory().getItemInMainHand();
        if (item == null || item.getType().isAir()) {
            return message;
        }
        Component shown = ItemShowcase.render(item,
                plugin.getConf().string("chat.item.format", "&8[%item%&8]"),
                plugin.getConf().string("chat.item.amount-format", " &7x%amount%"));
        return message.replaceText(TextReplacementConfig.builder()
                .match(Pattern.compile(Pattern.quote(placeholder), Pattern.CASE_INSENSITIVE))
                .replacement(shown)
                .build());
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
