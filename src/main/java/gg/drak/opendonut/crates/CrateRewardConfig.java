package gg.drak.opendonut.crates;

import gg.drak.opendonut.util.LegacyColors;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.potion.PotionType;
import gg.drak.opendonut.util.ChatText;

public class CrateRewardConfig {
   private static final Map<String, CrateRewardConfig> CACHE = new ConcurrentHashMap<>();

   private final String crateType;
   private final File file;
   private FileConfiguration config;

   public CrateRewardConfig(String var1) {
      this.crateType = var1.toLowerCase();
      File var2 = new File(gg.drak.opendonut.DonutSMPCore.getInstance().getDataFolder(), "rewards");
      if (!var2.exists()) {
         var2.mkdirs();
      }

      this.file = new File(var2, this.crateType + "craterewards.yml");
      this.config = YamlConfiguration.loadConfiguration(this.file);
      if (!this.file.exists()) {
         this.saveDefaultConfig();
         this.config = YamlConfiguration.loadConfiguration(this.file);
      }
   }

   public static CrateRewardConfig getOrCreate(String crateType) {
      return CACHE.computeIfAbsent(crateType.toLowerCase(), CrateRewardConfig::new);
   }

   public static void reloadAllConfigured() {
      for (String type : CrateTypeRegistry.getConfiguredTypes()) {
         getOrCreate(type).reload();
      }
   }

   public String getCrateType() {
      return this.crateType;
   }

   public File getFile() {
      return this.file;
   }

   public void reload() {
      this.config = YamlConfiguration.loadConfiguration(this.file);
   }

   public void saveSlot(int slot, Map<String, Object> values) {
      String path = "items." + slot;
      this.config.set(path, null);
      for (Map.Entry<String, Object> entry : values.entrySet()) {
         this.config.set(path + "." + entry.getKey(), entry.getValue());
      }
      this.save();
   }

   public void setCommand(int slot, String command) {
      if (command == null || command.isBlank()) {
         this.config.set("items." + slot + ".command", null);
      } else {
         this.config.set("items." + slot + ".command", command);
      }
      this.save();
   }

   public void clearSlot(int slot) {
      this.config.set("items." + slot, RewardItemSerializer.fillerMap(null));
      this.save();
   }

   public void save() {
      try {
         this.config.save(this.file);
      } catch (IOException exception) {
         Bukkit.getLogger().warning("[Crates] Failed to save " + this.file.getName() + ": " + exception.getMessage());
      }
   }

   private void saveDefaultConfig() {
      HashMap var1 = new HashMap();
      String var2 = this.file.getName().toLowerCase();
      switch (var2) {
         case "commoncraterewards.yml":
            this.createDefaultCommonConfig(var1);
            break;
         case "primecraterewards.yml":
            this.createDefaultPrimeConfig(var1);
            break;
         case "crimsoncraterewards.yml":
            this.createDefaultCrimsonConfig(var1);
            break;
         case "amethystcraterewards.yml":
            this.createDefaultAmethystConfig(var1);
            break;
         case "goldcraterewards.yml":
            this.createDefaultGoldConfig(var1);
            break;
         default:
            this.createGenericDefaultConfig(var1);
            break;
      }

      this.config.options().copyDefaults(true);
      this.config.addDefaults(var1);

      try {
         this.config.save(this.file);
         gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().info("Generated default rewards file: " + this.file.getName());
      } catch (IOException var5) {
         var5.printStackTrace();
      }
   }

