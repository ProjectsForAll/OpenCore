package gg.drak.opendonut.alias;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class AliasTabCompleter {
   private AliasTabCompleter() {
   }

   public static List<String> complete(CustomAlias alias, CommandSender sender, String[] args) {
      if (alias == null || !alias.tabComplete()) {
         return List.of();
      }

      List<String> suggestions = new ArrayList<>();
      for (String line : alias.tabCompletes()) {
         suggestions.addAll(resolveLine(line, sender, args));
      }

      if (suggestions.isEmpty() && !alias.commandsForTab().isEmpty()) {
         String first = alias.commandsForTab().get(0);
         String[] parts = first.split("\\s+");
         if (parts.length > args.length) {
            suggestions.add(parts[args.length]);
         }
      }

      String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase();
      return suggestions.stream()
         .filter(value -> value.toLowerCase().startsWith(prefix))
         .distinct()
         .sorted()
         .limit(50)
         .toList();
   }

   private static List<String> resolveLine(String line, CommandSender sender, String[] args) {
      int depth = args.length;
      String[] branches = line.split("-");
      if (depth >= branches.length) {
         return List.of();
      }
      String segment = branches[depth];
      List<String> values = new ArrayList<>();
      for (String token : segment.split(",")) {
         values.addAll(resolveToken(token.trim(), sender));
      }
      return values;
   }

   private static List<String> resolveToken(String token, CommandSender sender) {
      return switch (token.toLowerCase()) {
         case "[playername]", "[allplayername]" -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
         case "[gamemode]" -> List.of("survival", "creative", "adventure", "spectator");
         case "[worlds]" -> Bukkit.getWorlds().stream().map(World::getName).toList();
         case "[itemname]" -> Arrays.stream(Material.values())
            .filter(material -> !material.isAir())
            .map(material -> material.name().toLowerCase(Locale.ROOT))
            .limit(100)
            .toList();
         case "[customalias]" -> {
            AliasManager manager = AliasManager.getInstance();
            yield manager == null ? List.of() : new ArrayList<>(manager.getAliases().keySet());
         }
         default -> List.of(token);
      };
   }

   public static List<String> commandsForFirstTab(CustomAlias alias) {
      if (alias == null || alias.tabCompletes().isEmpty()) {
         return List.of();
      }
      return alias.tabCompletes().stream()
         .map(line -> line.split("-", 2)[0])
         .flatMap(segment -> List.of(segment.split(",")).stream())
         .map(String::trim)
         .distinct()
         .toList();
   }
}
