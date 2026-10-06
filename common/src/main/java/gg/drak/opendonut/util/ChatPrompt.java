package gg.drak.opendonut.util;

import host.plas.bou.scheduling.TaskManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Collects one line of chat input from a player, for menus that need free text
 * (renaming a home, searching, editor values). The line never reaches public chat.
 */
public final class ChatPrompt implements Listener {
    private static final Map<UUID, Consumer<String>> PENDING = new ConcurrentHashMap<>();

    /**
     * Asks {@code player} for input. {@code callback} runs on the player's thread with the
     * typed text, unless they type {@code cancel}.
     */
    public static void ask(Player player, String instruction, Consumer<String> callback) {
        PENDING.put(player.getUniqueId(), callback);
        player.closeInventory();
        player.sendMessage(Text.component(instruction));
        player.sendMessage(Text.component("#AAAAAAType it in chat, or #FFFFFFcancel #AAAAAAto stop."));
    }

    public static boolean isWaiting(Player player) {
        return PENDING.containsKey(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Consumer<String> callback = PENDING.remove(player.getUniqueId());
        if (callback == null) {
            return;
        }
        event.setCancelled(true);
        String text = Text.plain(event.message()).trim();
        TaskManager.runTask(player, () -> {
            if (text.equalsIgnoreCase("cancel")) {
                player.sendMessage(Text.component("#FF5555Cancelled."));
                return;
            }
            callback.accept(text);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        PENDING.remove(event.getPlayer().getUniqueId());
    }
}