   private void createDefaultCommonConfig(Map<String, Object> var1) {
      var1.put(
         "items",
         new HashMap<String, Map<String, Object>>() {
            {
               for (int var2 = 0; var2 <= 26; var2++) {
                  String var3 = String.valueOf(var2);
                  if (var2 >= 10 && var2 <= 16) {
                     switch (var2) {
                        case 10:
                           this.put(
                              var3,
                              Map.of(
                                 "material",
                                 "DIAMOND_HELMET",
                                 "display-name",
                                 "&fDiamond Helmet",
                                 "enchants",
                                 List.of("AQUA_AFFINITY:1", "PROTECTION:1", "RESPIRATION:2"),
                                 "flags",
                                 List.of("HIDE_ENCHANTS")
                              )
                           );
                           break;
                        case 11:
                           this.put(
                              var3,
                              Map.of(
                                 "material",
                                 "DIAMOND_CHESTPLATE",
                                 "display-name",
                                 "&fDiamond Chestplate",
                                 "enchants",
                                 List.of("PROTECTION:1"),
                                 "flags",
                                 List.of("HIDE_ENCHANTS")
                              )
                           );
                           break;
                        case 12:
                           this.put(
                              var3,
                              Map.of(
                                 "material",
                                 "DIAMOND_LEGGINGS",
                                 "display-name",
                                 "&fDiamond Leggings",
                                 "enchants",
                                 List.of("PROTECTION:1", "SWIFT_SNEAK:2"),
                                 "flags",
                                 List.of("HIDE_ENCHANTS")
                              )
                           );
                           break;
                        case 13:
                           this.put(
                              var3,
                              Map.of(
                                 "material",
                                 "DIAMOND_BOOTS",
                                 "display-name",
                                 "&fDiamond Boots",
                                 "enchants",
                                 List.of("FEATHER_FALLING:4", "DEPTH_STRIDER:2", "PROTECTION:1"),
                                 "flags",
                                 List.of("HIDE_ENCHANTS")
                              )
                           );
                           break;
                        case 14:
                           this.put(
                              var3,
                              Map.of(
                                 "material",
                                 "DIAMOND_SWORD",
                                 "display-name",
                                 "&fDiamond Sword",
                                 "enchants",
                                 List.of("SHARPNESS:1", "LOOTING:2"),
                                 "flags",
                                 List.of("HIDE_ENCHANTS")
                              )
                           );
                           break;
                        case 15:
                           this.put(
                              var3,
                              Map.of(
                                 "material",
                                 "DIAMOND_PICKAXE",
                                 "display-name",
                                 "&fDiamond Pickaxe",
                                 "enchants",
                                 List.of("EFFICIENCY:2", "FORTUNE:1"),
                                 "flags",
                                 List.of("HIDE_ENCHANTS")
                              )
                           );
                           break;
                        case 16:
                           this.put(
                              var3,
                              Map.of(
                                 "material",
                                 "DIAMOND_SHOVEL",
                                 "display-name",
                                 "&fDiamond Shovel",
                                 "enchants",
                                 List.of("EFFICIENCY:3"),
                                 "flags",
                                 List.of("HIDE_ENCHANTS")
                              )
                           );
                     }
                  } else {
                     this.put(
                        var3,
                        Map.of(
                           "material",
                           "GRAY_STAINED_GLASS_PANE",
                           "display-name",
                           " ",
                           "lore",
                           List.of("#AAAAAAWith a ᴋᴇʏᴀʟʟ ᴋᴇʏ you can choose", "#AAAAAAwhich of the 7 you want.")
                        )
                     );
                  }
               }
            }
         }
      );
   }

   public ItemStack getItem(int var1) {
      String var2 = "items." + var1;
      if (!this.config.contains(var2)) {
         return null;
      } else {
         String var3 = this.config.getString(var2 + ".material");
         if (var3 == null) {
            return null;
         } else {
            Material var4 = Material.matchMaterial(var3);
            if (var4 == null) {
               return null;
            } else {
               ItemStack var5 = new ItemStack(var4);
               ItemMeta var6 = var5.getItemMeta();
               if (var6 == null) {
                  return var5;
               } else {
                  String var7 = this.config.getString(var2 + ".display-name");
                  if (var7 != null) {
                     var6.setDisplayName(LegacyColors.color(var7));
                  }

                  List<String> var8 = this.config.getStringList(var2 + ".lore");
                  if (!var8.isEmpty()) {
                     var6.setLore(
                        var8.stream()
                           .filter(line -> {
                              String plain = ChatColor.stripColor(line);
                              return plain == null || !plain.toLowerCase().contains("filler slot");
                           })
                           .map(ChatText::color)
                           .toList()
                     );
                  }

                  for (String var11 : this.config.getStringList(var2 + ".enchants")) {
                     String[] var12 = var11.split(":");
                     if (var12.length == 2) {
                        Enchantment var13 = Enchantment.getByName(var12[0].toUpperCase());
                        if (var13 != null) {
                           try {
                              int var14 = Integer.parseInt(var12[1]);
                              var6.addEnchant(var13, var14, true);
                           } catch (NumberFormatException var19) {
                           }
                        }
                     }
                  }

                  for (String var23 : this.config.getStringList(var2 + ".flags")) {
                     try {
                        var6.addItemFlags(new ItemFlag[]{ItemFlag.valueOf(var23)});
                     } catch (IllegalArgumentException var18) {
                     }
                  }

                  boolean var22 = this.config.getBoolean(var2 + ".apply-trim", false);
                  String var24 = this.config.getString(var2 + ".trim-pattern");
                  String var25 = this.config.getString(var2 + ".trim-material");
                  if (var24 != null || var25 != null || var22) {
                     this.applyConfiguredTrim(var6, var24, var25);
                  }

                  String var26 = this.config.getString(var2 + ".potion-type");
                  if (var26 != null && var6 instanceof PotionMeta var15) {
                     try {
                        var15.setBasePotionType(PotionType.valueOf(var26.toUpperCase()));
                     } catch (IllegalArgumentException var17) {
                     }
                  }

                  var5.setItemMeta(var6);
                  return var5;
               }
            }
         }
      }
   }

