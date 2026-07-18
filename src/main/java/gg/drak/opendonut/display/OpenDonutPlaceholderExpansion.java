package gg.drak.opendonut.display;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.credits.CreditsManager;
import gg.drak.opendonut.karma.KarmaService;
import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class OpenDonutPlaceholderExpansion extends PlaceholderExpansion {
   private final DonutSMPCore plugin;

   public OpenDonutPlaceholderExpansion(DonutSMPCore plugin) {
      this.plugin = plugin;
   }

   @Override
   public @NotNull String getIdentifier() {
      return "opendonut";
   }

   @Override
   public @NotNull String getAuthor() {
      return "OpenDonut";
   }

   @Override
   public @NotNull String getVersion() {
      return this.plugin.getDescription().getVersion();
   }

   @Override
   public boolean persist() {
      return true;
   }

   @Override
   public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
      if (player == null) {
         return "";
      }

      if (params.equalsIgnoreCase("credits")) {
         CreditsManager manager = CreditsManager.getInstance();
         if (manager == null) {
            return "0";
         }
         return manager.format(manager.getBalance(player));
      }

      if (params.equalsIgnoreCase("karma")) {
         KarmaService karma = KarmaService.getInstance();
         if (karma == null) {
            return "0";
         }
         return karma.format(karma.getKarma(player));
      }

      if (!player.isOnline()) {
         return "";
      }

      Player online = player.getPlayer();
      if (online == null) {
         return "";
      }

      if (params.equalsIgnoreCase("user_displayname")) {
         DisplayNameService service = DisplayNameService.getInstance();
         if (service == null) {
            return online.getName();
         }
         return service.resolve(online);
      }

      if (params.equalsIgnoreCase("user_nickname")) {
         NickManager manager = NickManager.getInstance();
         if (manager == null) {
            return online.getName();
         }
         return manager.getNicknameOrName(online);
      }

      return null;
   }

   public static void registerIfAvailable(DonutSMPCore plugin) {
      if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
         return;
      }
      new OpenDonutPlaceholderExpansion(plugin).register();
   }
}
