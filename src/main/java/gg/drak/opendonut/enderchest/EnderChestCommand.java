package gg.drak.opendonut.enderchest;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.staff.offline.EnderChestStaffAccess;
import gg.drak.opendonut.util.LegacyColors;
import java.lang.reflect.Method;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.KoOKoOK;
import skido.oOKo0o0K;

import java.util.Collections;
import java.util.List;

public final class EnderChestCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.enderchest.use";
   public static final String OTHERS_PERMISSION = "donutsmpcore.staff.others";
   public static final String EDIT_PERMISSION = "donutsmpcore.enderchest.edit";

   private static Method openCustomEnderChest;

   static {
      try {
         openCustomEnderChest = KoOKoOK.class.getDeclaredMethod("openCustomEnderChest", Player.class, Block.class);
         openCustomEnderChest.setAccessible(true);
      } catch (ReflectiveOperationException ignored) {
         openCustomEnderChest = null;
      }
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player viewer)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return true;
      }

      if (args.length >= 1) {
         if (!viewer.hasPermission(OTHERS_PERMISSION)) {
            viewer.sendMessage(LegacyColors.color("#FF5555You don't have permission to view other players' ender chests."));
            return true;
         }
         StaffTarget target = StaffSupport.resolvePlayer(args[0]).orElse(null);
         if (target == null) {
            StaffSupport.sendInvalidPlayer(sender);
            return true;
         }
         return openTargetChest(viewer, target);
      }

      if (!viewer.hasPermission(PERMISSION)) {
         viewer.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }

      return openSelfChest(viewer);
   }

   private boolean openSelfChest(Player player) {
      oOKo0o0K manager = oOKo0o0K.getInstance();
      if (manager.isEnabled() && !manager.hasEnderChestAccess(player)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to use your ender chest."));
         return true;
      }

      if (manager.isEnabled() && openCustomEnderChest != null) {
         try {
            openCustomEnderChest.invoke(new KoOKoOK(), player, null);
            return true;
         } catch (ReflectiveOperationException ignored) {
         }
      }

      player.openInventory(player.getEnderChest());
      return true;
   }

   private boolean openTargetChest(Player viewer, StaffTarget target) {
      oOKo0o0K manager = oOKo0o0K.getInstance();
      Location contextLocation = target.player().map(Player::getLocation)
         .orElse(EnderChestStaffAccess.getLastKnownLocation(target.uuid()).orElse(EnderChestStaffAccess.defaultWorldSpawn()));

      if (manager != null && manager.isEnabled()) {
         if (EnderChestStaffAccess.openOfflineEditor(viewer, target.uuid(), target.name(), contextLocation)) {
            viewer.sendMessage(LegacyColors.color(
               (target.isOnline() ? "#00FC88" : "#AAAAAA")
                  + "Opened ender chest for #38C1FC" + target.name()
                  + (target.isOnline() ? "#00FC88." : "#AAAAAA.")
            ));
            return true;
         }
      }

      if (target.isOnline()) {
         Player onlineTarget = target.player().orElse(null);
         if (onlineTarget == null) {
            StaffSupport.sendInvalidPlayer(viewer);
            return true;
         }
         viewer.openInventory(onlineTarget.getEnderChest());
         viewer.sendMessage(LegacyColors.color("#00FC88Opened ender chest for #38C1FC" + target.name() + "#00FC88."));
         return true;
      }

      // Falls back to the database copy, so offline view/edit works even when the
      // expanded ender chest feature is off.
      OfflineEnderChestGui.open(viewer, target.uuid(), target.name(), viewer.hasPermission(EDIT_PERMISSION));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission(OTHERS_PERMISSION)) {
         return StaffSupport.tabCompletePlayerNames(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
