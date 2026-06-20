package gg.drak.opendonut.chat;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.model.user.User;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.HoverEvent.Action;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Statistic;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.RegisteredServiceProvider;
import gg.drak.opendonut.tags.TagManager;
import skido.KoOKKo0K;
import skido.oOo0o0o0KoOK;

public class ChatHoverListener implements Listener {
   private final Economy economy;
   private final gg.drak.opendonut.DonutSMPCore plugin = gg.drak.opendonut.DonutSMPCore.getInstance();
   private LuckPerms luckPerms;
   private final MiniMessage miniMessage;
   private final LegacyComponentSerializer legacySerializer;
   private static final Pattern GRADIENT_SHORTHAND = Pattern.compile("<(#[A-Fa-f0-9]{6})>(.*?)</(#[A-Fa-f0-9]{6})>");
   private static final Pattern LEGACY_HEX_PATTERN = Pattern.compile("[&§]x(?:[&§][0-9A-Fa-f]){6}");
   private static final Pattern AMPERSAND_HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");
   private static final Pattern MINIMESSAGE_TAG_PATTERN = Pattern.compile("<(?:/?[a-zA-Z!/#]|#[A-Fa-f0-9]{6})");
   private static final String VALID_CODE_CHARS = "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx";

   public ChatHoverListener() {
      this.economy = this.plugin.getEconomy();
      this.miniMessage = MiniMessage.miniMessage();
      this.legacySerializer = LegacyComponentSerializer.builder().character('§').hexColors().useUnusualXRepeatedCharacterHexFormat().build();

      try {
         if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            this.luckPerms = LuckPermsProvider.get();
            this.plugin.getLogger().info("[Chat] LuckPerms hooked successfully!");
         }
      } catch (Exception var2) {
         this.plugin.getLogger().warning("[Chat] LuckPerms not found, prefix/suffix will not work.");
         this.luckPerms = null;
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onChat(AsyncPlayerChatEvent var1) {
      Player var2 = var1.getPlayer();
      FileConfiguration var3 = this.plugin.getConfig();
      boolean var4 = var3.getBoolean("chat.custom-format.enabled", false);
      if (var4) {
         String var5 = this.buildHoverText(var2);
         String var7 = var3.getString("chat.custom-format.format", "%prefix%&f%player%%suffix% &8» &f%message%");
         String var8 = this.getPrefix(var2);
         String var9 = this.getSuffix(var2);
         var7 = KoOKKo0K.color(var7);
         var7 = var7.replace("%prefix%", var8);
         var7 = var7.replace("%suffix%", var9);
         var7 = var7.replace("%player%", var2.getName());
         var7 = this.applyTagPlaceholders(var7, var2);
         if (var3.getBoolean("chat.custom-format.placeholderapi", true) && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            try {
               var7 = PlaceholderAPI.setPlaceholders(var2, var7);
            } catch (Throwable var17) {
            }
         }

         var7 = var7.replace("%message%", var1.getMessage());
         String var6 = ChatColor.translateAlternateColorCodes('&', var7);
         var6 = KoOKKo0K.color(var6);
         String playerName = var2.getName();
         int nameIndex = var6.indexOf(playerName);
         if (nameIndex == -1) {
            var1.setCancelled(true);

            for (BaseComponent var29 : TextComponent.fromLegacyText(var6)) {
               Bukkit.getServer().spigot().broadcast(var29);
            }
         } else {
            String beforeName = var6.substring(0, nameIndex);
            String afterName = var6.substring(nameIndex + playerName.length());
            String playerFormat = ChatColor.getLastColors(beforeName);
            TextComponent var11 = new TextComponent();
            if (!beforeName.isEmpty()) {
               for (BaseComponent var15 : TextComponent.fromLegacyText(beforeName)) {
                  var11.addExtra(var15);
               }
            }

            TextComponent var28 = new TextComponent();
            for (BaseComponent var15 : TextComponent.fromLegacyText(playerFormat + playerName)) {
               var28.addExtra(var15);
            }

            var28.setHoverEvent(new HoverEvent(Action.SHOW_TEXT, TextComponent.fromLegacyText(KoOKKo0K.color(var5))));
            var28.setClickEvent(new ClickEvent(net.md_5.bungee.api.chat.ClickEvent.Action.SUGGEST_COMMAND, "/msg " + playerName));
            var11.addExtra(var28);
            if (!afterName.isEmpty()) {
               for (BaseComponent var16 : TextComponent.fromLegacyText(afterName)) {
                  var11.addExtra(var16);
               }
            }

            var1.setCancelled(true);
            Bukkit.getServer().spigot().broadcast(var11);
         }
      }
   }

   private String convertGradientShorthand(String var1) {
      if (var1 == null) {
         return "";
      } else {
         Matcher var2 = GRADIENT_SHORTHAND.matcher(var1);
         StringBuffer var3 = new StringBuffer();

         while (var2.find()) {
            String var4 = var2.group(1);
            String var5 = var2.group(2);
            String var6 = var2.group(3);
            String var7 = this.convertLegacyToMiniMessage(var5);
            String var8 = "<gradient:" + var4 + ":" + var6 + ">" + var7 + "</gradient>";
            var2.appendReplacement(var3, Matcher.quoteReplacement(var8));
         }

         var2.appendTail(var3);
         return var3.toString();
      }
   }

   private String parseMiniMessage(String var1) {
      if (var1 != null && !var1.isEmpty()) {
         try {
            String var2 = convertLegacyHexToMiniMessage(var1);
            String var3 = this.convertGradientShorthand(var2);
            String var4;
            if (!this.usesMiniMessageTags(var3)) {
               var4 = KoOKKo0K.color(var3);
               var4 = ChatColor.translateAlternateColorCodes('&', var4);
            } else {
               var3 = this.convertLegacyToMiniMessage(var3);
               Component var5 = this.miniMessage.deserialize(var3);
               var4 = this.legacySerializer.serialize(var5);
            }

            return finishLegacyMeta(var1, var4);
         } catch (Exception var6) {
            this.plugin.getLogger().warning("[Chat] Failed to parse MiniMessage: " + var1 + " - " + var6.getMessage());
            String fallback = ChatColor.translateAlternateColorCodes('&', KoOKKo0K.color(var1));
            return finishLegacyMeta(var1, fallback);
         }
      } else {
         return "";
      }
   }

   private static String finishLegacyMeta(String original, String parsed) {
      String result = stripOrphanAmpersands(parsed);
      if (result == null || result.isEmpty() || endsWithReset(original)) {
         return result == null ? "" : result;
      }

      while (result.endsWith("§r") || result.endsWith("§R")) {
         result = result.substring(0, result.length() - 2);
      }

      return result;
   }

   private static boolean endsWithReset(String value) {
      if (value == null || value.isEmpty()) {
         return false;
      }

      String trimmed = value.trim();
      return trimmed.endsWith("&r")
         || trimmed.endsWith("&R")
         || trimmed.endsWith("§r")
         || trimmed.endsWith("§R")
         || trimmed.endsWith("<reset>")
         || trimmed.endsWith("</reset>");
   }

   private boolean usesMiniMessageTags(String var1) {
      return var1.contains("<gradient") || var1.contains("<rainbow") || MINIMESSAGE_TAG_PATTERN.matcher(var1).find();
   }

   private static String convertLegacyHexToMiniMessage(String var0) {
      if (var0 != null && !var0.isEmpty()) {
         String var1 = var0;
         if (var0.indexOf(38) >= 0 && var0.indexOf(35) >= 0) {
            Matcher var2 = AMPERSAND_HEX_PATTERN.matcher(var0);
            StringBuffer var3 = new StringBuffer(var0.length());

            while (var2.find()) {
               var2.appendReplacement(var3, Matcher.quoteReplacement("<#" + var2.group(1) + ">"));
            }

            var2.appendTail(var3);
            var1 = var3.toString();
         }

         if (var1.indexOf(120) < 0 && var1.indexOf(88) < 0) {
            return var1;
         } else {
            Matcher var4 = LEGACY_HEX_PATTERN.matcher(var1);
            if (!var4.find()) {
               return var1;
            } else {
               var4.reset();
               StringBuffer var5 = new StringBuffer(var1.length());

               while (var4.find()) {
                  String var6 = var4.group();
                  StringBuilder var7 = new StringBuilder("<#");

                  for (byte var8 = 3; var8 < var6.length(); var8 += 2) {
                     var7.append(var6.charAt(var8));
                  }

                  var7.append('>');
                  var4.appendReplacement(var5, Matcher.quoteReplacement(var7.toString()));
               }

               var4.appendTail(var5);
               return var5.toString();
            }
         }
      } else {
         return var0;
      }
   }

   private static String stripOrphanAmpersands(String var0) {
      if (var0 != null && !var0.isEmpty()) {
         if (var0.indexOf(38) < 0) {
            return var0;
         } else {
            int var1 = var0.length();
            StringBuilder var2 = new StringBuilder(var1);

            for (int var3 = 0; var3 < var1; var3++) {
               char var4 = var0.charAt(var3);
               if (var4 == '&') {
                  if (var3 + 1 < var1 && var0.charAt(var3 + 1) == '#') {
                     if (var3 + 7 <= var1 && isHexSequence(var0, var3 + 2, 6)) {
                        var2.append(var4);
                     }
                  } else if (var3 + 1 < var1 && VALID_CODE_CHARS.indexOf(var0.charAt(var3 + 1)) >= 0) {
                     var2.append(var4);
                  }
               } else {
                  var2.append(var4);
               }
            }

            return var2.toString();
         }
      } else {
         return var0;
      }
   }

   private static boolean isHexSequence(String var0, int var1, int var2) {
      if (var1 >= 0 && var1 + var2 <= var0.length()) {
         for (int var3 = var1; var3 < var1 + var2; var3++) {
            char var4 = var0.charAt(var3);
            if (Character.digit(var4, 16) < 0) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private String convertLegacyToMiniMessage(String var1) {
      if (var1 == null) {
         return "";
      } else {
         var1 = var1.replace("&0", "<black>");
         var1 = var1.replace("&1", "<dark_blue>");
         var1 = var1.replace("&2", "<dark_green>");
         var1 = var1.replace("&3", "<dark_aqua>");
         var1 = var1.replace("&4", "<dark_red>");
         var1 = var1.replace("&5", "<dark_purple>");
         var1 = var1.replace("&6", "<gold>");
         var1 = var1.replace("&7", "<gray>");
         var1 = var1.replace("&8", "<dark_gray>");
         var1 = var1.replace("&9", "<blue>");
         var1 = var1.replace("&a", "<green>");
         var1 = var1.replace("&A", "<green>");
         var1 = var1.replace("&b", "<aqua>");
         var1 = var1.replace("&B", "<aqua>");
         var1 = var1.replace("&c", "<red>");
         var1 = var1.replace("&C", "<red>");
         var1 = var1.replace("&d", "<light_purple>");
         var1 = var1.replace("&D", "<light_purple>");
         var1 = var1.replace("&e", "<yellow>");
         var1 = var1.replace("&E", "<yellow>");
         var1 = var1.replace("&f", "<white>");
         var1 = var1.replace("&F", "<white>");
         var1 = var1.replace("&l", "<bold>");
         var1 = var1.replace("&L", "<bold>");
         var1 = var1.replace("&m", "<strikethrough>");
         var1 = var1.replace("&M", "<strikethrough>");
         var1 = var1.replace("&n", "<underlined>");
         var1 = var1.replace("&N", "<underlined>");
         var1 = var1.replace("&o", "<italic>");
         var1 = var1.replace("&O", "<italic>");
         var1 = var1.replace("&k", "<obfuscated>");
         var1 = var1.replace("&K", "<obfuscated>");
         var1 = var1.replace("&r", "<reset>");
         return var1.replace("&R", "<reset>");
      }
   }

   private String applyTagPlaceholders(String format, Player player) {
      String tag = this.resolveTag(player);
      if (tag.isEmpty()) {
         return format.replace("%tag-left%", "").replace("%tag-right%", "").replace("%tag%", "");
      }
      return format
         .replace("%tag-left%", " " + tag)
         .replace("%tag-right%", tag + " ")
         .replace("%tag%", tag);
   }

   private String resolveTag(Player player) {
      TagManager manager = TagManager.getInstance();
      if (manager == null) {
         return "";
      }
      return manager.getActiveTagDisplay(player);
   }

   private String getPrefix(Player var1) {
      if (this.luckPerms == null) {
         return "";
      } else {
         try {
            User var2 = this.luckPerms.getUserManager().getUser(var1.getUniqueId());
            if (var2 == null) {
               return "";
            } else {
               CachedMetaData var3 = var2.getCachedData().getMetaData();
               String var4 = var3.getPrefix();
               return var4 != null && !var4.isEmpty() ? this.parseMiniMessage(var4) : "";
            }
         } catch (Exception var5) {
            return "";
         }
      }
   }

   private String getSuffix(Player var1) {
      if (this.luckPerms == null) {
         return "";
      } else {
         try {
            User var2 = this.luckPerms.getUserManager().getUser(var1.getUniqueId());
            if (var2 == null) {
               return "";
            } else {
               CachedMetaData var3 = var2.getCachedData().getMetaData();
               String var4 = var3.getSuffix();
               return var4 != null && !var4.isEmpty() ? this.parseMiniMessage(var4) : "";
            }
         } catch (Exception var5) {
            return "";
         }
      }
   }

   private String getPrimaryGroup(Player var1) {
      if (this.luckPerms == null) {
         return "";
      } else {
         try {
            User var2 = this.luckPerms.getUserManager().getUser(var1.getUniqueId());
            return var2 == null ? "" : var2.getPrimaryGroup();
         } catch (Exception var3) {
            return "";
         }
      }
   }

   private String buildHoverText(Player var0) {
      LuckPerms var1 = this.luckPerms;
      if (var1 == null) {
         try {
            RegisteredServiceProvider var2 = Bukkit.getServicesManager().getRegistration(LuckPerms.class);
            if (var2 != null) {
               var1 = (LuckPerms)var2.getProvider();
            }
         } catch (Throwable var14) {
         }
      }

      Economy var15 = null;

      try {
         RegisteredServiceProvider var3 = Bukkit.getServicesManager().getRegistration(Economy.class);
         if (var3 != null) {
            var15 = (Economy)var3.getProvider();
         }
      } catch (Throwable var13) {
      }

      String var16 = this.getPrefixForHover(var0, var1);
      String var17 = formatMoneyStatic(var15 != null ? var15.getBalance(var0) : 0.0);
      String var5 = String.valueOf(var0.getStatistic(Statistic.PLAYER_KILLS));
      String var6 = formatPlaytimeStatic(var0.getStatistic(Statistic.PLAY_ONE_MINUTE));
      String var7 = String.valueOf(var0.getStatistic(Statistic.DEATHS));
      String var8 = getShardsStatic(var0);
      List var9 = oOo0o0o0KoOK.getList("chat.hover");
      StringBuilder var10 = new StringBuilder();

      for (int var11 = 0; var11 < var9.size(); var11++) {
         String var12 = ((String)var9.get(var11))
            .replace("%prefix%", var16)
            .replace("%player%", var0.getName())
            .replace("%money%", var17)
            .replace("%kills%", var5)
            .replace("%playtime%", var6)
            .replace("%deaths%", var7)
            .replace("%shards%", var8);
         var10.append(var12);
         if (var11 < var9.size() - 1) {
            var10.append("\n§r");
         }
      }

      return var10.toString();
   }

   private String getPrefixForHover(Player var1, LuckPerms var2) {
      if (var2 == null) {
         return "";
      }

      try {
         User var3 = var2.getUserManager().getUser(var1.getUniqueId());
         if (var3 == null) {
            return "";
         }

         String var4 = var3.getCachedData().getMetaData().getPrefix();
         if (var4 == null || var4.isEmpty()) {
            return "";
         }

         String var5 = this.parseMiniMessage(var4);
         return var5.isEmpty() ? "" : var5 + "§r ";
      } catch (Throwable var6) {
         return "";
      }
   }

   private static String formatMoneyStatic(double var0) {
      return KoOKKo0K.formatPrice(var0).replace("$", "").trim();
   }

   private static String formatPlaytimeStatic(int var0) {
      long var1 = (long)(var0 / 20 % 60);
      long var3 = (long)(var0 / 20 / 60 % 60);
      long var5 = (long)(var0 / 20 / 3600 % 24);
      long var7 = (long)(var0 / 20 / 86400);
      if (var7 > 0L) {
         return var7 + "d " + var5 + "h";
      } else if (var5 > 0L) {
         return var5 + "h " + var3 + "m";
      } else {
         return var3 > 0L ? var3 + "m " + var1 + "s" : var1 + "s";
      }
   }

   private static String getShardsStatic(Player var0) {
      return Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI") ? PlaceholderAPI.setPlaceholders(var0, "%donutsmpcore_shards%") : "0";
   }

   private String formatMoney(double var1) {
      return KoOKKo0K.formatPrice(var1).replace("$", "").trim();
   }

   private String formatPlaytime(int var1) {
      long var2 = (long)(var1 / 20 % 60);
      long var4 = (long)(var1 / 20 / 60 % 60);
      long var6 = (long)(var1 / 20 / 3600 % 24);
      long var8 = (long)(var1 / 20 / 86400);
      if (var8 > 0L) {
         return var8 + "d " + var6 + "h";
      } else if (var6 > 0L) {
         return var6 + "h " + var4 + "m";
      } else {
         return var4 > 0L ? var4 + "m " + var2 + "s" : var2 + "s";
      }
   }

   private String getShards(Player var1) {
      return Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI") ? PlaceholderAPI.setPlaceholders(var1, "%donutsmpcore_shards%") : "0";
   }
}
