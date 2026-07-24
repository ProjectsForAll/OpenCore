package gg.drak.opendonut.packet;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.event.UserConnectEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.event.UserLoginEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Stops PacketEvents from invoking OpenDonut listeners after the plugin JAR/classloader is closed
 * (reload/disable race), which otherwise surfaces as {@code zip file closed}.
 */
public final class PluginGuardedPacketListener extends PacketListenerAbstract {
   private final JavaPlugin plugin;
   private final PacketListenerAbstract delegate;

   public PluginGuardedPacketListener(JavaPlugin plugin, PacketListenerAbstract delegate) {
      super(delegate.getPriority());
      this.plugin = plugin;
      this.delegate = delegate;
   }

   @Override
   public void onPacketReceive(PacketReceiveEvent event) {
      if (!this.plugin.isEnabled()) {
         return;
      }

      try {
         this.delegate.onPacketReceive(event);
      } catch (IllegalStateException ex) {
         if (!isClosedClassLoader(ex)) {
            throw ex;
         }
      }
   }

   @Override
   public void onPacketSend(PacketSendEvent event) {
      if (!this.plugin.isEnabled()) {
         return;
      }

      try {
         this.delegate.onPacketSend(event);
      } catch (IllegalStateException ex) {
         if (!isClosedClassLoader(ex)) {
            throw ex;
         }
      }
   }

   @Override
   public void onUserConnect(UserConnectEvent event) {
      if (!this.plugin.isEnabled()) {
         return;
      }

      try {
         this.delegate.onUserConnect(event);
      } catch (IllegalStateException ex) {
         if (!isClosedClassLoader(ex)) {
            throw ex;
         }
      }
   }

   @Override
   public void onUserLogin(UserLoginEvent event) {
      if (!this.plugin.isEnabled()) {
         return;
      }

      try {
         this.delegate.onUserLogin(event);
      } catch (IllegalStateException ex) {
         if (!isClosedClassLoader(ex)) {
            throw ex;
         }
      }
   }

   @Override
   public void onUserDisconnect(UserDisconnectEvent event) {
      if (!this.plugin.isEnabled()) {
         return;
      }

      try {
         this.delegate.onUserDisconnect(event);
      } catch (IllegalStateException ex) {
         if (!isClosedClassLoader(ex)) {
            throw ex;
         }
      }
   }

   private static boolean isClosedClassLoader(IllegalStateException ex) {
      if (messageMentionsClosedZip(ex.getMessage())) {
         return true;
      }

      Throwable cause = ex.getCause();
      return cause instanceof IllegalStateException && messageMentionsClosedZip(cause.getMessage());
   }

   private static boolean messageMentionsClosedZip(String message) {
      if (message == null) {
         return false;
      }

      String lower = message.toLowerCase();
      return lower.contains("zip file") || lower.contains("classloader");
   }
}
