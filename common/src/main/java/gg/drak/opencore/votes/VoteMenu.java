package gg.drak.opencore.votes;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.util.Text;
import host.plas.bou.gui.CornerColor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/**
 * {@code /vote}: one icon that sends the player the voting link in chat, since a server
 * cannot open a web page from a menu. Laid out by {@code guis/votegui.yml}.
 */
final class VoteMenu extends Menu {
    private static final String FILE = "guis/votegui.yml";
    private static final int ROWS = 3;

    private final YamlConfiguration layout;
    private final String link;

    VoteMenu(Player player, String link) {
        this(player, link, OpenCore.getInstance().getFiles().get(FILE));
    }

    private VoteMenu(Player player, String link, YamlConfiguration layout) {
        super(player, text(player, layout, Layouts.text(layout, "title", "")), ROWS);
        this.layout = layout;
        this.link = link;
    }

    @Override
    protected CornerColor cornerColor() {
        return cornerColor(layout, CornerColor.YELLOW);
    }

    @Override
    protected void draw() {
        ConfigurationSection icon = layout.getConfigurationSection("vote");
        if (icon == null) {
            return;
        }
        set(Layouts.number(icon, "slot", 13), Items.from(icon)
                .name(text(getPlayer(), layout, Layouts.text(icon, "name", "")))
                .lore(icon.getStringList("lore").stream().map(line -> text(getPlayer(), layout, line)).toList())
                .build(), Click.of(this::sendLink));
    }

    private void sendLink() {
        Player player = getPlayer();
        player.closeInventory();
        Component message = Text.component(text(player, layout, Layouts.text(layout, "link-message", "")));
        String url = VotesModule.url(link);
        Text.send(player, url == null ? message : message.clickEvent(ClickEvent.openUrl(url)));
    }

    private static String text(Player player, YamlConfiguration layout, String text) {
        return Messages.fill(player, text.replace("<color>", Layouts.text(layout, "color", "")));
    }
}
