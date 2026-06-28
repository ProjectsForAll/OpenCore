package gg.drak.opendonut.credits;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.alias.ClickableRawMessage;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

public final class CreditsPaymentRequestManager implements Listener {
   private static CreditsPaymentRequestManager instance;

   private final DonutSMPCore plugin;
   private final Map<UUID, PendingRequest> pendingByTarget = new ConcurrentHashMap<>();
   private final Map<UUID, BukkitTask> expiryTasks = new ConcurrentHashMap<>();

   public CreditsPaymentRequestManager(DonutSMPCore plugin) {
      this.plugin = plugin;
      instance = this;
   }

   public static CreditsPaymentRequestManager getInstance() {
      return instance;
   }

   public boolean sendRequest(Player sender, Player target, long amount) {
      if (sender.getUniqueId().equals(target.getUniqueId())) {
         return false;
      }

      CreditsManager manager = CreditsManager.getInstance();
      if (manager.getBalance(sender) < amount) {
         return false;
      }

      this.clearRequest(target.getUniqueId());

      int timeoutSeconds = this.plugin.getConfig().getInt("credits.payment-request-timeout-seconds", 60);
      PendingRequest request = new PendingRequest(sender.getUniqueId(), target.getUniqueId(), amount, System.currentTimeMillis());
      this.pendingByTarget.put(target.getUniqueId(), request);

      target.sendMessage(CreditsMessages.replace(
         CreditsMessages.get("ask-received", "#00A6FF%player% #AAAAAAis requesting #FFD700%amount% #AAAAAAcredits from you."),
         "%player%", sender.getName()
      ).replace("%amount%", manager.format(amount)));

      new ClickableRawMessage()
         .addText(CreditsMessages.get("ask-accept-button", "#00FC88[Accept]"))
         .addCommand("/credits accept")
         .addHover(CreditsMessages.get("ask-accept-hover", "#00FC88Click to accept the payment request"))
         .addText(" ")
         .addText(CreditsMessages.get("ask-deny-button", "#FF5555[Deny]"))
         .addCommand("/credits deny")
         .addHover(CreditsMessages.get("ask-deny-hover", "#FF5555Click to deny the payment request"))
         .show(target);

      sender.sendMessage(CreditsMessages.replace(
         CreditsMessages.get("ask-sent", "#AAAAAAYou requested #FFD700%amount% #AAAAAAcredits from #00A6FF%player%#AAAAAA."),
         "%player%", target.getName()
      ).replace("%amount%", manager.format(amount)));

      BukkitTask task = Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.expireRequest(target.getUniqueId()), timeoutSeconds * 20L);
      this.expiryTasks.put(target.getUniqueId(), task);
      return true;
   }

   public boolean accept(Player target) {
      PendingRequest request = this.pendingByTarget.remove(target.getUniqueId());
      this.cancelExpiry(target.getUniqueId());
      if (request == null) {
         target.sendMessage(CreditsMessages.get("no-pending-request", "#FF5555You have no pending credit requests."));
         return false;
      }

      Player sender = Bukkit.getPlayer(request.senderUuid());
      if (sender == null || !sender.isOnline()) {
         target.sendMessage(CreditsMessages.get("request-sender-offline", "#FF5555The player who sent that request is no longer online."));
         return false;
      }

      CreditsManager manager = CreditsManager.getInstance();
      if (!manager.transfer(sender.getUniqueId(), sender.getName(), target.getUniqueId(), target.getName(), request.amount())) {
         target.sendMessage(CreditsMessages.get("request-failed", "#FF5555That payment request could not be completed."));
         sender.sendMessage(CreditsMessages.get("request-failed", "#FF5555That payment request could not be completed."));
         return false;
      }

      String formatted = manager.format(request.amount());
      target.sendMessage(CreditsMessages.replace(
         CreditsMessages.get("ask-accepted-target", "#AAAAAAYou paid #FFD700%amount% #AAAAAAcredits to #00A6FF%player%#AAAAAA."),
         "%player%", sender.getName()
      ).replace("%amount%", formatted));

      sender.sendMessage(CreditsMessages.replace(
         CreditsMessages.get("ask-accepted-sender", "#AAAAAAYou received #FFD700%amount% #AAAAAAcredits from #00A6FF%player%#AAAAAA."),
         "%player%", target.getName()
      ).replace("%amount%", formatted));
      return true;
   }

   public boolean deny(Player target) {
      PendingRequest request = this.pendingByTarget.remove(target.getUniqueId());
      this.cancelExpiry(target.getUniqueId());
      if (request == null) {
         target.sendMessage(CreditsMessages.get("no-pending-request", "#FF5555You have no pending credit requests."));
         return false;
      }

      target.sendMessage(CreditsMessages.get("ask-denied-target", "#FF5555You denied the credit request."));
      Player sender = Bukkit.getPlayer(request.senderUuid());
      if (sender != null && sender.isOnline()) {
         sender.sendMessage(CreditsMessages.replace(
            CreditsMessages.get("ask-denied-sender", "#FF5555%player% denied your credit request."),
            "%player%", target.getName()
         ));
      }
      return true;
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      UUID uuid = event.getPlayer().getUniqueId();
      this.pendingByTarget.remove(uuid);
      this.cancelExpiry(uuid);

      for (Map.Entry<UUID, PendingRequest> entry : this.pendingByTarget.entrySet()) {
         if (entry.getValue().senderUuid().equals(uuid)) {
            this.pendingByTarget.remove(entry.getKey());
            this.cancelExpiry(entry.getKey());
            Player target = Bukkit.getPlayer(entry.getKey());
            if (target != null && target.isOnline()) {
               target.sendMessage(CreditsMessages.get("request-sender-offline", "#FF5555The player who sent that request is no longer online."));
            }
         }
      }
   }

   private void expireRequest(UUID targetUuid) {
      PendingRequest request = this.pendingByTarget.remove(targetUuid);
      this.expiryTasks.remove(targetUuid);
      if (request == null) {
         return;
      }

      Player target = Bukkit.getPlayer(targetUuid);
      if (target != null && target.isOnline()) {
         target.sendMessage(CreditsMessages.get("request-expired", "#FF5555A credit request expired."));
      }

      Player sender = Bukkit.getPlayer(request.senderUuid());
      if (sender != null && sender.isOnline()) {
         sender.sendMessage(CreditsMessages.get("request-expired", "#FF5555A credit request expired."));
      }
   }

   private void clearRequest(UUID targetUuid) {
      this.pendingByTarget.remove(targetUuid);
      this.cancelExpiry(targetUuid);
   }

   private void cancelExpiry(UUID targetUuid) {
      BukkitTask task = this.expiryTasks.remove(targetUuid);
      if (task != null) {
         task.cancel();
      }
   }

   public record PendingRequest(UUID senderUuid, UUID targetUuid, long amount, long createdAt) {
   }
}
