package gg.drak.opendonut.util;

import gg.drak.opendonut.util.LegacyColors;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class ChatPromptManager implements Listener {
   private static ChatPromptManager instance;

   private final JavaPlugin plugin;
   private final Map<UUID, PromptSession> pending = new ConcurrentHashMap<>();
   private final Set<UUID> recentlyHandled = ConcurrentHashMap.newKeySet();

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
      UUID uuid = player.getUniqueId();
      if (this.pending.containsKey(uuid)) {
         player.sendMessage(LegacyColors.color("#FF5555You already have a pending prompt. Type #FFD700cancel #FF5555or finish it first."));
         return;
      }
      this.pending.put(uuid, new PromptSession(callback));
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
      String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
      if (this.tryHandle(event.getPlayer(), message)) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onLegacyChat(AsyncPlayerChatEvent event) {
      if (this.tryHandle(event.getPlayer(), event.getMessage().trim())) {
         event.setCancelled(true);
      }
   }

   private boolean tryHandle(Player player, String message) {
      UUID uuid = player.getUniqueId();
      if (this.recentlyHandled.remove(uuid)) {
         return true;
      }

      PromptSession session = this.pending.remove(uuid);
      if (session == null) {
         return false;
      }

      this.recentlyHandled.add(uuid);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.recentlyHandled.remove(uuid), 1L);

      Bukkit.getScheduler().runTask(this.plugin, () -> {
         if ("cancel".equalsIgnoreCase(message)) {
            player.sendMessage(LegacyColors.color("#FF5555Cancelled."));
            return;
         }
         session.callback().accept(message);
      });
      return true;
   }

   private record PromptSession(Consumer<String> callback) {
   }
}
