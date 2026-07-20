package gg.drak.opendonut.collections;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class CollectionsLeaderboardCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can open collections leaderboards."));
         return true;
      }

      if (CollectionsService.getInstance() == null) {
         player.sendMessage(LegacyColors.color("#FF5555Collections are currently disabled."));
         return true;
      }

      if (args.length == 0) {
         new CollectionsLeaderboardHubGui(player).open();
         return true;
      }

      String first = args[0].toLowerCase(Locale.ROOT);
      if (first.equals("overall") || first.equals("all") || first.equals("total")) {
         new CollectionsLeaderboardHubGui(player).openOverallBoard();
         return true;
      }

      CollectionCategory category = parseCategory(first);
      if (category != null) {
         if (args.length >= 2) {
            String second = args[1].toLowerCase(Locale.ROOT);
            if (second.equals("total") || second.equals("all")) {
               new CollectionsLeaderboardCategoryGui(player, category).openCategoryTotalBoard();
               return true;
            }
            CollectionDefinition definition = resolveDefinition(second, category);
            if (definition != null) {
               new CollectionsLeaderboardCategoryGui(player, category).openCollectionBoard(definition.id());
               return true;
            }
         }
         new CollectionsLeaderboardCategoryGui(player, category).open();
         return true;
      }

      CollectionDefinition definition = CollectionsService.getInstance().getConfig().getDefinition(first);
      if (definition != null) {
         new CollectionsLeaderboardCategoryGui(player, definition.category()).openCollectionBoard(definition.id());
         return true;
      }

      new CollectionsLeaderboardHubGui(player).open();
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (CollectionsService.getInstance() == null) {
         return Collections.emptyList();
      }

      if (args.length == 1) {
         List<String> options = new ArrayList<>();
         options.add("overall");
         for (CollectionCategory category : CollectionCategory.values()) {
            if (category == CollectionCategory.BOSS) {
               continue;
            }
            options.add(category.name().toLowerCase(Locale.ROOT));
         }
         for (CollectionDefinition definition : CollectionsService.getInstance().getConfig().getDefinitionsById().values()) {
            options.add(definition.id());
         }
         return filterPrefix(options, args[0]);
      }

      if (args.length == 2) {
         CollectionCategory category = parseCategory(args[0]);
         if (category == null) {
            return Collections.emptyList();
         }
         List<String> options = new ArrayList<>();
         options.add("total");
         for (CollectionDefinition definition : CollectionsService.getInstance().getConfig().getDefinitions(category)) {
            options.add(definition.id());
         }
         return filterPrefix(options, args[1]);
      }

      return Collections.emptyList();
   }

   private static CollectionCategory parseCategory(String raw) {
      if (raw == null) {
         return null;
      }
      for (CollectionCategory category : CollectionCategory.values()) {
         if (category.name().equalsIgnoreCase(raw) || category.displayName().equalsIgnoreCase(raw)) {
            return category;
         }
      }
      return null;
   }

   private static CollectionDefinition resolveDefinition(String raw, CollectionCategory category) {
      CollectionsConfig config = CollectionsService.getInstance().getConfig();
      CollectionDefinition direct = config.getDefinition(raw);
      if (direct != null && direct.category() == category) {
         return direct;
      }
      for (CollectionDefinition definition : config.getDefinitions(category)) {
         if (definition.displayName().equalsIgnoreCase(raw) || definition.id().equalsIgnoreCase(raw)) {
            return definition;
         }
      }
      return null;
   }

   private static List<String> filterPrefix(List<String> options, String prefix) {
      String lower = prefix.toLowerCase(Locale.ROOT);
      List<String> matches = new ArrayList<>();
      for (String option : options) {
         if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
            matches.add(option);
         }
      }
      return matches;
   }
}
