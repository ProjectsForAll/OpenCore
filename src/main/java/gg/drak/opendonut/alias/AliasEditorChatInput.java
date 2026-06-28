package gg.drak.opendonut.alias;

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

final class AliasEditorChatInput implements Listener {
   private static AliasEditorChatInput instance;

   private final JavaPlugin plugin;
   private final Map<UUID, Session> pending = new ConcurrentHashMap<>();
   private final Set<UUID> recentlyHandled = ConcurrentHashMap.newKeySet();

   private AliasEditorChatInput(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   static void register(JavaPlugin plugin) {
      if (instance == null) {
         instance = new AliasEditorChatInput(plugin);
         plugin.getServer().getPluginManager().registerEvents(instance, plugin);
      }
   }

   static AliasEditorChatInput getInstance() {
      return instance;
   }

   /**
    * @return {@code true} when a new prompt session was started
    */
   boolean begin(Player player, String commandPrefix, Consumer<String> onComplete) {
      UUID uuid = player.getUniqueId();
      if (this.pending.containsKey(uuid)) {
         player.sendMessage(LegacyColors.color("#FF5555You already have a pending alias editor prompt. Type #FFD700cancel #FF5555or finish it first."));
         return false;
      }
      this.pending.put(uuid, new Session(commandPrefix, onComplete));
      return true;
   }

   void cancel(Player player) {
      this.pending.remove(player.getUniqueId());
   }

   boolean hasPending(Player player) {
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

      Session session = this.pending.remove(uuid);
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
         session.onComplete().accept(message);
      });
      return true;
   }

   private record Session(String commandPrefix, Consumer<String> onComplete) {
   }
}
