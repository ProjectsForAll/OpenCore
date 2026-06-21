package gg.drak.opendonut.display;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.DonutSMPCore;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class DisplayNameService {
   private static DisplayNameService instance;

   private final DonutSMPCore plugin;
   private final MiniMessage miniMessage = MiniMessage.miniMessage();
   private final LegacyComponentSerializer legacySerializer = LegacyComponentSerializer.builder()
      .character('§')
      .hexColors()
      .useUnusualXRepeatedCharacterHexFormat()
      .build();
   private LuckPerms luckPerms;

   public DisplayNameService(DonutSMPCore plugin) {
      this.plugin = plugin;
      instance = this;
      this.hookLuckPerms();
   }

   public static DisplayNameService getInstance() {
      return instance;
   }

   public void reload() {
      this.hookLuckPerms();
   }

   public String resolve(Player player) {
      if (player == null) {
         return "";
      }

      String format = this.plugin.getConfig().getString(
         "display-name.format",
         "%prefix%%nickname%%suffix%"
      );

      NickManager nickManager = NickManager.getInstance();
      String nickname = nickManager == null ? player.getName() : nickManager.getNicknameOrName(player);

      String resolved = format
         .replace("%prefix%", this.getPrefix(player))
         .replace("%suffix%", this.getSuffix(player))
         .replace("%nickname%", nickname)
         .replace("%player%", player.getName());

      return LegacyColors.color(resolved);
   }

   public String resolvePlain(Player player) {
      return stripLegacyColors(resolve(player));
   }

   private String getPrefix(Player player) {
      if (this.luckPerms == null) {
         return "";
      }
      try {
         User user = this.luckPerms.getUserManager().getUser(player.getUniqueId());
         if (user == null) {
            return "";
         }
         CachedMetaData meta = user.getCachedData().getMetaData();
         String prefix = meta.getPrefix();
         return prefix == null || prefix.isEmpty() ? "" : this.parseMiniMessage(prefix);
      } catch (Exception ignored) {
         return "";
      }
   }

   private String getSuffix(Player player) {
      if (this.luckPerms == null) {
         return "";
      }
      try {
         User user = this.luckPerms.getUserManager().getUser(player.getUniqueId());
         if (user == null) {
            return "";
         }
         CachedMetaData meta = user.getCachedData().getMetaData();
         String suffix = meta.getSuffix();
         return suffix == null || suffix.isEmpty() ? "" : this.parseMiniMessage(suffix);
      } catch (Exception ignored) {
         return "";
      }
   }

   private void hookLuckPerms() {
      try {
         if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            this.luckPerms = LuckPermsProvider.get();
         } else {
            this.luckPerms = null;
         }
      } catch (Exception ignored) {
         this.luckPerms = null;
      }
   }

   private String parseMiniMessage(String input) {
      if (input == null || input.isEmpty()) {
         return "";
      }
      try {
         String miniInput = LegacyColors.convertLegacyHexToMiniMessage(input);
         if (miniInput.indexOf('<') >= 0) {
            return this.legacySerializer.serialize(this.miniMessage.deserialize(miniInput));
         }
      } catch (Exception ignored) {
      }
      return LegacyColors.color(input);
   }

   private static String stripLegacyColors(String value) {
      if (value == null) {
         return "";
      }
      return value.replaceAll("§[0-9a-fk-orA-FK-OR]", "");
   }
}
