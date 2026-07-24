package gg.drak.opendonut.afk;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import skido.oOo0o0o0KoOK;

public final class AfkCommand implements CommandExecutor {
   public static final String PERMISSION = "donutsmpcore.afk";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      AfkService service = AfkService.getInstance();
      if (service == null || !service.isFeatureEnabled()) {
         sender.sendMessage(AfkMessages.get("disabled-feature", "#FF5555AFK is currently disabled."));
         return true;
      }

      if (!(sender instanceof Player player)) {
         sender.sendMessage(AfkMessages.get("players-only", "#FF5555Only players can use /afk."));
         return true;
      }

      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color(oOo0o0o0KoOK.get("general.no-permission", "&cNo permission!")));
         return true;
      }

      service.toggle(player);
      return true;
   }
}
