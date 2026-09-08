package gg.drak.opendonut.msg;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.ChatText;
import skido.oOo0o0o0KoOK;
import gg.drak.opendonut.util.PlayerTabCompletion;

/**
 * Command handler for /msg and /reply (aliases: tell, r, whisper, etc.).
 */
public final class MsgCommand implements CommandExecutor, TabCompleter {
   public MsgCommand() {
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("Only players can send private messages.");
         return true;
      }

      String commandName = command.getName().toLowerCase();
      if (commandName.equals("reply") || commandName.equals("r")) {
         return handleReply(player, args);
      }

      return handleMsg(player, args);
   }

   private boolean handleMsg(Player sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(get("msg.usage-msg", "#FF5555Usage: /msg <player> <message>"));
         return true;
      }

      MsgManager.sendMessage(sender, args[0], joinFrom(args, 1));
      return true;
   }

   private boolean handleReply(Player sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(get("msg.usage-reply", "#FF5555Usage: /r <message>"));
         return true;
      }

      UUID replyUuid = MsgManager.getReplyUuid(sender.getUniqueId());
      String replyName = MsgManager.getReplyName(sender.getUniqueId());
      if (replyUuid == null || replyName == null) {
         sender.sendMessage(get("msg.no-reply-target", "#FF5555You have no one to reply to."));
         return true;
      }

      MsgManager.sendMessage(sender, replyName, joinFrom(args, 0));
      return true;
   }

   private static String joinFrom(String[] args, int startIndex) {
      StringBuilder builder = new StringBuilder();

      for (int i = startIndex; i < args.length; i++) {
         if (i > startIndex) {
            builder.append(' ');
         }
         builder.append(args[i]);
      }

      return builder.toString();
   }

   private static String get(String key, String fallback) {
      try {
         return oOo0o0o0KoOK.get(key, fallback);
      } catch (Throwable ignored) {
         return LegacyColors.color(fallback);
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      String commandName = command.getName().toLowerCase();
      if (commandName.equals("reply") || commandName.equals("r")) {
         return Collections.emptyList();
      }

      if (args.length == 1) {
         return PlayerTabCompletion.onlineNamesExcludingSender(sender, args[0]);
      }

      return Collections.emptyList();
   }
}
