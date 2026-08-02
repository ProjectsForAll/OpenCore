package gg.drak.opendonut.collections;

import gg.drak.opendonut.alias.ClickableRawMessage;
import org.bukkit.entity.Player;

public final class CollectionsNotifier {
   private CollectionsNotifier() {
   }

   public static void notifyTierCompleted(Player player, CollectionDefinition definition, int level) {
      if (player == null || definition == null || level < 1) {
         return;
      }
      CollectionsService service = CollectionsService.getInstance();
      if (service == null || !service.getConfig().tierRewardsEnabled()) {
         return;
      }
      if (service.isClaimed(player.getUniqueId(), definition.id(), level)) {
         return;
      }

      long karma = service.getConfig().karmaForLevel(level);
      new ClickableRawMessage()
         .addText(
            "#38C1FCYou completed Level #FFFFFF" + level
               + " #38C1FCof #FFED6A" + definition.displayName()
               + "#38C1FC. "
         )
         .addText("#00FC88&l[CLICK HERE TO CLAIM]")
         .addCommand("/collections open " + definition.id())
         .addHover(
            "#FFFFFFOpen #FFED6A" + definition.displayName()
               + "\n#AAAAAAClaim #00FC88" + karma + " karma #AAAAAAfor Level " + level
         )
         .show(player);
   }

   public static void notifyUnclaimedRewards(Player player) {
      if (player == null) {
         return;
      }
      CollectionsService service = CollectionsService.getInstance();
      if (service == null || !service.getConfig().tierRewardsEnabled()) {
         return;
      }

      int waiting = service.countUnclaimedRewards(player.getUniqueId());
      if (waiting <= 0) {
         return;
      }

      UnclaimedReward first = service.findFirstUnclaimed(player.getUniqueId());
      String command = first == null
         ? "/collections"
         : "/collections open " + first.collectionId();

      new ClickableRawMessage()
         .addText(
            "#FFED6AYou still have #FFFFFF" + waiting
               + " #FFED6Areward" + (waiting == 1 ? "" : "s")
               + " for collections waiting! "
         )
         .addText("#00FC88&l[CLICK HERE TO CLAIM]")
         .addCommand(command)
         .addHover("#FFFFFFOpen collections to claim your karma rewards")
         .show(player);
   }

   public record UnclaimedReward(String collectionId, int level) {
   }
}
