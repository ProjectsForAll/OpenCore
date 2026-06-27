package gg.drak.opendonut.alias;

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

final class AliasEditorChatInput implements Listener {
   private static AliasEditorChatInput instance;

   private final JavaPlugin plugin;
   private final Map<UUID, Session> pending = new ConcurrentHashMap<>();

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

   void begin(Player player, String commandPrefix, Consumer<String> onComplete) {
      this.pending.put(player.getUniqueId(), new Session(commandPrefix, onComplete));
   }

   void cancel(Player player) {
      this.pending.remove(player.getUniqueId());
   }

   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onAsyncChat(AsyncChatEvent event) {
      Session session = this.pending.remove(event.getPlayer().getUniqueId());
      if (session == null) {
         return;
      }

      event.setCancelled(true);
      String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         Player player = event.getPlayer();
         if ("cancel".equalsIgnoreCase(message)) {
            player.sendMessage(LegacyColors.color("&cCancelled."));
            return;
         }
         session.onComplete().accept(message);
      });
   }

   private record Session(String commandPrefix, Consumer<String> onComplete) {
   }
}
