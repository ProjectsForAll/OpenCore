package gg.drak.opendonut.crates;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.util.ChatPromptManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import gg.drak.opendonut.util.ChatText;

public final class CrateAdminCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("donutcore.admin")) {
         sender.sendMessage(LegacyColors.color("#FF5555No permission."));
         return true;
      }

      if (command.getName().equalsIgnoreCase("crateeditor") || (args.length == 1 && args[0].equalsIgnoreCase("editor"))) {
         return handleEditor(sender);
      }

      if (args.length == 0) {
         sendUsage(sender);
         return true;
      }

      String sub = args[0].toLowerCase();
      switch (sub) {
         case "removecrate":
            return handleRemoveCrate(sender, args);
         case "resetkeysall":
            return handleResetKeysAll(sender, args);
         case "editor":
            return handleEditor(sender);
         case "types":
            sender.sendMessage(LegacyColors.color("#00FC88Configured crate types: #FFFFFF" + CrateTypeRegistry.formatTypeList()));
            return true;
         default:
            sendUsage(sender);
            return true;
      }
   }

   private boolean handleRemoveCrate(CommandSender sender, String[] args) {
      if (args.length != 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /crateadmin removecrate <type>"));
         return true;
      }

      if (!CrateTypeRegistry.isConfigured(args[1])) {
         sender.sendMessage(LegacyColors.color("#FF5555Unknown crate type. Configured: " + CrateTypeRegistry.formatTypeList()));
         return true;
      }

      if (!CrateTypeRegistry.isRuntimeSupported(args[1])) {
         sender.sendMessage(LegacyColors.color("#FF5555That crate type is configured but not supported by the runtime engine."));
         return true;
      }

      CrateAdminService.removeCrate(args[1]);
      sender.sendMessage(LegacyColors.color("#00FC88Removed crate location and hologram for #FFFFFF" + args[1].toLowerCase()));
      return true;
   }

   private boolean handleResetKeysAll(CommandSender sender, String[] args) {
      List<String> types;
      if (args.length == 1) {
         types = List.of("all");
      } else {
         types = List.of(args[1].toLowerCase());
      }

      if (!types.get(0).equals("all") && !CrateTypeRegistry.isConfigured(types.get(0))) {
         sender.sendMessage(LegacyColors.color("#FF5555Unknown crate type. Use 'all' or one of: " + CrateTypeRegistry.formatTypeList()));
         return true;
      }

      int affected = CrateAdminService.resetKeysForAllPlayers(types);
      String target = types.get(0).equals("all") ? "all configured crate types" : types.get(0);
      sender.sendMessage(LegacyColors.color("#00FC88Reset crate keys for #FFFFFF" + target + "#00FC88. Touched approximately #FFFFFF" + affected + "#00FC88 player records."));
      return true;
   }

   private boolean handleEditor(CommandSender sender) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can open the crate editor."));
         return true;
      }

      ChatPromptManager.getInstance().cancel(player);
      new CrateEditorGui(player).openTypeList();
      return true;
   }

   private void sendUsage(CommandSender sender) {
      sender.sendMessage(LegacyColors.color("#38C1FC/crateadmin removecrate <type>"));
      sender.sendMessage(LegacyColors.color("#38C1FC/crateadmin resetkeysall [type|all]"));
      sender.sendMessage(LegacyColors.color("#38C1FC/crateadmin editor"));
      sender.sendMessage(LegacyColors.color("#38C1FC/crateadmin types"));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission("donutcore.admin")) {
         return Collections.emptyList();
      }

      ArrayList<String> completions = new ArrayList<>();
      if (args.length == 1) {
         for (String option : List.of("removecrate", "resetkeysall", "editor", "types")) {
            if (option.startsWith(args[0].toLowerCase())) {
               completions.add(option);
            }
         }
      } else if (args.length == 2) {
         if (args[0].equalsIgnoreCase("removecrate") || args[0].equalsIgnoreCase("resetkeysall")) {
            if ("resetkeysall".equalsIgnoreCase(args[0]) && "all".startsWith(args[1].toLowerCase())) {
               completions.add("all");
            }
            for (String type : CrateTypeRegistry.getConfiguredTypes()) {
               if (type.startsWith(args[1].toLowerCase())) {
                  completions.add(type);
               }
            }
         }
      }
      return completions;
   }

   public static ItemStack button(Material material, String name, List<String> lore) {
      ItemStack item = new ItemStack(material);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color(name));
         if (lore != null) {
            meta.setLore(lore.stream().map(ChatText::color).toList());
         }
         item.setItemMeta(meta);
      }
      return item;
   }
}
