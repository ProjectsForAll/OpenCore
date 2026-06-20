package gg.drak.opendonut.staff;

import java.util.Collections;
import java.util.List;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.oOo0o0oOo0K;

public final class HealFeedCommand implements CommandExecutor, TabCompleter {
   private final boolean heal;

   public HealFeedCommand(boolean heal) {
      this.heal = heal;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String permission = heal ? "donutsmpcore.staff.heal" : "donutsmpcore.staff.feed";
      if (!StaffSupport.hasPermission(sender, permission)) {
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
         sender.sendMessage(StaffMessages.get("staff.usage-target", "#FF5555Usage: /%command% <player>"));
         return true;
      }

      if (heal) {
         double maxHealth = target.getAttribute(Attribute.MAX_HEALTH) != null
            ? target.getAttribute(Attribute.MAX_HEALTH).getValue()
            : 20.0D;
         target.setHealth(maxHealth);
         target.setFireTicks(0);
      }

      target.setFoodLevel(20);
      target.setSaturation(20.0F);

      String name = target.getName();
      if (sender.equals(target)) {
         sender.sendMessage(StaffMessages.get(
            heal ? "staff.heal-self" : "staff.feed-self",
            heal ? "#00FC88You have been healed." : "#00FC88You have been fed."
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get(
               heal ? "staff.heal-other" : "staff.feed-other",
               heal ? "#00FC88You healed #38C1FC%player%#00FC88." : "#00FC88You fed #38C1FC%player%#00FC88."
            ),
            "%player%",
            name
         ));
         target.sendMessage(StaffMessages.get(
            heal ? "staff.heal-target" : "staff.feed-target",
            heal ? "#00FC88You were healed by staff." : "#00FC88You were fed by staff."
         ));
      }

      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission("donutsmpcore.staff.others")) {
         return oOo0o0oOo0K.allOnlineNamesIncludingSender(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
