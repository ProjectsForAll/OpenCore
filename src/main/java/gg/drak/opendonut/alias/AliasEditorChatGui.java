package gg.drak.opendonut.alias;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class AliasEditorChatGui {
   private static final int SHORTEN_LINES = 50;
   private static AliasEditorChatInput chatInput;

   private AliasEditorChatGui() {
   }

   static void bindChatInput(AliasEditorChatInput input) {
      chatInput = input;
   }

   static void openList(Player player, int page) {
      AliasManager manager = AliasManager.getInstance();
      if (manager == null) {
         return;
      }

      List<CustomAlias> aliases = new ArrayList<>(manager.getAliases().values());
      AliasEditorPageInfo pageInfo = new AliasEditorPageInfo(aliases.size(), page);

      player.sendMessage(AliasEditorMessages.spliter(""));

      int lineNumber = 0;
      for (CustomAlias alias : aliases) {
         if (!pageInfo.isEntryOk()) {
            continue;
         }
         lineNumber++;
         int displayNumber = pageInfo.getStart() + lineNumber;
         String token = AliasEditorMessages.aliasCommandToken(alias.name());
         String lore = buildAliasHover(alias);

         ClickableRawMessage line = new ClickableRawMessage();
         line
            .addText(AliasEditorMessages.deleteSymbol())
            .addHover(AliasEditorMessages.deleteHover(displayNumber))
            .addCommand(AliasEditorMessages.commandRoot() + " " + token + " confirmdelete");
         line
            .addText(AliasEditorMessages.listNumber(displayNumber))
            .addText(AliasEditorMessages.aliasListLine(alias.name()))
            .addHover(lore)
            .addCommand(AliasEditorMessages.commandRoot() + " " + token + " commands");
         line.show(player);
      }

      ClickableRawMessage addLine = new ClickableRawMessage();
      addLine
         .addText(" " + AliasEditorMessages.addSymbol() + " ")
         .addHover(AliasEditorMessages.addHover())
         .addCommand(AliasEditorMessages.commandRoot() + " add");
      addLine.addText(AliasEditorMessages.listNumber(pageInfo.getTotalEntries() + 1));
      addLine.show(player);

      pageInfo.showPagination(player);
   }

   static void openCommands(Player player, CustomAlias alias) {
      List<String> commands = new ArrayList<>(alias.editableCommands());
      printCommandHeader(player, alias);

      for (int index = 0; index < commands.size(); index++) {
         printCommandLine(player, alias, index, commands.get(index));
      }

      ClickableRawMessage addLine = new ClickableRawMessage();
         addLine
            .addText(" " + AliasEditorMessages.addSymbol() + " ")
            .addHover(AliasEditorMessages.addHover())
            .addCommand(AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " add");
         addLine.addText(AliasEditorMessages.listNumber(commands.size() + 1));
         addLine.show(player);
   }

   static void openCustomTab(Player player, CustomAlias alias) {
      player.sendMessage(AliasEditorMessages.spliter("/" + alias.name()));
      player.sendMessage(AliasEditorMessages.tabCompletesHeader());

      List<String> tabs = new ArrayList<>(alias.tabCompletes());
      for (int index = 0; index < tabs.size(); index++) {
         printTabLine(player, alias, tabs, index);
      }

      ClickableRawMessage addLine = new ClickableRawMessage();
      addLine
         .addText(" " + AliasEditorMessages.addSymbol() + " ")
         .addHover(AliasEditorMessages.addHover())
         .addCommand(AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " customtab add");
      addLine.addText(AliasEditorMessages.listNumber(tabs.size() + 1));
      addLine.show(player);

      ClickableRawMessage back = new ClickableRawMessage();
      back
         .addText(AliasEditorMessages.spliter(AliasEditorMessages.changeCommands()))
         .addCommand(AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " commands");
      back.show(player);
   }

   static void promptNewAlias(Player player) {
      if (chatInput == null) {
         return;
      }
      if (!chatInput.begin(player, AliasEditorMessages.commandRoot() + " add ", message -> {
         Bukkit.dispatchCommand(player, "aliaseditor add " + message);
      })) {
         return;
      }
      ClickableRawMessage message = new ClickableRawMessage();
      message.addText(AliasEditorMessages.newAliasInfo());
      message.show(player);
   }

   static void promptAddCommand(Player player, CustomAlias alias) {
      String token = AliasEditorMessages.aliasCommandToken(alias.name());
      if (chatInput == null) {
         return;
      }
      if (!chatInput.begin(player, AliasEditorMessages.commandRoot() + " " + token + " add ", message -> {
         Bukkit.dispatchCommand(player, "aliaseditor " + token + " add " + message);
      })) {
         return;
      }
      ClickableRawMessage message = new ClickableRawMessage();
      message
         .addText(AliasEditorMessages.addInfo())
         .addHover(AliasEditorMessages.addInformationHover());
      message.show(player);
   }

   static void promptEditCommand(Player player, CustomAlias alias, int index, String current) {
      ClickableRawMessage message = new ClickableRawMessage();
      message
         .addText(AliasEditorMessages.editInfo())
         .addHover(AliasEditorMessages.clickToPaste())
         .addSuggestion(current);
      message.show(player);

      if (chatInput != null) {
         String token = AliasEditorMessages.aliasCommandToken(alias.name());
         if (!chatInput.begin(player, AliasEditorMessages.commandRoot() + " " + token + " setline " + index + " ", typed -> {
            if ("remove".equalsIgnoreCase(typed)) {
               Bukkit.dispatchCommand(player, "aliaseditor " + token + " removeline " + index);
               return;
            }
            Bukkit.dispatchCommand(player, "aliaseditor " + token + " setline " + index + " " + typed);
         })) {
            return;
         }
      }
   }

   static void confirmDeleteAlias(Player player, CustomAlias alias) {
      ClickableRawMessage message = new ClickableRawMessage();
      message
         .addText(AliasEditorMessages.clickToConfirmDelete(alias.name()))
         .addHover(AliasEditorMessages.click())
         .addCommand(AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " remove");
      message.show(player);
   }

   static void confirmDeleteLine(Player player, CustomAlias alias, int index) {
      ClickableRawMessage message = new ClickableRawMessage();
      message
         .addText(AliasEditorMessages.clickToConfirmDelete(String.valueOf(index + 1)))
         .addHover(AliasEditorMessages.click())
         .addCommand(AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " removeline " + index);
      message.show(player);
   }

   static void confirmDeleteTabLine(Player player, CustomAlias alias, int index) {
      ClickableRawMessage message = new ClickableRawMessage();
      message
         .addText(AliasEditorMessages.clickToConfirmDelete(String.valueOf(index + 1)))
         .addHover(AliasEditorMessages.click())
         .addCommand(AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " customtab removeline " + index);
      message.show(player);
   }

   private static void printCommandHeader(Player player, CustomAlias alias) {
      ClickableRawMessage header = new ClickableRawMessage();
      header.addText(AliasEditorMessages.spliter("/" + alias.name()) + "\n");

      appendToggle(header, alias.requiresPerm(), AliasEditorMessages.permRequirements(),
         alias.requiresPerm() ? AliasEditorMessages.changeHover() + "\n" + AliasEditorMessages.permReqExplanation(alias.name()) : AliasEditorMessages.changeHover(),
         AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " toggle perm");

      appendToggle(header, alias.tabComplete(), AliasEditorMessages.tabCompleteLabel(),
         alias.tabComplete() ? AliasEditorMessages.changeHover() + "\n" + AliasEditorMessages.tabCompleteExplanation() : AliasEditorMessages.changeHover(),
         AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " toggle tab");

      header
         .addText(AliasEditorMessages.enabledColor(!alias.tabCompletes().isEmpty()) + AliasEditorMessages.customTabLabel())
         .addHover(alias.tabCompletes().isEmpty() ? null : alias.tabCompletes())
         .addCommand(AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " customtab");

      header
         .addText(AliasEditorMessages.fileLabel())
         .addHover(AliasEditorMessages.fileExplanation());

      appendToggle(header, alias.addTab(), AliasEditorMessages.addTabLabel(alias.addTab()),
         AliasEditorMessages.addTabExplanation(),
         AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " toggle addtab");

      appendToggle(header, alias.exact(), AliasEditorMessages.exactLabel(),
         AliasEditorMessages.exactExplanation(),
         AliasEditorMessages.commandRoot() + " " + AliasEditorMessages.aliasCommandToken(alias.name()) + " toggle exact");

      header.addText("\n" + AliasEditorMessages.spliter(AliasEditorMessages.changeCommands()));
      header.show(player);
   }

   private static void appendToggle(ClickableRawMessage message, boolean enabled, String label, String hover, String command) {
      message
         .addText(AliasEditorMessages.enabledColor(enabled) + label)
         .addHover(hover)
         .addCommand(command);
   }

   private static void printCommandLine(Player player, CustomAlias alias, int index, String command) {
      String token = AliasEditorMessages.aliasCommandToken(alias.name());
      String text = shorten(command);

      ClickableRawMessage line = new ClickableRawMessage();
      line
         .addText(AliasEditorMessages.deleteSymbol() + " ")
         .addHover(AliasEditorMessages.deleteHover(index + 1))
         .addCommand(AliasEditorMessages.commandRoot() + " " + token + " deleteline " + index);
      line.addText(AliasEditorMessages.listNumber(index + 1));
      line
         .addText(AliasEditorMessages.upSymbol())
         .addHover(AliasEditorMessages.upHover())
         .addCommand(AliasEditorMessages.commandRoot() + " " + token + " moveup " + index);
      line
         .addText(AliasEditorMessages.downSymbol() + " ")
         .addHover(AliasEditorMessages.downHover())
         .addCommand(AliasEditorMessages.commandRoot() + " " + token + " movedown " + index);
      line
         .addText(AliasEditorMessages.commandLine(text))
         .addHover(AliasEditorMessages.editInfo())
         .addCommand(AliasEditorMessages.commandRoot() + " " + token + " editline " + index);
      line.show(player);
   }

   private static void printTabLine(Player player, CustomAlias alias, List<String> tabs, int index) {
      String token = AliasEditorMessages.aliasCommandToken(alias.name());
      ClickableRawMessage line = new ClickableRawMessage();
      line
         .addText(AliasEditorMessages.deleteSymbol() + " ")
         .addHover(AliasEditorMessages.deleteHover(index + 1))
         .addCommand(AliasEditorMessages.commandRoot() + " " + token + " customtab deleteline " + index);
      line.addText(AliasEditorMessages.listNumber(index + 1));
      line
         .addText(AliasEditorMessages.commandLine(tabs.get(index)))
         .addHover(AliasEditorMessages.clickToPaste())
         .addSuggestion(tabs.get(index));
      line.show(player);
   }

   private static String buildAliasHover(CustomAlias alias) {
      List<String> commands = alias.editableCommands();
      if (commands.isEmpty()) {
         return LegacyColors.color("&7No commands configured");
      }
      StringBuilder builder = new StringBuilder();
      for (String command : commands) {
         if (!builder.isEmpty()) {
            builder.append('\n');
         }
         builder.append(LegacyColors.color("&7/")).append(LegacyColors.color("&f")).append(command);
      }
      return builder.toString();
   }

   private static String shorten(String value) {
      if (value == null) {
         return "";
      }
      String flattened = value.replace('\n', ' ').trim();
      if (flattened.length() <= SHORTEN_LINES) {
         return flattened;
      }
      return flattened.substring(0, SHORTEN_LINES) + "...";
   }

   static CustomAlias resolveAlias(String encodedName) {
      AliasManager manager = AliasManager.getInstance();
      if (manager == null) {
         return null;
      }
      String decoded = AliasEditorMessages.decodeAlias(encodedName);
      CustomAlias alias = manager.getAlias(decoded);
      if (alias != null) {
         return alias;
      }
      return manager.getAlias(encodedName);
   }
}
