package gg.drak.opendonut.display;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.DonutSMPCore;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import gg.drak.opendonut.util.ChatText;

public final class ConnectionMessageListener implements Listener {
   private final DonutSMPCore plugin;

   public ConnectionMessageListener(DonutSMPCore plugin) {
      this.plugin = plugin;
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onJoin(PlayerJoinEvent event) {
      NickManager manager = NickManager.getInstance();
      if (manager != null) {
         manager.loadPlayer(event.getPlayer().getUniqueId());
         manager.applyLoadedNickname(event.getPlayer());
      }

      if (!this.plugin.getConfig().getBoolean("connection-messages.enabled", true)) {
         return;
      }

      String template = this.plugin.getConfig().getString(
         "connection-messages.login",
         "&8[&a+&8] &r%opendonut_user_displayname%"
      );
      if (template == null || template.isBlank()) {
         event.joinMessage(null);
         return;
      }

      event.joinMessage(null);
      this.broadcast(event.getPlayer(), template);
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onQuit(PlayerQuitEvent event) {
      if (!this.plugin.getConfig().getBoolean("connection-messages.enabled", true)) {
         NickManager manager = NickManager.getInstance();
         if (manager != null) {
            manager.unloadPlayer(event.getPlayer().getUniqueId());
         }
         return;
      }

      String template = this.plugin.getConfig().getString(
         "connection-messages.logout",
         "&8[&c-&8] &r%opendonut_user_displayname%"
      );
      if (template == null || template.isBlank()) {
         event.quitMessage(null);
      } else {
         event.quitMessage(null);
         this.broadcast(event.getPlayer(), template);
      }

      NickManager manager = NickManager.getInstance();
      if (manager != null) {
         manager.unloadPlayer(event.getPlayer().getUniqueId());
      }
   }

   private void broadcast(Player subject, String template) {
      String message = this.formatMessage(subject, template);
      if (message.isBlank()) {
         return;
      }

      var component = LegacyComponentSerializer.legacySection().deserialize(message);
      for (Player online : Bukkit.getOnlinePlayers()) {
         online.sendMessage(component);
      }
      Bukkit.getConsoleSender().sendMessage(component);
   }

   private String formatMessage(Player player, String template) {
      String resolved = template;
      if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
         resolved = PlaceholderAPI.setPlaceholders(player, resolved);
      } else {
         DisplayNameService service = DisplayNameService.getInstance();
         if (service != null) {
            resolved = resolved.replace("%opendonut_user_displayname%", service.resolve(player));
         }
         NickManager nickManager = NickManager.getInstance();
         if (nickManager != null) {
            resolved = resolved.replace("%opendonut_user_nickname%", nickManager.getNicknameOrName(player));
         }
      }
      return LegacyColors.color(resolved);
   }
}
