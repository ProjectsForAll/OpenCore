package gg.drak.opendonut.util;

import gg.drak.opendonut.util.LegacyColors;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import skido.KoOKKo0K;

public final class ChatPromptManager implements Listener {
   private static ChatPromptManager instance;

   private final JavaPlugin plugin;
   private final Map<UUID, PromptSession> pending = new ConcurrentHashMap<>();

   private ChatPromptManager(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   public static void register(JavaPlugin plugin) {
      if (instance == null) {
         instance = new ChatPromptManager(plugin);
         plugin.getServer().getPluginManager().registerEvents(instance, plugin);
      }
   }

   public static ChatPromptManager getInstance() {
      return instance;
   }

   public void prompt(Player player, String instruction, Consumer<String> callback) {
      this.pending.put(player.getUniqueId(), new PromptSession(callback));
      player.sendMessage(LegacyColors.color(instruction));
      player.sendMessage(LegacyColors.color("#AAAAAAType your value in chat, or 'cancel' to abort."));
   }

   public void cancel(Player player) {
      this.pending.remove(player.getUniqueId());
   }

   public boolean hasPrompt(Player player) {
      return this.pending.containsKey(player.getUniqueId());
   }

   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onAsyncChat(AsyncChatEvent event) {
      PromptSession session = this.pending.remove(event.getPlayer().getUniqueId());
      if (session == null) {
         return;
      }

      event.setCancelled(true);
      String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         if ("cancel".equalsIgnoreCase(message)) {
            event.getPlayer().sendMessage(LegacyColors.color("#FF5555Cancelled."));
            return;
         }
         session.callback().accept(message);
      });
   }

   private record PromptSession(Consumer<String> callback) {
   }
}
