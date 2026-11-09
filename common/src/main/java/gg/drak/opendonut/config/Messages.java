package gg.drak.opendonut.config;

import gg.drak.opendonut.util.Text;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Player-facing text from {@code messages.yml}.
 *
 * <p>Placeholders are passed as alternating name/value pairs and written as
 * {@code %name%} in the file: {@code send(player, "homes.set-named", "name", home)}.
 * A message set to an empty string is treated as switched off and never sent; a message
 * given as a list is sent one line at a time.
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
        return apply(file.getYaml().getString(path, ""), placeholders);
    }

    /** The lines at {@code path} (a single string counts as one line). */
    public List<String> lines(String path, Object... placeholders) {
        List<String> out = new ArrayList<>();
        if (file.getYaml().isList(path)) {
            for (String line : file.getYaml().getStringList(path)) {
                out.add(apply(line, placeholders));
            }
        } else {
            String single = file.getYaml().getString(path);
            if (single != null) {
                out.add(apply(single, placeholders));
            }
        }
        return out;
    }

    public Component component(String path, Object... placeholders) {
        return Text.component(raw(path, placeholders));
    }

    public void send(CommandSender audience, String path, Object... placeholders) {
        if (audience == null) {
            return;
        }
        for (String line : lines(path, placeholders)) {
            if (!line.isEmpty()) {
                Text.send(audience, Text.component(line));
            }
        }
    }

    /** Sends the message to every online player and the console. */
    public void broadcast(String path, Object... placeholders) {
        for (String line : lines(path, placeholders)) {
            if (!line.isEmpty()) {
                Text.broadcast(Text.component(line));
            }
        }
    }

    public void actionBar(Player audience, String path, Object... placeholders) {
        String text = raw(path, placeholders);
        if (audience != null && !text.isEmpty()) {
            Text.actionBar(audience, Text.component(text));
        }
    }

    public boolean has(String path) {
        return file.getYaml().contains(path);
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
