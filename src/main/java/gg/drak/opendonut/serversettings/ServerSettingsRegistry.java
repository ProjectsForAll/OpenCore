package gg.drak.opendonut.serversettings;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;

public final class ServerSettingsRegistry {
   private static final List<ServerSetting> SETTINGS = List.of(
      // Features
      setting("features.shop-enabled", "Shop", "Enable the shop system.", Material.CHEST, ServerSetting.Category.FEATURES, true),
      setting("features.sell-enabled", "Sell", "Enable /sell and sell tools.", Material.EMERALD, ServerSetting.Category.FEATURES, true),
      setting("features.shards-enabled", "Shards", "Enable shards economy features.", Material.AMETHYST_SHARD, ServerSetting.Category.FEATURES, true),
      setting("features.shardshop-direct", "Shard Shop Direct", "Allow direct shard shop access.", Material.ENDER_CHEST, ServerSetting.Category.FEATURES, true),
      setting("features.tpa-enabled", "TPA", "Enable teleport ask commands.", Material.ENDER_PEARL, ServerSetting.Category.FEATURES, true),
      setting("features.homes-enabled", "Homes", "Enable homes commands.", Material.RED_BED, ServerSetting.Category.FEATURES, true),
      setting("features.teams-enabled", "Teams", "Enable teams system.", Material.WHITE_BANNER, ServerSetting.Category.FEATURES, true),
      setting("features.bounty-enabled", "Bounty", "Enable bounties.", Material.SKELETON_SKULL, ServerSetting.Category.FEATURES, true),
      setting("features.auction-enabled", "Auction", "Enable auction house.", Material.GOLD_BLOCK, ServerSetting.Category.FEATURES, true),
      setting("features.worth-enabled", "Worth", "Enable worth lore / /worth.", Material.GOLD_NUGGET, ServerSetting.Category.FEATURES, true),
      setting("features.rtp-enabled", "RTP", "Enable random teleport.", Material.COMPASS, ServerSetting.Category.FEATURES, true),
      setting("features.rtp-overworld-enabled", "RTP Overworld", "Allow /rtp to the overworld.", Material.GRASS_BLOCK, ServerSetting.Category.FEATURES, true),
      setting("features.rtp-nether-enabled", "RTP Nether", "Allow /rtp to the nether.", Material.NETHERRACK, ServerSetting.Category.FEATURES, true),
      setting("features.rtp-end-enabled", "RTP End", "Allow /rtp to the end.", Material.END_STONE, ServerSetting.Category.FEATURES, true),
      setting("features.stats-enabled", "Stats", "Enable /stats.", Material.PAPER, ServerSetting.Category.FEATURES, true),
      setting("features.leaderboards-enabled", "Leaderboards", "Enable leaderboard GUIs.", Material.OAK_SIGN, ServerSetting.Category.FEATURES, true),
      setting("features.leaderboard-ranks-enabled", "Leaderboard Ranks", "Assign LuckPerms ranks from boards.", Material.NAME_TAG, ServerSetting.Category.FEATURES, true),
      setting("features.orders-enabled", "Orders", "Enable player orders.", Material.WRITABLE_BOOK, ServerSetting.Category.FEATURES, true),
      setting("features.crates-enabled", "Crates", "Enable crates.", Material.CHEST_MINECART, ServerSetting.Category.FEATURES, true),
      setting("features.afk-zones-enabled", "AFK Zones", "Enable AFK zones.", Material.CAMPFIRE, ServerSetting.Category.FEATURES, true),
      setting("features.afk-enabled", "AFK Status", "Enable /afk toggle and idle AFK tracking.", Material.RED_BED, ServerSetting.Category.FEATURES, true),
      setting("features.profile-enabled", "Profile", "Enable player profiles.", Material.PLAYER_HEAD, ServerSetting.Category.FEATURES, true),
      setting("features.duels-enabled", "Duels", "Enable duels.", Material.IRON_SWORD, ServerSetting.Category.FEATURES, true),
      setting("features.rtp-zone-enabled", "RTP Zone", "Enable RTP zone logic.", Material.MAP, ServerSetting.Category.FEATURES, true),
      setting("features.enderchest-enabled", "Ender Chest Expand", "Expand ender chests to 54 slots.", Material.ENDER_CHEST, ServerSetting.Category.FEATURES, false),
      setting("features.workbenches-enabled", "Workbenches", "Enable virtual workbench commands.", Material.CRAFTING_TABLE, ServerSetting.Category.FEATURES, true),
      setting("features.respawn-kit-enabled", "Respawn Kit", "Give chainmail kit on respawn.", Material.CHAINMAIL_CHESTPLATE, ServerSetting.Category.FEATURES, true),
      setting("features.claims-enabled", "Claims", "Enable team claims.", Material.GOLDEN_AXE, ServerSetting.Category.FEATURES, true),
      setting("features.progression-enabled", "Progression", "Enable cosmetic progression.", Material.NETHER_STAR, ServerSetting.Category.FEATURES, true),
      setting("features.collections-enabled", "Collections", "Enable collections menus.", Material.WHEAT, ServerSetting.Category.FEATURES, true),
      setting("features.recipes-enabled", "Recipes", "Enable /recipes browser.", Material.KNOWLEDGE_BOOK, ServerSetting.Category.FEATURES, true),
      setting("features.karma-enabled", "Karma", "Enable chat karma system.", Material.EXPERIENCE_BOTTLE, ServerSetting.Category.FEATURES, true),
      setting("features.pacifism-enabled", "Pacifism", "Enable /tpvp PVP toggle and pacifist protections.", Material.SHIELD, ServerSetting.Category.FEATURES, true),

      // Progression
      setting(
         "progression.use-vanilla-stats",
         "Use Vanilla Stats",
         "Read progression counters from Minecraft statistics (not saved).",
         Material.CLOCK,
         ServerSetting.Category.PROGRESSION,
         false
      ),

      // Collections
      setting(
         "collections.use-vanilla-stats",
         "Use Vanilla Stats",
         "Read collection amounts from Minecraft statistics (not saved).",
         Material.CLOCK,
         ServerSetting.Category.COLLECTIONS,
         false
      ),
      setting(
         "collections.track-block-break",
         "Track Block Break",
         "Count collection progress from block breaks.",
         Material.IRON_PICKAXE,
         ServerSetting.Category.COLLECTIONS,
         true
      ),
      setting(
         "collections.track-mob-kills",
         "Track Mob Drops",
         "Count collection progress from mob drops.",
         Material.BONE,
         ServerSetting.Category.COLLECTIONS,
         true
      ),
      setting(
         "collections.track-fishing",
         "Track Fishing",
         "Count collection progress from fishing catches.",
         Material.FISHING_ROD,
         ServerSetting.Category.COLLECTIONS,
         true
      ),

      // Worth
      setting(
         "worth.show-in-custom-guis",
         "Worth In Custom GUIs",
         "Inject worth lore into custom plugin GUIs.",
         Material.CHEST,
         ServerSetting.Category.WORTH,
         false
      ),
      setting(
         "worth.set-lore",
         "Set Worth Lore",
         "When off, only update items that already show a Worth line.",
         Material.NAME_TAG,
         ServerSetting.Category.WORTH,
         true
      ),
      setting(
         "worth.respect-metadata",
         "Respect Metadata",
         "Skip selling/worth for items with non-vanilla metadata.",
         Material.ANVIL,
         ServerSetting.Category.WORTH,
         true
      ),

      // Chat
      setting(
         "features.chat-hover-enabled",
         "Chat Hover",
         "Custom chat format with hover.",
         Material.BOOK,
         ServerSetting.Category.CHAT,
         true
      ),
      setting(
         "progression.chat-stars-enabled",
         "Chat Stars",
         "Show progression stars in chat formatting.",
         Material.GLOWSTONE_DUST,
         ServerSetting.Category.CHAT,
         true
      ),

      // Misc
      setting(
         "features.bat-phantom-membrane-drops",
         "Bat Membrane Drops",
         "Bats drop phantom membranes (1 base; Looting can increase).",
         Material.PHANTOM_MEMBRANE,
         ServerSetting.Category.MISC,
         false
      ),
      setting(
         "features.shop.use-real-max-stack-size",
         "Shop Real Max Stack",
         "Use real item max stack sizes in shop logic.",
         Material.CHEST,
         ServerSetting.Category.MISC,
         true
      )
   );

   private ServerSettingsRegistry() {
   }

   public static List<ServerSetting> all() {
      return SETTINGS;
   }

   public static List<ServerSetting> byCategory(ServerSetting.Category category) {
      List<ServerSetting> list = new ArrayList<>();
      for (ServerSetting setting : SETTINGS) {
         if (setting.category() == category) {
            list.add(setting);
         }
      }
      return list;
   }

   public static Map<ServerSetting.Category, Integer> counts() {
      EnumMap<ServerSetting.Category, Integer> map = new EnumMap<>(ServerSetting.Category.class);
      for (ServerSetting.Category category : ServerSetting.Category.values()) {
         map.put(category, 0);
      }
      for (ServerSetting setting : SETTINGS) {
         map.merge(setting.category(), 1, Integer::sum);
      }
      return map;
   }

   private static ServerSetting setting(
      String path, String name, String description, Material icon, ServerSetting.Category category, boolean defaultValue
   ) {
      return new ServerSetting(path, name, description, icon, category, defaultValue);
   }
}