   public String getCommand(int var1) {
      String var2 = "items." + var1 + ".command";
      return this.config.getString(var2);
   }

   private void applyConfiguredTrim(ItemMeta var1, String var2, String var3) {
      if (var1 instanceof ArmorMeta var4) {
         TrimPattern var5 = resolveTrimPattern(var2 != null ? var2 : "snout");
         if (var5 == null) {
            Bukkit.getLogger().warning("[Crates] Unknown trim pattern: " + var2 + ", falling back to SNOUT");
            var5 = TrimPattern.SNOUT;
         }

         TrimMaterial var6 = resolveTrimMaterial(var3 != null ? var3 : "redstone");
         if (var6 == null) {
            Bukkit.getLogger().warning("[Crates] Unknown trim material: " + var3 + ", falling back to REDSTONE");
            var6 = TrimMaterial.REDSTONE;
         }

         var4.setTrim(new ArmorTrim(var6, var5));
      }
   }

   private static TrimPattern resolveTrimPattern(String var0) {
      if (var0 != null && !var0.isEmpty()) {
         try {
            return (TrimPattern)Registry.TRIM_PATTERN.get(NamespacedKey.minecraft(var0.toLowerCase().trim()));
         } catch (Exception var5) {
            try {
               for (TrimPattern var3 : Registry.TRIM_PATTERN) {
                  if (var3.getKey().getKey().equalsIgnoreCase(var0.trim())) {
                     return var3;
                  }
               }
            } catch (Exception var4) {
            }

            return null;
         }
      } else {
         return null;
      }
   }

   private static TrimMaterial resolveTrimMaterial(String var0) {
      if (var0 != null && !var0.isEmpty()) {
         try {
            return (TrimMaterial)Registry.TRIM_MATERIAL.get(NamespacedKey.minecraft(var0.toLowerCase().trim()));
         } catch (Exception var5) {
            try {
               for (TrimMaterial var3 : Registry.TRIM_MATERIAL) {
                  if (var3.getKey().getKey().equalsIgnoreCase(var0.trim())) {
                     return var3;
                  }
               }
            } catch (Exception var4) {
            }

            return null;
         }
      } else {
         return null;
      }
   }

