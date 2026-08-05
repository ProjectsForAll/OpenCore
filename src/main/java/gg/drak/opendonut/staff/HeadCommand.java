package gg.drak.opendonut.staff;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class HeadCommand implements CommandExecutor, TabCompleter {
   private static final String PERMISSION = "donutsmpcore.staff.head";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, PERMISSION)) {
         return true;
      }
      if (!(sender instanceof Player player)) {
         sender.sendMessage(StaffMessages.get("staff.players-only", "#FF5555Only players can use this command."));
         return true;
      }

      StaffTarget skullOwner;
      if (args.length >= 1) {
         skullOwner = StaffSupport.resolvePlayer(args[0]).orElse(null);
         if (skullOwner == null) {
            StaffSupport.sendInvalidPlayer(sender);
            return true;
         }
      } else {
         skullOwner = new StaffTarget(player, player);
      }

      ItemStack skull = PlayerSkullSupport.create(skullOwner.offline());
      Map<Integer, ItemStack> leftover = player.getInventory().addItem(skull);
      if (!leftover.isEmpty()) {
         for (ItemStack drop : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
         }
      }

      boolean self = player.getUniqueId().equals(skullOwner.uuid());
      if (self) {
         sender.sendMessage(StaffMessages.get("staff.head-self", "#00FC88You received your own head."));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.head-other", "#00FC88You received #38C1FC%player%#00FC88's head."),
            "%player%",
            skullOwner.name()
         ));
      }
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission(PERMISSION)) {
         return StaffSupport.tabCompletePlayerNames(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
