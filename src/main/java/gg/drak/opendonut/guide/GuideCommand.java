package gg.drak.opendonut.guide;

import gg.drak.opendonut.menu.YamlMenuGui;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class GuideCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("Only players can use this command.");
         return true;
      }
      if (GuideBootstrap.getConfig() == null) {
         sender.sendMessage("Guide is not available.");
         return true;
      }

      YamlMenuGui.openMain(player, GuideBootstrap.getConfig(), "Guide");
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return Collections.emptyList();
   }
}
