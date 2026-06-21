package gg.drak.opendonut.back;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import skido.KoOKKo0K;
import skido.oOo0o0o0KoOK;
import skido.oOKoOoOK;

public final class BackCommand implements CommandExecutor {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(get("back.players-only", "#FF5555Only players can use this command."));
         return true;
      }

      boolean deathBack = command.getName().equalsIgnoreCase("dback");
      String permission = deathBack ? "donutback.use.death" : "donutback.use.back";
      if (!player.hasPermission(permission)) {
         player.sendMessage(get("general.no-permission", "&cYou don't have permission to do this."));
         return true;
      }

      BackLocationManager manager = BackLocationManager.getInstance();
      Location destination = deathBack
         ? manager.getDeathLocation(player.getUniqueId())
         : manager.getPreviousLocation(player.getUniqueId());

      if (destination == null) {
         player.sendMessage(get(
            deathBack ? "back.no-death-location" : "back.no-location",
            deathBack
               ? "#FF5555You have no death location to return to."
               : "#FF5555You have no location to go back to."
         ));
         return true;
      }

      if (destination.getWorld() == null) {
         player.sendMessage(get("back.world-unavailable", "#FF5555That world is not loaded."));
         return true;
      }

      if (deathBack) {
         manager.clearDeathLocation(player.getUniqueId());
      } else {
         manager.clearPreviousLocation(player.getUniqueId());
      }

      manager.markIgnoreNextTeleport(player.getUniqueId());
      oOKoOoOK.getInstance().teleportAsync(player, destination);
      player.sendMessage(get(
         deathBack ? "back.teleported-death" : "back.teleported",
         deathBack
            ? "#00FC88Teleported to your last death location."
            : "#00FC88Teleported to your previous location."
      ));
      return true;
   }

   private static String get(String key, String fallback) {
      try {
         return oOo0o0o0KoOK.get(key, fallback);
      } catch (Throwable ignored) {
         return LegacyColors.color(fallback);
      }
   }
}
