package gg.drak.opencore.config;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.placeholders.PlayerValues;
import gg.drak.opencore.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Player-facing text from {@code messages.yml}.
 *
 * <p>Placeholders are passed as alternating name/value pairs and written as
 * {@code %name%} in the file: {@code send(player, "homes.set-named", "name", home)}.
 * A message set to an empty string is treated as switched off and never sent; a message
 * given as a list is sent one line at a time.
 *
 * <p>The text in the file may also hold OpenCore's {@code %opencore_<value>%} placeholders
 * and, when it is installed, PlaceholderAPI's. Those are filled for the player the message
 * is about (the receiver, or nobody for the console and the methods without a player)
 * before the named placeholders, so a value such as a chat message or a player's name is
 * never read as a placeholder itself.
 */
public final class Messages {
    private final YamlFile file;

    public Messages() {
        this.file = new YamlFile("messages.yml", true);
    }

    public void reload() {
        file.reload();
    }

    /** The raw text at {@code path} with placeholders applied, or an empty string. */
    public String raw(String path, Object... placeholders) {
        return raw((OfflinePlayer) null, path, placeholders);
    }

    /** Like {@link #raw(String, Object...)}, with player placeholders filled for {@code viewer}. */
    public String raw(OfflinePlayer viewer, String path, Object... placeholders) {
        return fill(viewer, file.getYaml().getString(path, ""), placeholders);
    }

    /** The lines at {@code path} (a single string counts as one line). */
    public List<String> lines(String path, Object... placeholders) {
        return lines((OfflinePlayer) null, path, placeholders);
    }

    /** Like {@link #lines(String, Object...)}, with player placeholders filled for {@code viewer}. */
    public List<String> lines(OfflinePlayer viewer, String path, Object... placeholders) {
        List<String> out = new ArrayList<>();
        if (file.getYaml().isList(path)) {
            for (String line : file.getYaml().getStringList(path)) {
                out.add(fill(viewer, line, placeholders));
            }
        } else {
            String single = file.getYaml().getString(path);
            if (single != null) {
                out.add(fill(viewer, single, placeholders));
            }
        }
        return out;
    }

    public Component component(String path, Object... placeholders) {
        return Text.component(raw(path, placeholders));
    }

    /** Like {@link #component(String, Object...)}, with player placeholders filled for {@code viewer}. */
    public Component component(OfflinePlayer viewer, String path, Object... placeholders) {
        return Text.component(raw(viewer, path, placeholders));
    }

    public void send(CommandSender audience, String path, Object... placeholders) {
        if (audience == null) {
            return;
        }
        for (String line : lines(audience instanceof Player player ? player : null, path, placeholders)) {
            if (!line.isEmpty()) {
                Text.send(audience, Text.component(line));
            }
        }
    }

    /** Sends the message to every online player and the console. */
    public void broadcast(String path, Object... placeholders) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            send(player, path, placeholders);
        }
        send(Bukkit.getConsoleSender(), path, placeholders);
    }

    public void actionBar(Player audience, String path, Object... placeholders) {
        String text = raw(audience, path, placeholders);
        if (audience != null && !text.isEmpty()) {
            Text.actionBar(audience, Text.component(text));
        }
    }

    public boolean has(String path) {
        return file.getYaml().contains(path);
    }

    /**
     * {@code text} with OpenCore's and PlaceholderAPI's placeholders filled for {@code viewer},
     * then the named {@code placeholders}.
     */
    public static String fill(OfflinePlayer viewer, String text, Object... placeholders) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        if (text.indexOf('%') >= 0) {
            text = shielded(text, line -> {
                OpenCore plugin = OpenCore.getInstance();
                PlayerValues values = plugin == null ? null : plugin.getValues();
                return Integrations.placeholders(viewer, values == null ? line : values.apply(viewer, line));
            }, placeholders);
        }
        return apply(text, placeholders);
    }

    /**
     * Runs {@code filler} over {@code text} with the named placeholders' tokens hidden from it.
     * PlaceholderAPI can read a bare {@code %player%} as its Player expansion with no
     * parameters, which is an empty string when there is no viewer.
     */
    static String shielded(String text, UnaryOperator<String> filler, Object... placeholders) {
        int count = placeholders == null ? 0 : placeholders.length / 2;
        String out = text;
        for (int i = 0; i < count; i++) {
            out = out.replace("%" + placeholders[i * 2] + "%", "\0" + i + "\0");
        }
        out = filler.apply(out);
        for (int i = 0; i < count; i++) {
            out = out.replace("\0" + i + "\0", "%" + placeholders[i * 2] + "%");
        }
        return out;
    }

    public static String apply(String text, Object... placeholders) {
        if (text == null || text.isEmpty() || placeholders == null || placeholders.length < 2) {
            return text == null ? "" : text;
        }
        String out = text;
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            String key = "%" + placeholders[i] + "%";
            Object value = placeholders[i + 1];
            out = out.replace(key, value == null ? "" : String.valueOf(value));
        }
        return out;
    }
}
