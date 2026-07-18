package gg.drak.opendonut.workbench;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class WorkbenchCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.workbench";

   private final WorkbenchType fixedType;

   public WorkbenchCommand() {
      this(null);
   }

   public WorkbenchCommand(WorkbenchType fixedType) {
      this.fixedType = fixedType;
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

      WorkbenchType type = fixedType;
      if (type == null) {
         if (args.length < 1) {
            player.sendMessage(LegacyColors.color(
               "#FF5555Usage: /workbench <crafting|anvil|stonecutter|smith|grindstone|loom|cartography|enchanting>"
            ));
            return true;
         }
         type = WorkbenchType.fromInput(args[0]).orElse(null);
         if (type == null) {
            player.sendMessage(LegacyColors.color("#FF5555Unknown workbench type: #FFFFFF" + args[0]));
            return true;
         }
      }

      type.open(player);
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (fixedType != null || args.length != 1) {
         return Collections.emptyList();
      }
      String prefix = args[0].toLowerCase(Locale.ROOT);
      List<String> suggestions = new ArrayList<>();
      for (WorkbenchType type : WorkbenchType.values()) {
         for (String name : type.aliases()) {
            if (name.startsWith(prefix)) {
               suggestions.add(name);
            }
         }
      }
      return suggestions;
   }

   public static WorkbenchType typeForLabel(String label) {
      return WorkbenchType.fromInput(label).orElse(null);
   }

   public static List<String> allAliases() {
      return Arrays.stream(WorkbenchType.values())
         .flatMap(type -> Arrays.stream(type.aliases()))
         .toList();
   }
}
