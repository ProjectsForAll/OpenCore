package gg.drak.opencore.command;

import gg.drak.opencore.util.Compat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.entity.Player;

/**
 * Commands whose names come from config files, registered straight into the server's
 * command map instead of through {@code plugin.yml}. Call {@link #sync()} after a batch of
 * changes so online players' command lists match.
 */
@RequiredArgsConstructor
public final class RuntimeCommands {
    /** The namespace of the commands, as in {@code /<fallback>:<name>}. */
    private final String fallback;
    private final List<Command> registered = new ArrayList<>();

    /**
     * Registers {@code command}. Returns false when another command already has its name, in
     * which case it only answers to {@code /<fallback>:<name>}.
     */
    public boolean register(Command command) {
        registered.add(command);
        return Compat.commandMap().register(fallback, command);
    }

    public void unregisterAll() {
        if (registered.isEmpty()) {
            return;
        }
        CommandMap map = Compat.commandMap();
        Map<String, Command> known = Compat.knownCommands(map);
        for (Command command : registered) {
            command.unregister(map);
            known.values().removeIf(existing -> existing == command);
        }
        registered.clear();
    }

    /** Resends the command list to every online player. */
    public void sync() {
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
    }

    public int size() {
        return registered.size();
    }
}