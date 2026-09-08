package gg.drak.opendonut.inventorybackup;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import gg.drak.opendonut.util.PlayerTabCompletion;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.ChatText;
public final class InventoryBackupCommand implements CommandExecutor, TabCompleter {
   private static final String PERMISSION = "donutinvs.restore";

   private final InventoryBackupService service;

   public InventoryBackupCommand(InventoryBackupService service) {
      this.service = service;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player admin)) {
         sender.sendMessage("Only players can use this command.");
         return true;
      }

      if (!admin.hasPermission(PERMISSION)) {
         admin.sendMessage(LegacyColors.color("#FF5555You don't have permission to do this."));
         return true;
      }

      if (args.length < 2 || !args[0].equalsIgnoreCase("restore")) {
         admin.sendMessage(LegacyColors.color("#FF5555Usage: /donutinvs restore <player>"));
         return true;
      }

      if (!service.isEnabled()) {
         admin.sendMessage(LegacyColors.color("#FF5555Inventory backup saving is disabled — only existing snapshots can be restored."));
      }

      Player target = Bukkit.getPlayer(args[1]);
      if (target == null || !target.isOnline()) {
         admin.sendMessage(LegacyColors.color("#FF5555Player not found."));
         return true;
      }

      service.openRestoreGui(admin, target);
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         return Collections.emptyList();
      }

      if (args.length == 1) {
         return filterPrefix(List.of("restore"), args[0]);
      }

      if (args.length == 2 && args[0].equalsIgnoreCase("restore")) {
         return PlayerTabCompletion.onlineNamesExcludingSender(sender, args[1]);
      }

      return Collections.emptyList();
   }

   private static List<String> filterPrefix(List<String> options, String prefix) {
      if (prefix == null || prefix.isEmpty()) {
         return options;
      }
      String lower = prefix.toLowerCase();
      return options.stream().filter(option -> option.toLowerCase().startsWith(lower)).toList();
   }
}
