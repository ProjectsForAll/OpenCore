package gg.drak.opendonut.leaderboards.gui;

import org.bukkit.Material;

/** Boards shown from {@code /leaderboards}. */
public enum ServerLeaderboardType {
   MONEY(Material.EMERALD, "#00FC88&lRichest Players", "balance", "Money"),
   DEATHS(Material.SKELETON_SKULL, "#AAAAAA&lDeaths", "deaths", "Deaths"),
   PLAYTIME(Material.CLOCK, "#FFE600&lPlaytime", "playtime", "Playtime"),
   BLOCKS_BROKEN(Material.STONE, "#FFFFFF&lBlocks Broken", "blocks", "Blocks Broken"),
   BLOCKS_PLACED(Material.COBBLESTONE, "#FFFFFF&lBlocks Placed", "blocks", "Blocks Placed"),
   MOB_KILLS(Material.ZOMBIE_HEAD, "#FF5555&lMob Kills", "kills", "Mob Kills");

   private final Material icon;
   private final String titleRaw;
   private final String scoreNoun;
   private final String displayName;

   ServerLeaderboardType(Material icon, String titleRaw, String scoreNoun, String displayName) {
      this.icon = icon;
      this.titleRaw = titleRaw;
      this.scoreNoun = scoreNoun;
      this.displayName = displayName;
   }

   public Material icon() {
      return this.icon;
   }

   public String titleRaw() {
      return this.titleRaw;
   }

   public String scoreNoun() {
      return this.scoreNoun;
   }

   public String displayName() {
      return this.displayName;
   }

   public String cacheKey() {
      return "server:" + this.name().toLowerCase();
   }
}
