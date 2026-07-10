package gg.drak.opendonut.homes;

import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.KKo0KKoOK;
import skido.o0oOo0o0KoOK;

/**
 * Extends {@code /delhome} so it accepts a home name as well as a slot number.
 */
public final class DelHomeCommand implements CommandExecutor, TabCompleter {
   private final o0oOo0o0KoOK legacy = new o0oOo0o0KoOK();

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("Only players can use this command!");
         return true;
      }

      if (args.length == 0) {
         return legacy.onCommand(sender, command, label, args);
      }

      String query = String.join(" ", args).trim();
      try {
         Integer.parseInt(query);
         return legacy.onCommand(sender, command, label, args);
      } catch (NumberFormatException ignored) {
      }

      HomesSupport.getHomes(player.getUniqueId()).whenComplete((homes, error) -> HomesSupport.runOnPlayer(player, () -> {
         if (error != null) {
            HomesSupport.send(player, "homes.delete-failed", "&cFailed to delete home!");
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
         String[] numberArgs = new String[] { Integer.toString(home.getNumber()) };
         legacy.onCommand(sender, command, label, numberArgs);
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