   private void createDefaultPrimeConfig(Map<String, Object> var1) {
      HashMap var2 = new HashMap();

      for (int var3 = 10; var3 <= 16; var3++) {
         String var4 = String.valueOf(var3);
         switch (var3) {
            case 10:
               var2.put(
                  var4,
                  Map.of(
                     "material",
                     "NETHERITE_HELMET",
                     "display-name",
                     "&9Prime Netherite Helmet",
                     "enchants",
                     List.<String>of("AQUA_AFFINITY:1", "PROTECTION:4", "RESPIRATION:3", "UNBREAKING:3", "MENDING:1")
                  )
               );
               break;
            case 11:
               var2.put(
                  var4,
                  Map.of(
                     "material",
                     "NETHERITE_CHESTPLATE",
                     "display-name",
                     "&9Prime Netherite Chestplate",
                     "enchants",
                     List.<String>of("PROTECTION:4", "UNBREAKING:3", "MENDING:1")
                  )
               );
               break;
            case 12:
               var2.put(
                  var4,
                  Map.of(
                     "material",
                     "NETHERITE_LEGGINGS",
                     "display-name",
                     "&9Prime Netherite Leggings",
                     "enchants",
                     List.<String>of("SWIFT_SNEAK:3", "BLAST_PROTECTION:4", "UNBREAKING:3", "MENDING:1")
                  )
               );
               break;
            case 13:
               var2.put(
                  var4,
                  Map.of(
                     "material",
                     "NETHERITE_BOOTS",
                     "display-name",
                     "&9Prime Netherite Boots",
                     "enchants",
                     List.<String>of("DEPTH_STRIDER:3", "FEATHER_FALLING:4", "PROTECTION:4", "SOUL_SPEED:3", "UNBREAKING:3", "MENDING:1")
                  )
               );
               break;
            case 14:
               var2.put(
                  var4,
                  Map.of(
                     "material",
                     "NETHERITE_SWORD",
                     "display-name",
                     "&9Prime Netherite Sword",
                     "enchants",
                     List.<String>of("LOOTING:3", "KNOCKBACK:1", "SHARPNESS:5", "SWEEPING_EDGE:3", "UNBREAKING:3", "MENDING:1")
                  )
               );
               break;
            case 15:
               var2.put(
                  var4,
                  Map.of(
                     "material",
                     "CROSSBOW",
                     "display-name",
                     "&9Prime Crossbow",
                     "enchants",
                     List.<String>of("MULTISHOT:1", "QUICK_CHARGE:3", "UNBREAKING:3", "MENDING:1")
                  )
               );
               break;
            case 16:
               var2.put(
                  var4, Map.of("material", "TRIDENT", "display-name", "&9Prime Trident", "enchants", List.<String>of("RIPTIDE:3", "UNBREAKING:3", "MENDING:1"))
               );
         }
      }

      var1.put("items", var2);
   }

   private void createDefaultCrimsonConfig(Map<String, Object> var1) {
      HashMap var2 = new HashMap();

      for (int var3 = 10; var3 <= 16; var3++) {
         String var4 = String.valueOf(var3);
         switch (var3) {
            case 10:
               var2.put(
                  var4,
                  Map.ofEntries(
                     Map.entry("material", "NETHERITE_HELMET"),
                     Map.entry("display-name", "&cCrimson Netherite Helmet"),
                     Map.entry("enchants", List.of("AQUA_AFFINITY:1", "PROTECTION:4", "RESPIRATION:3", "THORNS:3", "UNBREAKING:3", "MENDING:1")),
                     Map.entry("trim-pattern", "snout"),
                     Map.entry("trim-material", "redstone")
                  )
               );
               break;
            case 11:
               var2.put(
                  var4,
                  Map.ofEntries(
                     Map.entry("material", "NETHERITE_CHESTPLATE"),
                     Map.entry("display-name", "&cCrimson Netherite Chestplate"),
                     Map.entry("enchants", List.of("PROTECTION:4", "THORNS:3", "UNBREAKING:3", "MENDING:1")),
                     Map.entry("trim-pattern", "snout"),
                     Map.entry("trim-material", "redstone")
                  )
               );
               break;
            case 12:
               var2.put(
                  var4,
                  Map.ofEntries(
                     Map.entry("material", "NETHERITE_LEGGINGS"),
                     Map.entry("display-name", "&cCrimson Netherite Leggings"),
                     Map.entry("enchants", List.of("SWIFT_SNEAK:3", "PROTECTION:4", "THORNS:3", "UNBREAKING:3", "MENDING:1")),
                     Map.entry("trim-pattern", "snout"),
                     Map.entry("trim-material", "redstone")
                  )
               );
               break;
            case 13:
               var2.put(
                  var4,
                  Map.ofEntries(
                     Map.entry("material", "NETHERITE_BOOTS"),
                     Map.entry("display-name", "&cCrimson Netherite Boots"),
                     Map.entry(
                        "enchants", List.of("DEPTH_STRIDER:3", "FEATHER_FALLING:4", "PROTECTION:4", "SOUL_SPEED:3", "THORNS:3", "UNBREAKING:3", "MENDING:1")
                     ),
                     Map.entry("trim-pattern", "snout"),
                     Map.entry("trim-material", "redstone")
                  )
               );
               break;
            case 14:
               var2.put(
                  var4,
                  Map.of(
                     "material",
                     "NETHERITE_SWORD",
                     "display-name",
                     "&cCrimson Netherite Sword",
                     "enchants",
                     List.<String>of("KNOCKBACK:2", "FIRE_ASPECT:2", "SHARPNESS:5", "SWEEPING_EDGE:3", "LOOTING:3", "UNBREAKING:3", "MENDING:1")
                  )
               );
               break;
            case 15:
               var2.put(
                  var4,
                  Map.of(
                     "material",
                     "NETHERITE_AXE",
                     "display-name",
                     "&cCrimson Netherite Axe",
                     "enchants",
                     List.<String>of("EFFICIENCY:5", "SILK_TOUCH:1", "SHARPNESS:5", "UNBREAKING:3", "MENDING:1")
                  )
               );
               break;
            case 16:
               var2.put(
                  var4,
                  Map.of(
                     "material",
                     "NETHERITE_PICKAXE",
                     "display-name",
                     "&cCrimson Netherite Pickaxe",
                     "enchants",
                     List.<String>of("EFFICIENCY:5", "SILK_TOUCH:1", "UNBREAKING:3", "MENDING:1")
                  )
               );
         }
      }

      var1.put("items", var2);
   }

