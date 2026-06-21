package gg.drak.opendonut.enderchest;

import gg.drak.opendonut.util.LegacyColors;
import java.lang.reflect.Method;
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
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return true;
      }

      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }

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

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return Collections.emptyList();
   }
}
