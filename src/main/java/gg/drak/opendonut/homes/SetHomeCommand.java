package gg.drak.opendonut.homes;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.KKo0KKoOK;

/**
 * Handles {@code /sethome} and {@code /sethome <name>}.
 * Unnamed calls claim the next free slot. Cap from {@code donuthomes.<N>} (up to 100);
 * {@code donuthomes.unlimited} removes the slot cap.
 */
public final class SetHomeCommand implements CommandExecutor, TabCompleter {

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("Only players can use this command!");
         return true;
      }

      if (args.length == 0) {
         setUnnamed(player);
         return true;
      }

      String rawName = HomesSupport.normalizeName(String.join(" ", args));
      if (rawName.isEmpty()) {
         HomesSupport.send(player, "homes.name-empty", "&cName cannot be empty!");
         return true;
      }

      boolean trimmed = rawName.length() > HomesSupport.MAX_NAME_LENGTH;
      String name = HomesSupport.clampName(rawName);
      if (trimmed) {
         HomesSupport.send(player, "homes.name-too-long", "&eName too long! Trimmed to 30 characters.");
      }

      int maxHomes = HomesSupport.getMaxHomes(player);
      HomesSupport.getHomes(player.getUniqueId()).whenComplete((homes, error) -> HomesSupport.runOnPlayer(player, () -> {
         if (error != null) {
            HomesSupport.send(player, "homes.set-failed", "&cFailed to save home!");
            return;
         }

         List<KKo0KKoOK> current = homes == null ? List.of() : homes;
         var existing = current.stream()
            .filter(home -> {
               String custom = home.getCustomName();
               return custom != null && custom.equalsIgnoreCase(name);
            })
            .findFirst();

         int slot;
         if (existing.isPresent()) {
            slot = existing.get().getNumber();
         } else {
            slot = HomesSupport.pickFreeSlot(current, maxHomes);
            if (slot < 0) {
               HomesSupport.send(player, "homes.limit-reached", "&cYou reached home limits.");
               return;
            }
         }

         saveNamed(player, slot, name);
      }));
      return true;
   }

   private static void setUnnamed(Player player) {
      int maxHomes = HomesSupport.getMaxHomes(player);
      if (maxHomes <= 0) {
         HomesSupport.send(player, "homes.limit-reached", "&cYou reached home limits.");
         return;
      }

      HomesSupport.getHomes(player.getUniqueId()).whenComplete((homes, error) -> HomesSupport.runOnPlayer(player, () -> {
         if (error != null) {
            HomesSupport.send(player, "homes.set-failed", "&cFailed to save home!");
            return;
         }

         List<KKo0KKoOK> current = homes == null ? List.of() : homes;
         if (!HomesSupport.canSetMoreHomes(player, current)) {
            HomesSupport.send(player, "homes.limit-reached", "&cYou reached home limits.");
            return;
         }

         int slot = HomesSupport.pickFreeSlot(current, maxHomes);
         if (slot < 0) {
            HomesSupport.send(player, "homes.limit-reached", "&cYou reached home limits.");
            return;
         }

         HomesSupport.manager().setHome(player, slot).whenComplete((saved, saveError) -> HomesSupport.runOnPlayer(player, () -> {
            if (saveError != null || saved == null || !saved) {
               HomesSupport.send(player, "homes.set-failed", "&cFailed to save home!");
               return;
            }
            HomesSupport.send(
               player,
               "homes.set",
               "&7Home #37A2FF%number% &7set!",
               "%number%",
               Integer.toString(slot)
            );
         }));
      }));
   }

   private static void saveNamed(Player player, int slot, String name) {
      HomesSupport.manager().setHome(player, slot).whenComplete((saved, saveError) -> HomesSupport.runOnPlayer(player, () -> {
         if (saveError != null || saved == null || !saved) {
            HomesSupport.send(player, "homes.set-failed", "&cFailed to save home!");
            return;
         }

         HomesSupport.manager().renameHome(player.getUniqueId(), slot, name)
            .whenComplete((renamed, renameError) -> HomesSupport.runOnPlayer(player, () -> {
               if (renameError != null || renamed == null || !renamed) {
                  HomesSupport.send(player, "homes.set-failed", "&cFailed to save home!");
                  return;
               }
               HomesSupport.send(player, "homes.set-named", "&7Home set as #37A2FF%name%", "%name%", name);
            }));
      }));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!(sender instanceof Player player) || args.length != 1) {
         return Collections.emptyList();
      }

      List<KKo0KKoOK> homes = HomesSupport.manager().getHomesSync(player.getUniqueId());
      String prefix = args[0].toLowerCase(Locale.ROOT);
      return homes.stream()
         .map(KKo0KKoOK::getCustomName)
         .filter(name -> name != null && !name.isBlank())
         .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
         .distinct()
         .sorted(String.CASE_INSENSITIVE_ORDER)
         .toList();
   }
}
