package gg.drak.opendonut.alias;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Locale;

final class AliasEditorMessages {
   private AliasEditorMessages() {
   }

   static String cmi(String template, Object... pairs) {
      String result = template;
      for (int i = 0; i + 1 < pairs.length; i += 2) {
         String key = String.valueOf(pairs[i]);
         String value = String.valueOf(pairs[i + 1]);
         result = result.replace("[" + key + "]", value);
      }
      result = result
         .replace("{gcp}", "&7")
         .replace("{gcs}", "&6")
         .replace("{gcu}", "&a")
         .replace("{gcd}", "&c")
         .replace("{gcw}", "&c")
         .replace("{gcn}", "&8");
      return LegacyColors.color(result);
   }

   static String spliter(String value) {
      return cmi("&7------------------ &6[value] &7------------------", "value", value);
   }

   static String listNumber(int number) {
      String formatted = number < 10 ? "&80" + number : String.valueOf(number);
      return cmi("&6[number]. ", "number", formatted);
   }

   static String aliasListLine(String aliasName) {
      return cmi("&6[alias]", "alias", aliasName);
   }

   static String enabledColor(boolean enabled) {
      return enabled ? cmi("{gcu}") : cmi("{gcd}");
   }

   static String permRequirements() {
      return " Permission";
   }

   static String permReqExplanation(String alias) {
      return cmi("&7Will require &6donutalias.use.[alias] &7to use it", "alias", alias);
   }

   static String tabCompleteLabel() {
      return " TabComplete";
   }

   static String tabCompleteExplanation() {
      return cmi("&7When disabled tabcomplete will not work");
   }

   static String customTabLabel() {
      return " CustomTab";
   }

   static String fileLabel() {
      return " &2FileName";
   }

   static String fileExplanation() {
      return cmi("&7Current destination: &edatabase");
   }

   static String addTabLabel(boolean enabled) {
      return " AddTab";
   }

   static String addTabExplanation() {
      return cmi("&6When enabled we will add defined tabs to existing ones");
   }

   static String exactLabel() {
      return " Exact";
   }

   static String exactExplanation() {
      return cmi("&6When enabled we will only use this alias when exact command is provided");
   }

   static String tabCompletesHeader() {
      return cmi("&2TabCompletes: ");
   }

   static String newAliasInfo() {
      return cmi("&eEnter new alias command name and press enter. Type &6cancel &eto cancel");
   }

   static String addInfo() {
      return cmi("&eEnter new command. Type &6cancel &eto cancel");
   }

   static String addInformationHover() {
      return cmi(
         "&eGlobal variables supported as of sender category \n"
            + "&edelay! 5 &6to include delay in commands \n"
            + "&e$1 &6will take provided variable by new command and will place in that place \n"
            + "&e$1- &6takes all variables from this point and inserts into original commands \n"
            + "&e? &6makes it valid when using any last variable. For Help page usage\n"
            + "&efromConsole! will perform command from console"
      );
   }

   static String editInfo() {
      return cmi("&eClick to paste old text. Type &6cancel &eto cancel action. Type &6remove &eto remove line");
   }

   static String changeHover() {
      return cmi("&7Click to change");
   }

   static String changeCommands() {
      return cmi("&7Commands");
   }

   static String deleteSymbol() {
      return cmi(" &c[X]");
   }

   static String deleteHover(int line) {
      return cmi("&cDelete &6[text]", "text", String.valueOf(line));
   }

   static String upSymbol() {
      return cmi("&7⇑");
   }

   static String upHover() {
      return cmi("&7Up");
   }

   static String downSymbol() {
      return cmi("&7⇓");
   }

   static String downHover() {
      return cmi("&7Down");
   }

   static String addSymbol() {
      return cmi("&a[+]");
   }

   static String addHover() {
      return cmi("&aAdd new");
   }

   static String clickToConfirmDelete(String name) {
      return cmi("&eClick to confirm removal of &6[name]", "name", name);
   }

   static String click() {
      return cmi("&eClick");
   }

   static String clickToPaste() {
      return cmi("&eClick to paste into chat");
   }

   static String commandLine(String command) {
      return cmi("&f[command]", "command", command);
   }

   static String prevPage(boolean enabled) {
      return enabled ? cmi("&8----<< &7Prev ") : cmi("&8----<< &7Prev ");
   }

   static String nextPage(boolean enabled) {
      return enabled ? cmi("&7 Next &8>>----") : cmi("&7 Next &8>>----");
   }

   static String pageCount(int current, int total) {
      return cmi("&8[current]&7/&8[total]", "current", current, "total", total);
   }

   static String pageCountHover(int entries) {
      return cmi("&6[totalEntries] entries", "totalEntries", entries);
   }

   static String encodeAlias(String aliasName) {
      return aliasName.replace(" ", "__");
   }

   static String decodeAlias(String encoded) {
      return encoded.replace("__", " ");
   }

   static String commandRoot() {
      return "/aliaseditor";
   }

   static String aliasCommandToken(String aliasName) {
      return encodeAlias(aliasName).toLowerCase(Locale.ROOT);
   }
}
