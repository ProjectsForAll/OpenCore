package gg.drak.opendonut.staff;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class HatCommand implements CommandExecutor, TabCompleter {
   private static final String PERMISSION = "donutsmpcore.staff.hat";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, PERMISSION)) {
         return true;
      }
      if (!(sender instanceof Player player)) {
         sender.sendMessage(StaffMessages.get("staff.players-only", "#FF5555Only players can use this command."));
         return true;
      }

      if (args.length == 0) {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand != null && !hand.getType().isAir() && !hand.isEmpty()) {
            wearHeldItem(player, sender);
            return true;
         }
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
      if (skull == null || skull.getType().isAir() || skull.isEmpty()) {
         sender.sendMessage(StaffMessages.get("staff.hat-failed", "#FF5555Could not create that player's head."));
         return true;
      }

      PlayerInventory inventory = player.getInventory();
      ItemStack previousHelmet = inventory.getHelmet();
      ItemStack mainHand = inventory.getItemInMainHand();

      inventory.setHelmet(skull.clone());
      if (previousHelmet != null && !previousHelmet.getType().isAir() && !previousHelmet.isEmpty()) {
         inventory.setItemInMainHand(previousHelmet.clone());
         if (mainHand != null && !mainHand.getType().isAir() && !mainHand.isEmpty()) {
            giveOrDrop(player, mainHand);
         }
      }
      player.updateInventory();

      boolean self = player.getUniqueId().equals(skullOwner.uuid());
      if (self) {
         sender.sendMessage(StaffMessages.get("staff.hat-self", "#00FC88You put your own head on."));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.hat-other", "#00FC88You put #38C1FC%player%#00FC88's head on."),
            "%player%",
            skullOwner.name()
         ));
      }
      return true;
   }

   private static void wearHeldItem(Player player, CommandSender sender) {
      PlayerInventory inventory = player.getInventory();
      ItemStack hand = inventory.getItemInMainHand();
      ItemStack previousHelmet = inventory.getHelmet();

      inventory.setHelmet(hand.clone());
      if (previousHelmet != null && !previousHelmet.getType().isAir() && !previousHelmet.isEmpty()) {
         inventory.setItemInMainHand(previousHelmet.clone());
      } else {
         inventory.setItemInMainHand(ItemStack.empty());
      }
      player.updateInventory();
      sender.sendMessage(StaffMessages.get("staff.hat-item", "#00FC88You put the item in your hand on your head."));
   }

   private static void giveOrDrop(Player player, ItemStack item) {
      Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
      for (ItemStack drop : leftover.values()) {
         player.getWorld().dropItemNaturally(player.getLocation(), drop);
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission(PERMISSION)) {
         return StaffSupport.tabCompletePlayerNames(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
