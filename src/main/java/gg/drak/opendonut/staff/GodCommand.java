package gg.drak.opendonut.staff;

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
import skido.oOo0o0oOo0K;

public final class GodCommand implements CommandExecutor, TabCompleter, Listener {
   private static final Set<UUID> GOD_PLAYERS = ConcurrentHashMap.newKeySet();

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.god")) {
         return true;
      }

      Player target;
      if (args.length >= 1) {
         if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.others")) {
            return true;
         }
         target = StaffSupport.findOnlinePlayer(args[0]).orElse(null);
         if (target == null) {
            StaffSupport.sendInvalidPlayer(sender);
            return true;
         }
      } else if (sender instanceof Player player) {
         target = player;
      } else {
         sender.sendMessage(StaffMessages.get("staff.usage-target", "#FF5555Usage: /god <player>"));
         return true;
      }

      boolean enabled = toggleGod(target);
      String name = target.getName();

      if (sender.equals(target)) {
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
         target.sendMessage(StaffMessages.get(
            enabled ? "staff.god-enabled-target" : "staff.god-disabled-target",
            enabled ? "#00FC88A staff member enabled your god mode." : "#FF5555A staff member disabled your god mode."
         ));
      }

      return true;
   }

   private static boolean toggleGod(Player player) {
      UUID uuid = player.getUniqueId();
      if (GOD_PLAYERS.remove(uuid)) {
         player.setInvulnerable(false);
         return false;
      }

      GOD_PLAYERS.add(uuid);
      player.setInvulnerable(true);
      return true;
   }

   static void clearOnQuit(Player player) {
      GOD_PLAYERS.remove(player.getUniqueId());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      clearOnQuit(event.getPlayer());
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
         return oOo0o0oOo0K.allOnlineNamesIncludingSender(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
