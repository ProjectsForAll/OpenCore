package gg.drak.opendonut.staff;

import gg.drak.opendonut.staff.offline.StaffOfflineService;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class TeleportStaffCommand implements CommandExecutor, TabCompleter {
   private final boolean tpHere;

   public TeleportStaffCommand(boolean tpHere) {
      this.tpHere = tpHere;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String permission = tpHere ? "donutsmpcore.staff.tphere" : "donutsmpcore.staff.tppos";
      if (!StaffSupport.hasPermission(sender, permission)) {
         return true;
      }

      if (tpHere) {
         return handleTpHere(sender, args);
      }
      return TpPositionSupport.teleport(sender, args);
   }

   private boolean handleTpHere(CommandSender sender, String[] args) {
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }
      if (args.length < 1) {
         sender.sendMessage(StaffMessages.get("staff.tphere-usage", "#FF5555Usage: /tphere <player>"));
         return true;
      }

      StaffTarget target = StaffSupport.resolvePlayer(args[0]).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      StaffOfflineService offlineService = StaffOfflineService.getInstance();
      if (offlineService == null) {
         sender.sendMessage(StaffMessages.get("staff.unavailable", "#FF5555Staff services are unavailable."));
         return true;
      }

      Player staff = (Player) sender;
      offlineService.teleportOffline(target, staff.getLocation());
      sender.sendMessage(StaffSupport.replace(
         StaffMessages.get("staff.tphere-staff", "#00FC88Teleported #38C1FC%player%#00FC88 to you."),
         "%player%",
         target.name()
      ));
      if (target.isOnline()) {
         target.player().ifPresent(player ->
            player.sendMessage(StaffMessages.get("staff.tphere-target", "#AAAAAAA staff member teleported you."))
         );
      } else {
         StaffSupport.sendOfflineApplied(sender, target.name());
      }
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (tpHere) {
         if (args.length == 1) {
            return StaffSupport.tabCompletePlayerNames(sender, args[0]);
         }
         return Collections.emptyList();
      }
      return TpPositionSupport.tabComplete(sender, args);
   }
}
