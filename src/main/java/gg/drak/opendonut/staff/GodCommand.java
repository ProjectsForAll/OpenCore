package gg.drak.opendonut.staff;

import gg.drak.opendonut.staff.offline.StaffOfflineService;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class GodCommand implements CommandExecutor, TabCompleter, Listener {
   private static final Set<UUID> GOD_PLAYERS = ConcurrentHashMap.newKeySet();

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.god")) {
         return true;
      }

      StaffTarget target;
      if (args.length >= 1) {
         target = StaffSupport.resolveTarget(sender, args[0], sender.hasPermission("donutsmpcore.staff.others")).orElse(null);
         if (target == null) {
            if (sender.hasPermission("donutsmpcore.staff.others")) {
               StaffSupport.sendInvalidPlayer(sender);
            }
            return true;
         }
      } else if (sender instanceof Player player) {
         target = new StaffTarget(player, player);
      } else {
         sender.sendMessage(StaffMessages.get("staff.usage-target", "#FF5555Usage: /god <player>"));
         return true;
      }

      StaffOfflineService offlineService = StaffOfflineService.getInstance();
      if (offlineService == null) {
         sender.sendMessage(StaffMessages.get("staff.unavailable", "#FF5555Staff services are unavailable."));
         return true;
      }

      boolean enabled = offlineService.toggleGod(target);
      String name = target.name();
      boolean self = sender instanceof Player player && player.getUniqueId().equals(target.uuid());

      if (self) {
         sender.sendMessage(StaffMessages.get(
            enabled ? "staff.god-enabled-self" : "staff.god-disabled-self",
            enabled ? "#00FC88God mode enabled." : "#FF5555God mode disabled."
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get(
               enabled ? "staff.god-enabled-other" : "staff.god-disabled-other",
               enabled ? "#00FC88You enabled god mode for #38C1FC%player%#00FC88." : "#FF5555You disabled god mode for #38C1FC%player%#FF5555."
            ),
            "%player%",
            name
         ));
         if (target.isOnline()) {
            target.player().ifPresent(player -> player.sendMessage(StaffMessages.get(
               enabled ? "staff.god-enabled-target" : "staff.god-disabled-target",
               enabled ? "#00FC88A staff member enabled your god mode." : "#FF5555A staff member disabled your god mode."
            )));
         } else {
            StaffSupport.sendOfflineApplied(sender, name);
         }
      }

      return true;
   }

   public static void applyGodState(Player player, boolean enabled) {
      UUID uuid = player.getUniqueId();
      if (enabled) {
         GOD_PLAYERS.add(uuid);
         player.setInvulnerable(true);
      } else {
         GOD_PLAYERS.remove(uuid);
         player.setInvulnerable(false);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      StaffOfflineService offlineService = StaffOfflineService.getInstance();
      if (offlineService != null) {
         offlineService.clearGodOnQuit(event.getPlayer());
      } else {
         applyGodState(event.getPlayer(), false);
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onDamage(EntityDamageEvent event) {
      if (event.getEntity() instanceof Player player && GOD_PLAYERS.contains(player.getUniqueId())) {
         event.setCancelled(true);
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission("donutsmpcore.staff.others")) {
         return StaffSupport.tabCompletePlayerNames(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
