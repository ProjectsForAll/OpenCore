package gg.drak.opendonut.msg;

import gg.drak.opendonut.util.LegacyColors;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import skido.KKo0o0K;
import gg.drak.opendonut.util.ChatText;
import skido.oOo0o0o0KoOK;

/**
 * Handles private messaging, reply tracking, and optional cross-server delivery.
 */
public final class MsgManager {
   /** Settings slot index for the private-messages toggle in the player settings GUI. */
   private static final int PRIVATE_MESSAGES_SLOT = 1;
   private static volatile MsgDispatcher dispatcher;
   private static final ConcurrentHashMap<UUID, UUID> REPLY_UUID = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<UUID, String> REPLY_NAME = new ConcurrentHashMap<>();

   private MsgManager() {
   }

   public static void setDispatcher(MsgDispatcher dispatcher) {
      MsgManager.dispatcher = dispatcher;

      try {
         if (dispatcher != null) {
            gg.drak.opendonut.DonutSMPCore.getInstance()
               .getLogger()
               .info("/msg cross-server dispatcher installed by " + dispatcher.getClass().getSimpleName() + ".");
         }
      } catch (Throwable ignored) {
      }
   }

   public static boolean hasDispatcher() {
      return dispatcher != null;
   }

   public static void sendMessage(Player sender, String targetName, String message) {
      if (sender.getName().equalsIgnoreCase(targetName)) {
         sender.sendMessage(get("msg.self-message", "#FF5555You can't message yourself."));
         return;
      }

      Player localTarget = Bukkit.getPlayerExact(targetName);
      if (localTarget == null || !localTarget.isOnline()) {
         MsgDispatcher activeDispatcher = dispatcher;
         if (activeDispatcher != null) {
            boolean dispatched;
            try {
               dispatched = activeDispatcher.dispatchCrossServer(sender, targetName, message);
            } catch (Throwable ignored) {
               dispatched = false;
            }

            if (dispatched) {
               return;
            }
         }

         sender.sendMessage(get("msg.player-not-found", "#FF5555That player is not online."));
         return;
      }

      if (isPrivateMessagesDisabled(localTarget)) {
         sender.sendMessage(get("msg.player-not-found", "#FF5555That player is not online."));
         return;
      }

      deliverLocal(sender, localTarget, message);
   }

   public static void renderSenderSide(Player sender, String targetName, UUID targetUuid, String message) {
      String formatted = get("msg.format-to-sender", "#00A6FFYOU #A4ABB7-> #00A6FF%target%: #FFFFFF%message%")
         .replace("%sender%", sender.getName())
         .replace("%target%", targetName)
         .replace("%message%", message);
      sender.sendMessage(formatted);
      if (targetUuid != null) {
         rememberReply(sender.getUniqueId(), targetUuid, targetName);
      }
   }

   public static void deliverIncoming(UUID recipientUuid, String recipientName, UUID senderUuid, String senderName, String message) {
      Player recipient = null;
      if (recipientUuid != null) {
         recipient = Bukkit.getPlayer(recipientUuid);
      }

      if ((recipient == null || !recipient.isOnline()) && recipientName != null && !recipientName.isEmpty()) {
         recipient = Bukkit.getPlayerExact(recipientName);
      }

      if (recipient != null && recipient.isOnline() && !isPrivateMessagesDisabled(recipient)) {
         String formatted = get("msg.format-to-target", "#00A6FF%sender% #A4ABB7-> #00A6FFYOU: #FFFFFF%message%")
            .replace("%sender%", senderName)
            .replace("%target%", recipient.getName())
            .replace("%message%", message);
         recipient.sendMessage(formatted);
         if (senderUuid != null) {
            rememberReply(recipient.getUniqueId(), senderUuid, senderName);
         }
      }
   }

   private static void deliverLocal(Player sender, Player target, String message) {
      String senderView = get("msg.format-to-sender", "#00A6FFYOU #A4ABB7-> #00A6FF%target%: #FFFFFF%message%")
         .replace("%sender%", sender.getName())
         .replace("%target%", target.getName())
         .replace("%message%", message);
      String targetView = get("msg.format-to-target", "#00A6FF%sender% #A4ABB7-> #00A6FFYOU: #FFFFFF%message%")
         .replace("%sender%", sender.getName())
         .replace("%target%", target.getName())
         .replace("%message%", message);
      sender.sendMessage(senderView);
      target.sendMessage(targetView);
      rememberReply(sender.getUniqueId(), target.getUniqueId(), target.getName());
      rememberReply(target.getUniqueId(), sender.getUniqueId(), sender.getName());
   }

   public static void rememberReply(UUID playerUuid, UUID partnerUuid, String partnerName) {
      if (playerUuid != null && partnerUuid != null) {
         REPLY_UUID.put(playerUuid, partnerUuid);
         if (partnerName != null) {
            REPLY_NAME.put(playerUuid, partnerName);
         }
      }
   }

   public static UUID getReplyUuid(UUID playerUuid) {
      return playerUuid == null ? null : REPLY_UUID.get(playerUuid);
   }

   public static String getReplyName(UUID playerUuid) {
      return playerUuid == null ? null : REPLY_NAME.get(playerUuid);
   }

   public static void clearReply(UUID playerUuid) {
      if (playerUuid != null) {
         REPLY_UUID.remove(playerUuid);
         REPLY_NAME.remove(playerUuid);
      }
   }

   private static boolean isPrivateMessagesDisabled(Player player) {
      try {
         return !KKo0o0K.getInstance().isEnabled(player, PRIVATE_MESSAGES_SLOT);
      } catch (Throwable ignored) {
         return false;
      }
   }

   private static String get(String key, String fallback) {
      try {
         return oOo0o0o0KoOK.get(key, fallback);
      } catch (Throwable ignored) {
         return LegacyColors.color(fallback);
      }
   }
}
