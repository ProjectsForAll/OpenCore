package gg.drak.opendonut.homes;

import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.KKo0KKoOK;
import skido.oOo0o0o0K;

/**
 * Handles {@code /home} and {@code /homes}.
 * <ul>
 *   <li>No args — open the homes GUI</li>
 *   <li>{@code /home <name|number>} — teleport to that home</li>
 * </ul>
 */
public final class HomeCommand implements CommandExecutor, TabCompleter {
   private final oOo0o0o0K guiCommand = new oOo0o0o0K();

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("Only players can use this command!");
         return true;
      }

      if (args.length == 0) {
         return guiCommand.onCommand(sender, command, label, args);
      }

      String query = String.join(" ", args).trim();
      if (query.isEmpty()) {
         return guiCommand.onCommand(sender, command, label, new String[0]);
      }

      HomesSupport.getHomes(player.getUniqueId()).whenComplete((homes, error) -> HomesSupport.runOnPlayer(player, () -> {
         if (error != null) {
            HomesSupport.send(player, "homes.world-not-found", "&cFailed to teleport - world not found!");
            return;
         }

         var match = HomesSupport.findHome(homes, query);
         if (match.isEmpty()) {
            HomesSupport.send(
               player,
               "homes.not-exist-name",
               "&cHome &f%name%&c does not exist!",
               "%name%",
               query
            );
            return;
         }

         KKo0KKoOK home = match.get();
         HomesSupport.manager().teleportToHome(player, home);
      }));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!(sender instanceof Player player) || args.length != 1) {
         return Collections.emptyList();
      }

      List<KKo0KKoOK> homes = HomesSupport.manager().getHomesSync(player.getUniqueId());
      return HomesSupport.tabCompleteHomes(homes, args[0]);
   }
}