   private void createDefaultAmethystConfig(Map<String, Object> var1) {
      HashMap var2 = new HashMap();

      for (int var3 = 0; var3 <= 26; var3++) {
         String var4 = String.valueOf(var3);
         if (var3 >= 10 && var3 <= 15) {
            switch (var3) {
               case 10:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "NETHERITE_AXE"),
                        Map.entry("display-name", "#A503FCᴀᴍᴇᴛʜʏsᴛ ᴀxᴇ"),
                        Map.entry("lore", List.of("#AAAAAABreaks Trees Instantly", "#555555Self Destruct:", "#5555552d 23h 59m")),
                        Map.entry("enchants", List.of("SILK_TOUCH:1", "UNBREAKING:3", "MENDING:1", "EFFICIENCY:5")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% amethyst-axe")
                     )
                  );
                  break;
               case 11:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "NETHERITE_AXE"),
                        Map.entry("display-name", "#A503FCᴀᴍᴇᴛʜʏsᴛ sᴇʟʟ ᴀxᴇ"),
                        Map.entry("lore", List.of("#AAAAAAInstantly Sells All Items in A Chest", "#555555Self Destruct:", "#5555552d 23h 59m")),
                        Map.entry("enchants", List.of("MENDING:1", "UNBREAKING:3", "EFFICIENCY:5")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% amethyst-sell-axe")
                     )
                  );
                  break;
               case 12:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "NETHERITE_PICKAXE"),
                        Map.entry("display-name", "#A503FCᴀᴍᴇᴛʜʏsᴛ ᴘɪᴄᴋᴀxᴇ"),
                        Map.entry("lore", List.of("#AAAAAABreaks 9 Blocks at Once", "#555555Self Destruct:", "#5555552d 23h 59m")),
                        Map.entry("enchants", List.of("MENDING:1", "UNBREAKING:3", "EFFICIENCY:5")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% amethyst-pickaxe")
                     )
                  );
                  break;
               case 13:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "NETHERITE_SHOVEL"),
                        Map.entry("display-name", "#A503FCᴀᴍᴇᴛʜʏsᴛ sʜᴏᴠᴇʟ"),
                        Map.entry("lore", List.of("#AAAAAA9 Blocks Per Break", "#555555Self Destruct:", "#5555552d 23h 59m")),
                        Map.entry("enchants", List.of("MENDING:1", "UNBREAKING:3", "EFFICIENCY:5")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% amethyst-shovel")
                     )
                  );
                  break;
               case 14:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "POTION"),
                        Map.entry("display-name", "#A503FCsʜᴀʀᴅ ʙᴏᴏsᴛᴇʀ"),
                        Map.entry("lore", List.of("&74x Shard Production for 24 hours")),
                        Map.entry("potion-type", "WATER"),
                        Map.entry("enchants", List.of("UNBREAKING:1")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS", "HIDE_ADDITIONAL_TOOLTIP")),
                        Map.entry("command", "donutsmpcore give %player% shard-booster")
                     )
                  );
                  break;
               case 15:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "BUCKET"),
                        Map.entry("display-name", "#A503FCᴀᴍᴇᴛʜʏsᴛ ʙᴜᴄᴋᴇᴛ"),
                        Map.entry("lore", List.of("#AAAAAADrains 27 Water At Once", "#555555Self Destruct:", "#5555552d 23h 59m")),
                        Map.entry("enchants", List.of("UNBREAKING:1")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% amethyst-bucket")
                     )
                  );
            }
         } else {
            var2.put(
               var4,
               Map.of(
                  "material",
                  "GRAY_STAINED_GLASS_PANE",
                  "display-name",
                  " ",
                  "lore",
                  List.<String>of("#AAAAAAWith a ᴀᴍᴇᴛʜʏsᴛ ᴋᴇʏ you can choose", "#AAAAAAwhich of the 6 you want.")
               )
            );
         }
      }

      var1.put("items", var2);
   }

   private void createDefaultGoldConfig(Map<String, Object> var1) {
      HashMap var2 = new HashMap();

      for (int var3 = 0; var3 <= 26; var3++) {
         String var4 = String.valueOf(var3);
         if (var3 >= 10 && var3 <= 16) {
            switch (var3) {
               case 10:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "SPAWNER"),
                        Map.entry("display-name", "#FF55FFCow Spawner"),
                        Map.entry("enchants", List.of("MENDING:1")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% cow-spawner")
                     )
                  );
                  break;
               case 11:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "SPAWNER"),
                        Map.entry("display-name", "#FF55FFSpider Spawner"),
                        Map.entry("enchants", List.of("MENDING:1")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% spider-spawner")
                     )
                  );
                  break;
               case 12:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "SPAWNER"),
                        Map.entry("display-name", "#FF55FFZombie Pigman Spawner"),
                        Map.entry("enchants", List.of("MENDING:1")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% zombie-pigman-spawner")
                     )
                  );
                  break;
               case 13:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "SPAWNER"),
                        Map.entry("display-name", "#FF55FFSkeleton Spawner"),
                        Map.entry("enchants", List.of("MENDING:1")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% skeleton-spawner")
                     )
                  );
                  break;
               case 14:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "SPAWNER"),
                        Map.entry("display-name", "#FF55FFBlaze Spawner"),
                        Map.entry("enchants", List.of("MENDING:1")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% blaze-spawner")
                     )
                  );
                  break;
               case 15:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "SPAWNER"),
                        Map.entry("display-name", "#FF55FFCreeper Spawner"),
                        Map.entry("enchants", List.of("MENDING:1")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% creeper-spawner")
                     )
                  );
                  break;
               case 16:
                  var2.put(
                     var4,
                     Map.ofEntries(
                        Map.entry("material", "SPAWNER"),
                        Map.entry("display-name", "#FF55FFIron Golem Spawner"),
                        Map.entry("enchants", List.of("UNBREAKING:1")),
                        Map.entry("flags", List.of("HIDE_ENCHANTS")),
                        Map.entry("command", "donutsmpcore give %player% iron-golem-spawner")
                     )
                  );
            }
         } else {
            var2.put(
               var4,
               Map.of(
                  "material",
                  "GRAY_STAINED_GLASS_PANE",
                  "display-name",
                  " ",
                  "lore",
                  List.<String>of("#AAAAAAWith a ɢᴏʟᴅ ᴋᴇʏ you can choose", "#AAAAAAwhich of the 7 you want.")
               )
            );
         }
      }

      var1.put("items", var2);
   }

   private void createGenericDefaultConfig(Map<String, Object> defaults) {
      HashMap<String, Object> items = new HashMap<>();
      for (int slot = 0; slot <= 26; slot++) {
         if (slot >= 10 && slot <= 16) {
            items.put(String.valueOf(slot), Map.of(
               "material", "DIAMOND",
               "display-name", "&fReward slot " + slot,
               "enchants", List.of("UNBREAKING:1")
            ));
         } else {
            items.put(String.valueOf(slot), RewardItemSerializer.fillerMap("#AAAAAAEdit reward slots 10-16 in /crateeditor"));
         }
      }
      defaults.put("items", items);
   }
}
