package gg.drak.opendonut;

import gg.drak.opendonut.util.LegacyColors;
/**
 * Main OpenDonut plugin entry point.
 * <p>
 * Most gameplay systems live in obfuscated {@code skido} classes decompiled alongside this project.
 * Readable bridge/API classes are kept in subpackages such as {@code msg}, {@code teams}, and {@code economy}.
 */
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import gg.drak.opendonut.util.PlayerTabCompletion;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import host.plas.bou.BetterPlugin;
import gg.drak.opendonut.gui.bou.OpenDonutPluginMenuBuilder;
import gg.drak.opendonut.credits.CreditsBootstrap;
import gg.drak.opendonut.karma.KarmaBootstrap;
import gg.drak.opendonut.display.DisplayBootstrap;
import gg.drak.opendonut.alias.AliasCommands;
import gg.drak.opendonut.back.BackCommands;
import gg.drak.opendonut.trash.TrashCommands;
import gg.drak.opendonut.enderchest.EnderChestCommands;
import gg.drak.opendonut.repair.RepairCommands;
import gg.drak.opendonut.items.EnchantCommands;
import gg.drak.opendonut.items.RenameCommands;
import gg.drak.opendonut.cmi.CmiHomesBootstrap;
import gg.drak.opendonut.worth.WorthReflectionCompat;
import gg.drak.opendonut.homes.HomeCommands;
import gg.drak.opendonut.inventorybackup.InventoryBackupBootstrap;
import gg.drak.opendonut.inventorybackup.InventoryBackupService;
import gg.drak.opendonut.api.OpenDonutAPI;
import gg.drak.opendonut.api.impl.TeamManagerWrapper;
import gg.drak.opendonut.chat.ChatHoverListener;
import gg.drak.opendonut.config.ConfigProtection;
import gg.drak.opendonut.crossserver.CrossServerShutdown;
import gg.drak.opendonut.crates.CrateRewardConfig;
import gg.drak.opendonut.crates.CrateAdminCommand;
import gg.drak.opendonut.crates.CrateEditorListener;
import gg.drak.opendonut.crates.CrateTypeRegistry;
import gg.drak.opendonut.shop.ShopAddHandItemCommand;
import gg.drak.opendonut.shop.ShopEditorCommand;
import gg.drak.opendonut.shop.ShopEditorListener;
import gg.drak.opendonut.shop.virtual.CentralShopMenu;
import gg.drak.opendonut.shop.virtual.RotationScheduler;
import gg.drak.opendonut.shop.virtual.ShopAliasCommands;
import gg.drak.opendonut.shop.virtual.VirtualShop;
import gg.drak.opendonut.shop.virtual.VirtualShopCommand;
import gg.drak.opendonut.shop.virtual.VirtualShopGuiListener;
import gg.drak.opendonut.shop.virtual.VirtualShopRegistry;
import gg.drak.opendonut.util.ChatPromptManager;
import gg.drak.opendonut.economy.DonutEconomy;
import gg.drak.opendonut.commands.CommandSupport;
import gg.drak.opendonut.commands.CratesCommand;
import gg.drak.opendonut.commands.SellHistoryCommand;
import gg.drak.opendonut.database.DonutDbCommand;
import gg.drak.opendonut.claims.ClaimsBootstrap;
import gg.drak.opendonut.collections.CollectionsBootstrap;
import gg.drak.opendonut.community.CommunityGoalsBootstrap;
import gg.drak.opendonut.fixes.BatPhantomMembraneListener;
import gg.drak.opendonut.fixes.ChainmailRespawnListener;
import gg.drak.opendonut.fixes.GuiFilterDirectionListener;
import gg.drak.opendonut.fixes.RespawnKitStripListener;
import gg.drak.opendonut.progression.ProgressionBootstrap;
import gg.drak.opendonut.progression.ProgressionService;
import gg.drak.opendonut.recipes.RecipesBootstrap;
import gg.drak.opendonut.serversettings.ServerSettingsBootstrap;
import gg.drak.opendonut.stream.StreamBootstrap;
import gg.drak.opendonut.afk.AfkBootstrap;
import gg.drak.opendonut.playtime.PlaytimeBootstrap;
import gg.drak.opendonut.store.StoreBootstrap;
import gg.drak.opendonut.guide.GuideBootstrap;
import gg.drak.opendonut.pacifism.PacifismBootstrap;
import gg.drak.opendonut.withertoggle.WitherToggleBootstrap;
import gg.drak.opendonut.explosiontoggle.ExplosionToggleBootstrap;
import gg.drak.opendonut.workbench.WorkbenchCommands;
import gg.drak.opendonut.gui.RuntimeGuiShellListener;
import gg.drak.opendonut.fixes.SellAxeSellMultiListener;
import gg.drak.opendonut.fixes.SellGuiFillerGuardListener;
import gg.drak.opendonut.leaderboards.LeaderboardRankManager;
import gg.drak.opendonut.leaderboards.gui.LeaderboardGuiBootstrap;
import gg.drak.opendonut.menu.YamlMenuBootstrap;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import gg.drak.opendonut.packet.PluginGuardedPacketListener;
import gg.drak.opendonut.msg.MsgCommand;
import gg.drak.opendonut.msg.MsgManager;
import gg.drak.opendonut.lobby.DoubleJumpListener;
import gg.drak.opendonut.lobby.DoubleJumpWorldGuard;
import gg.drak.opendonut.staff.StaffCommands;
import gg.drak.opendonut.staff.offline.StaffInventorySyncService;
import gg.drak.opendonut.tags.TagCommands;
import skido.KKKKo0K;
import skido.KKKKoOK;
import skido.KKKo0K;
import skido.KKKo0oOK;
import skido.KKKoOK;
import skido.KKKoOoOK;
import skido.KKKoOoOoOK;
import skido.KKo0Ko0K;
import skido.KKo0K;
import skido.KKo0o0K;
import skido.KKo0o0o0K;
import skido.KKo0oOK;
import skido.KKo0oOKoOK;
import skido.KKo0oOo0K;
import skido.KKo0oOoOK;
import skido.KKoOK;
import skido.KKoOKKoOK;
import skido.KKoOKoOK;
import gg.drak.opendonut.duels.DuelEventListener;
import skido.KKoOo0K;
import skido.KKoOo0KoOK;
import skido.KKoOoOoOK;
import skido.Ko0K;
import skido.Ko0Ko0o0K;
import skido.Ko0Ko0KoOK;
import skido.Ko0KoOoOK;
import skido.Ko0o0KKoOK;
import skido.Ko0o0Ko0K;
import skido.Ko0o0KoOK;
import skido.Ko0o0KoOoOK;
import skido.Ko0o0o0K;
import skido.Ko0o0o0KoOK;
import skido.Ko0o0o0oOK;
import skido.Ko0o0oOK;
import skido.Ko0o0oOoOK;
import skido.Ko0oOK;
import skido.Ko0oOKKoOK;
import skido.Ko0oOo0K;
import skido.Ko0oOo0KoOK;
import skido.Ko0oOoOK;
import skido.Ko0oOoOo0K;
import skido.KoOK;
import skido.KoOKKKoOK;
import gg.drak.opendonut.util.ChatText;
import skido.KoOKKoOK;
import skido.KoOKKoOoOK;
import skido.KoOKo0K;
import skido.KoOKo0KoOK;
import skido.KoOKo0o0K;
import skido.KoOKoOK;
import skido.KoOo0KKoOK;
import skido.KoOo0o0K;
import skido.KoOo0o0KoOK;
import skido.KoOo0o0o0K;
import skido.KoOo0o0oOK;
import skido.KoOo0oOoOK;
import skido.KoOoOK;
import skido.KoOoOKoOK;
import skido.KoOoOKoOoOK;
import skido.KoOoOo0KoOK;
import skido.KoOoOo0o0K;
import skido.KoOoOo0oOK;
import skido.KoOoOoOoOK;
import skido.o0KK;
import skido.o0KKKKoOK;
import skido.o0KKo0o0K;
import skido.o0KKo0oOK;
import skido.o0KKoOo0K;
import skido.o0KKoOoOK;
import skido.o0Ko0K;
import skido.o0Ko0Ko0K;
import skido.o0Ko0KoOK;
import skido.o0Ko0KoOoOK;
import skido.o0Ko0o0o0K;
import skido.o0KoOKKoOK;
import skido.o0KoOKo0K;
import skido.o0KoOKoOK;
import skido.o0KoOKoOoOK;
import skido.o0KoOo0K;
import skido.o0KoOo0KoOK;
import skido.o0KoOo0o0K;
import skido.o0KoOo0oOK;
import skido.o0KoOoOo0K;
import skido.o0o0K;
import skido.o0o0KKoOK;
import skido.o0o0KKoOoOK;
import skido.o0o0Ko0o0K;
import skido.o0o0Ko0oOK;
import skido.o0o0KoOK;
import skido.o0o0KoOoOK;
import skido.o0o0o0Ko0K;
import skido.o0o0o0KoOK;
import skido.o0o0o0o0K;
import skido.o0o0o0o0KoOK;
import skido.o0o0o0oOo0K;
import skido.o0o0oOK;
import skido.o0o0oOKKoOK;
import skido.o0o0oOKoOoOK;
import skido.o0o0oOo0K;
import skido.o0o0oOo0o0K;
import skido.o0o0oOo0oOK;
import skido.o0o0oOoOK;
import skido.o0o0oOoOo0K;
import skido.o0oOKKKoOK;
import skido.o0oOKKoOK;
import skido.o0oOKKoOoOK;
import skido.o0oOKo0K;
import skido.o0oOKo0oOK;
import skido.o0oOKoOK;
import skido.o0oOKoOo0K;
import skido.o0oOo0Ko0K;
import skido.o0oOo0KoOoOK;
import skido.o0oOo0o0K;
import skido.o0oOo0o0oOK;
import skido.o0oOo0oOoOK;
import skido.o0oOoOK;
import skido.o0oOoOKKoOK;
import skido.o0oOoOKo0K;
import skido.o0oOoOo0K;
import skido.o0oOoOo0KoOK;
import skido.o0oOoOoOo0K;
import skido.o0oOoOoOoOK;
import skido.oOKK;
import skido.oOKKKoOK;
import skido.oOKKo0KoOK;
import skido.oOKKo0oOK;
import skido.oOKKoOKoOK;
import skido.oOKKoOoOK;
import skido.oOKKoOoOoOK;
import skido.oOKo0Ko0K;
import skido.oOKo0KoOK;
import skido.oOKo0o0K;
import skido.oOKo0o0KoOK;
import skido.oOKo0o0o0K;
import skido.oOKo0o0oOK;
import skido.oOKo0oOo0K;
import skido.oOKoOKKoOK;
import skido.oOKoOKoOK;
import skido.oOKoOKoOoOK;
import skido.oOKoOoOK;
import gg.drak.opendonut.crossserver.CrossServerInventorySyncListener;
import skido.oOo0KKoOK;
import skido.oOo0KKoOoOK;
import skido.oOo0Ko0K;
import skido.oOo0Ko0KoOK;
import gg.drak.opendonut.fixes.RtpZoneListener;
import skido.oOo0KoOK;
import skido.oOo0KoOo0K;
import skido.oOo0KoOoOK;
import skido.oOo0o0K;
import skido.oOo0o0Ko0K;
import skido.oOo0o0KoOoOK;
import skido.oOo0o0o0KoOK;
import skido.oOo0o0o0o0K;
import skido.oOo0o0o0oOK;
import skido.oOo0oOK;
import skido.oOo0oOKKoOK;
import skido.oOo0oOo0oOK;
import skido.oOo0oOoOo0K;
import skido.oOoOK;
import skido.oOoOKKKoOK;
import skido.oOoOo0KoOK;
import skido.oOoOo0o0K;
import skido.oOoOo0o0oOK;
import skido.oOoOo0oOK;
import skido.oOoOo0oOo0K;
import skido.oOoOoOK;
import skido.oOoOoOKo0K;
import skido.oOoOoOKoOoOK;
import skido.oOoOoOo0KoOK;
import skido.oOoOoOoOK;
import skido.oOoOoOoOKoOK;
import gg.drak.opendonut.duels.DuelLeaveCommand;
import skido.oOKoOKKoOK.K;

public final class DonutSMPCore extends BetterPlugin {
   private static DonutSMPCore instance;

   @SuppressWarnings("unchecked")
   private org.mz.donutsmpcore.DonutSMPCore legacy() {
      return (org.mz.donutsmpcore.DonutSMPCore)(Object)this;
   }
   private Economy economy;
   private o0KoOKoOoOK leaderboardHologramManager;
   private LeaderboardRankManager leaderboardRankManager;
   private InventoryBackupService inventoryBackupService;
   private o0o0oOo0oOK antiHealthIndicator;
   private o0Ko0KoOoOK borderBridgeManager;
   private o0oOKoOo0K billfordNPCManager;
   private o0Ko0KoOK respawnRTPPool;
   private boolean economyFeaturesInitialized = false;
   private final List<PacketListenerCommon> packetListeners = new ArrayList<>();

   public DonutSMPCore() {
   }

   @Override
   public void onBaseConstruct() {
      this.setPluginMenuBuilder(new OpenDonutPluginMenuBuilder());
   }

   public static DonutSMPCore getInstance() {
      return instance;
   }

   public boolean isFeatureEnabled(String var1) {
      return this.getConfig().getBoolean(var1, true);
   }

   private void unregisterCommand(String... var1) {
      try {
         Field var2 = Bukkit.getServer().getClass().getDeclaredField("commandMap");
         var2.setAccessible(true);
         CommandMap var3 = (CommandMap)var2.get(Bukkit.getServer());
         Field var4 = SimpleCommandMap.class.getDeclaredField("knownCommands");
         var4.setAccessible(true);
         Map<String, Command> var5 = (Map<String, Command>)var4.get(var3);
         Set<PluginCommand> var6 = Collections.newSetFromMap(new IdentityHashMap<>());
         HashSet<String> var7 = new HashSet<>();

         for (String var11 : var1) {
            if (var11 != null && !var11.isEmpty()) {
               String var12 = var11.toLowerCase();
               var7.add(var12);
               PluginCommand var13 = this.getCommand(var12);
               if (var13 != null && var13.getPlugin() == this) {
                  var6.add(var13);
                  var7.add(var13.getName().toLowerCase());

                  for (String var15 : var13.getAliases()) {
                     var7.add(var15.toLowerCase());
                  }
               }
            }
         }

         var5.entrySet().removeIf(var1x -> {
            Command var2x = (Command)var1x.getValue();

            for (PluginCommand var4x : var6) {
               if (var2x == var4x) {
                  return true;
               }
            }

            return false;
         });

         for (String var20 : var7) {
            if (!var5.containsKey(var20)) {
               Command var21 = null;
               String var22 = null;

               for (Entry<String, Command> var24 : var5.entrySet()) {
                  String var25 = (String)var24.getKey();
                  Command var26 = (Command)var24.getValue();
                  int var16 = var25.indexOf(58);
                  if (var16 > 0) {
                     String var17 = var25.substring(var16 + 1).toLowerCase();
                     if (var20.equals(var17)
                        && (var26.getName().toLowerCase().equals(var20) || var26.getAliases().stream().anyMatch(var1x -> var1x.toLowerCase().equals(var20)))) {
                        var21 = var26;
                        var22 = var25.substring(0, var16);
                        break;
                     }
                  }
               }

               if (var21 != null) {
                  var5.put(var20, var21);
                  this.getLogger().info("[CommandFallback] /" + var20 + " disabled in DonutSMPCore ΓÇö restored to plugin '" + var22 + "'");
               }
            }
         }
      } catch (Exception var18) {
         this.getLogger().warning("Could not unregister command: " + String.join(", ", var1) + " ΓÇö " + var18.getMessage());
      }
   }

   private void registerConfigurableAliases() {
      try {
         Field var1 = Bukkit.getServer().getClass().getDeclaredField("commandMap");
         var1.setAccessible(true);
         CommandMap var2 = (CommandMap)var1.get(Bukkit.getServer());
         List<String> var3 = this.getConfig().getStringList("command-aliases.donutsmpcore");
         if (var3.isEmpty()) {
            return;
         }

         PluginCommand var4 = this.getCommand("donutsmpcore");
         if (var4 == null) {
            return;
         }

         for (String var6 : var3) {
            Ko0o0o0KoOK var7 = new Ko0o0o0KoOK(var6.toLowerCase(), var4);
            var2.register("donutsmpcore", var7);
         }
      } catch (Exception var8) {
         this.getLogger().warning("Could not register configurable aliases: " + var8.getMessage());
      }
   }

   @Override
   public void onBaseLoad() {
      DoubleJumpWorldGuard.registerFlag();
   }

   @Override
   public void onBaseEnabled() {
      this.getLogger().info("\u001b[34m ____  ____  _      _    _____ ____  _      ____    ____  ____  ____  _____");
      this.getLogger().info("\u001b[34m/  _ \\/  _ \\/ \\  /|/ \\ /Y__ __Y ___\\/ \\__/|/  __\\  /   _\\/  _ \\/  __\\/  __/");
      this.getLogger().info("\u001b[34m| | \\|| / \\|| |\\ ||| | || / \\ |    \\| |\\/|||  \\/|  |  /  | / \\||  \\/||  \\  ");
      this.getLogger().info("\u001b[34m| |_/|| \\_/|| | \\||| \\_/| | | \\___ || |  |||  __/  |  \\__| \\_/||    /|  /_ ");
      this.getLogger().info("\u001b[34m\\____/\\____/\\_/  \\|\\____/ \\_/ \\____/\\_/  \\|\\_/     \\____/\\____/\\_/\\_\\\\____\\");
      this.getLogger().info("\u001b[0m");
      instance = this;
      CommandSupport.ensureAllPluginCommands(this);
      o0oOKKoOoOK.init(this);
      ConfigProtection.protectAndUpdateConfigs(this, () -> {
         // checkAndRepairConfigs replaces config.yml when crate type ids differ from jar defaults.
         o0oOKKoOoOK.getInstance().updateAllConfigs();
      });
      this.reloadConfig();
      CrateTypeRegistry.applyRuntimeConfigBridge();
      Ko0KoOoOK.init(legacy());
      VirtualShopRegistry.get().load();
      RotationScheduler.get().start();

      o0oOo0o0K.load();
      oOo0o0o0KoOK.load();
      oOoOoOoOKoOK.load();
      oOoOo0oOK.load();
      oOo0oOoOo0K.load();
      Ko0oOo0KoOK.load();
      KKoOo0KoOK.load();
      KoOoOo0KoOK.load();
      KKo0Ko0K.load();
      o0KoOKKoOK.load();
      KKo0oOoOK.load();
      KoOK.load();
      o0oOoOoOoOK.load();
      o0oOKoOK.load();
      o0o0oOo0K.init(legacy());
      oOKoOoOK.init(this);
      if (oOKoOoOK.getInstance().isFolia()) {
      }

      oOoOoOK.load();
      o0KoOo0o0K.init();
      oOKo0o0oOK.getInstance().load();
      this.registerConfigurableAliases();
      if (!this.setupEconomy()) {
         this.getLogger().severe("Vault or Economy plugin not found! Auction purchase disabled.");
      }

      this.getServer().getPluginManager().registerEvents(new o0KKo0oOK(), this);
      KKKoOoOK.getInstance().registerCommand("rtp", new o0o0o0o0K());
      if (this.isFeatureEnabled("features.homes-enabled")) {
         o0KoOo0KoOK.init(legacy());
         HomeCommands.register(this);
      } else {
         CommandSupport.bindDisabled(this, "homes", "home", "sethome", "delhome");
      }

      oOoOoOo0KoOK.init(legacy());
      CrossServerShutdown.preloadClasses(this.getClass().getClassLoader());
      this.getServer().getPluginManager().registerEvents(new CrossServerInventorySyncListener(legacy()), this);
      oOoOo0o0oOK.getInstance();
      KKKo0oOK.load();
      oOoOoOKoOoOK.load();
      if (this.isFeatureEnabled("features.stats-enabled")) {
         this.getCommand("stats").setExecutor((var0, var1x, var2x, var3x) -> {
            if (!(var0 instanceof Player var4x)) {
               var0.sendMessage("Only players can use this command!");
               return true;
            } else {
               if (var3x.length == 0) {
                  new oOKoOKoOoOK(var4x, var4x).open();
               } else {
                  if (!var4x.hasPermission("donutsmpcore.stats.others") && !var4x.hasPermission("donutsmpcore.staff.others")) {
                     var4x.sendMessage(LegacyColors.color("#FF5555You don't have permission to view other players' stats."));
                     return true;
                  }
                  String var5x = var3x[0];
                  Player var6x = Bukkit.getPlayerExact(var5x);
                  if (var6x == null) {
                     var6x = Bukkit.getPlayer(var5x);
                  }
                  if (var6x != null) {
                     new oOKoOKoOoOK(var4x, var6x).open();
                     return true;
                  }

                  OfflinePlayer var7x = Bukkit.getOfflinePlayer(var5x);
                  if (var7x.getUniqueId() == null || (!var7x.hasPlayedBefore() && !var7x.isOnline())) {
                     var4x.sendMessage(LegacyColors.color("#FF5555User does not exist"));
                  } else {
                     new oOKoOKoOoOK(var4x, var7x).open();
                  }
               }

               return true;
            }
         });
         this.getCommand("statistics").setExecutor(this.getCommand("stats").getExecutor());
         this.getCommand("stats").setTabCompleter((var0, var1x, var2x, var3x) -> {
            if (var3x.length == 1) {
               String var4x = var3x[0].toLowerCase();
               return Bukkit.getOnlinePlayers().stream().map(var0x -> var0x.getName()).filter(var1xx -> var1xx.toLowerCase().startsWith(var4x)).toList();
            } else {
               return Collections.emptyList();
            }
         });
         this.getCommand("statistics").setTabCompleter(this.getCommand("stats").getTabCompleter());
      } else {
         CommandSupport.bindDisabled(this, "stats", "statistics", "stat");
      }

      this.getCommand("billford").setExecutor(new KKoOoOoOK());
      if (this.isFeatureEnabled("features.tpa-enabled")) {
         this.getCommand("tpa").setExecutor((var0, var1x, var2x, var3x) -> {
            if (!(var0 instanceof Player var4x)) {
               var0.sendMessage("Only players can use this command!");
               return true;
            } else if (var3x.length == 0) {
               var4x.sendMessage(LegacyColors.color("&cUsage: /tpa <player>"));
               return true;
            } else {
               Player var5x = Bukkit.getPlayer(var3x[0]);
               if (var5x != null && var5x.isOnline()) {
                  if (var5x.equals(var4x)) {
                     return true;
                  } else {
                     if (KKo0o0K.getInstance().isEnabled(var4x, 20)) {
                        new KoOKKoOK(var4x, var5x, false, false).open();
                     } else {
                        new KoOKKoOK(var4x, var5x, false, false).sendRequest();
                     }

                     return true;
                  }
               } else {
                  if (o0oOo0oOoOK.getInstance().isCrossServerEnabled()) {
                     o0oOo0oOoOK.getInstance().sendCrossServerRequest(var4x, var3x[0], "*", false);
                  } else {
                     var4x.sendMessage(oOo0o0o0KoOK.get("general.invalid-player"));
                  }

                  return true;
               }
            }
         });
         this.getCommand("tpacancel").setExecutor((var0, var1x, var2x, var3x) -> {
            if (!(var0 instanceof Player var4x)) {
               var0.sendMessage("Only players can use this command!");
               return true;
            } else {
               int var5x;
               if (var3x.length == 0) {
                  var5x = o0oOo0oOoOK.getInstance().cancelAllRequestsFrom(var4x);
               } else {
                  Player var6x = Bukkit.getPlayer(var3x[0]);
                  if (var6x == null) {
                     var4x.sendMessage(oOo0o0o0KoOK.get("general.invalid-player"));
                     return true;
                  }

                  o0oOo0oOoOK.getInstance().cancelRequestFrom(var4x, var6x);
                  var5x = 1;
               }

               if (var5x == 0 && var3x.length > 0) {
                  var4x.sendMessage(LegacyColors.color("&cYou don't have a pending request to that player."));
                  return true;
               } else {
                  String var7x = "&7You canceled your tpa requests.";
                  var4x.sendMessage(LegacyColors.color("&7You canceled your tpa requests."));
                  ChatText.sendActionBar(var4x, "&7You canceled your tpa requests.");
                  return true;
               }
            }
         });
         this.getCommand("tpauto").setExecutor((var0, var1x, var2x, var3x) -> {
            if (var0 instanceof Player var4x) {
               oOo0oOK.getInstance().toggle(var4x);
               return true;
            } else {
               var0.sendMessage("Only players can use this command!");
               return true;
            }
         });
         this.getCommand("tpahere").setExecutor((var0, var1x, var2x, var3x) -> {
            if (!(var0 instanceof Player var4x)) {
               var0.sendMessage("Only players!");
               return true;
            } else if (var3x.length == 0) {
               var4x.sendMessage(LegacyColors.color("&cUsage: /tpahere <player>"));
               return true;
            } else {
               Player var5x = Bukkit.getPlayer(var3x[0]);
               if (var5x != null && var5x.isOnline()) {
                  if (var5x.equals(var4x)) {
                     return true;
                  } else {
                     if (KKo0o0K.getInstance().isEnabled(var4x, 20)) {
                        new KoOKKoOK(var4x, var5x, false, true).open();
                     } else {
                        new KoOKKoOK(var4x, var5x, false, true).sendRequest();
                     }

                     return true;
                  }
               } else {
                  if (o0oOo0oOoOK.getInstance().isCrossServerEnabled()) {
                     o0oOo0oOoOK.getInstance().sendCrossServerRequest(var4x, var3x[0], "*", true);
                  } else {
                     var4x.sendMessage(oOo0o0o0KoOK.get("general.invalid-player"));
                  }

                  return true;
               }
            }
         });
         this.getCommand("tpaccept").setExecutor((var0, var1x, var2x, var3x) -> {
            if (!(var0 instanceof Player var4x)) {
               var0.sendMessage("Only players can use this command!");
               return true;
            } else {
               Ko0o0oOK var5x = o0oOo0oOoOK.getInstance().getRequest(var4x);
               if (var5x != null && var5x.requester().isOnline()) {
                  if (KKo0o0K.getInstance().isEnabled(var4x, 20)) {
                     new KoOKKoOK(var4x, var5x.requester(), true, var5x.isHere()).open();
                  } else {
                     new KoOKKoOK(var4x, var5x.requester(), true, var5x.isHere()).acceptRequest();
                  }

                  return true;
               } else if (o0oOo0oOoOK.getInstance().hasRequest(var4x)) {
                  o0oOo0oOoOK.getInstance().acceptRequest(var4x);
                  return true;
               } else {
                  var4x.sendMessage(LegacyColors.color("&cYou have no pending TPA request or it expired."));
                  return true;
               }
            }
         });
         TabCompleter var2 = (var0, var1x, var2x, var3x) -> var3x.length == 1
               ? PlayerTabCompletion.onlineNamesExcludingSender(var0, var3x[0])
               : Collections.emptyList();
         if (this.getCommand("tpa") != null) {
            this.getCommand("tpa").setTabCompleter(var2);
         }

         if (this.getCommand("tpahere") != null) {
            this.getCommand("tpahere").setTabCompleter(var2);
         }

         if (this.getCommand("tpacancel") != null) {
            this.getCommand("tpacancel").setTabCompleter(var2);
         }
      } else {
         CommandSupport.bindDisabled(this, "tpa", "tpaccept", "tpahere", "tpauto", "tpacancel");
      }

      KKKoOoOK.getInstance().registerCommand("help", (var0, var1x, var2x, var3x) -> {
         if (var0 instanceof Player var4x) {
            new o0oOoOKo0K(var4x).open();
            return true;
         } else {
            var0.sendMessage("Only players can use this command!");
            return true;
         }
      });
      PluginCommand var12 = this.getCommand("offend");
      if (var12 instanceof PluginCommand) {
         Ko0o0o0oOK var4 = new Ko0o0o0oOK();
         var12.setExecutor(var4);
         var12.setTabCompleter(var4);
      } else {
         this.getLogger().severe("/offend command FAILED to register!");
      }

      PluginCommand var3 = this.getCommand("unban");
      if (var3 instanceof PluginCommand) {
         var3.setExecutor(new oOKKoOoOK());
      } else {
         this.getLogger().severe("/unban command FAILED to register!");
      }

      this.getServer().getPluginManager().registerEvents(new KoOoOK(), this);
      this.getServer().getPluginManager().registerEvents(new o0oOoOo0KoOK(), this);
      if (this.isFeatureEnabled("features.afk-zones-enabled")) {
         o0Ko0Ko0K var13 = new o0Ko0Ko0K();
         this.getCommand("afkzone").setExecutor(var13);
         oOKKo0oOK afkZonesGui = new oOKKo0oOK();
         // /afk is the status toggle when features.afk-enabled; zones GUI moves to /afkzones.
         if (!this.isFeatureEnabled("features.afk-enabled")) {
            this.getCommand("afk").setExecutor(afkZonesGui);
         }
         if (this.getCommand("afkzones") != null) {
            this.getCommand("afkzones").setExecutor(afkZonesGui);
         }
         this.getServer().getPluginManager().registerEvents(new oOo0o0o0oOK(), this);
         oOKoOoOK.getInstance().runLater(() -> o0oOKo0oOK.getInstance().load(), 1L);
      } else {
         CommandSupport.bindDisabled(this, "afkzone", "afkzonewand", "afkzones");
         if (!this.isFeatureEnabled("features.afk-enabled")) {
            CommandSupport.bindDisabled(this, "afk");
         }
      }

      new KoOoOKoOoOK(legacy());
      Ko0o0KKoOK.init(legacy());
      Ko0o0KKoOK.getInstance().start();
      KKoOo0K var14 = new KKoOo0K();
      this.getCommand("clearlag").setExecutor(var14);
      this.getCommand("clearlag").setTabCompleter(var14);
      KKKoOoOK.getInstance().registerCommand("nv", new KKo0oOKoOK());
      KKKoOoOK.getInstance().registerCommand("discord", new KoOo0o0oOK());
      if (this.isFeatureEnabled("features.bounty-enabled")) {
         Ko0o0o0K.getInstance();
         this.getCommand("bounty").setExecutor(new o0o0Ko0o0K());
         this.getServer().getPluginManager().registerEvents(new oOo0oOo0oOK(), this);
      } else {
         CommandSupport.bindDisabled(this, "bounty");
      }

      this.getServer().getPluginManager().registerEvents(new oOKKoOKoOK(), this);
      this.getServer().getPluginManager().registerEvents(new Ko0o0Ko0K(), this);
      if (this.isFeatureEnabled("features.shards-enabled")) {
         KoOKKoOoOK.getInstance().load();
      }

      for (String crateType : CrateTypeRegistry.getConfiguredTypes()) {
         CrateRewardConfig.getOrCreate(crateType);
      }
      this.getCommand("donutsmpcore")
         .setExecutor(
            (var1x, var2x, var3x, var4x) -> {
               boolean var5x = var1x instanceof Player;
               Player var6x = var5x ? (Player)var1x : null;
               if (var4x.length > 0 && var4x[0].equalsIgnoreCase("reload")) {
                  if (var5x && !var6x.hasPermission("donutcore.admin")) {
                     var6x.sendMessage(oOo0o0o0KoOK.get("general.no-permission"));
                     return true;
                  } else {
                     this.reloadConfig();
                     CrateTypeRegistry.applyRuntimeConfigBridge();
                     VirtualShopRegistry.get().load();
                     RotationScheduler.get().start();

                     o0oOo0o0K.load();
                     oOo0o0o0KoOK.load();
                     oOoOoOoOKoOK.load();
                     oOoOo0oOK.load();
                     oOo0oOoOo0K.load();
                     Ko0oOo0KoOK.load();
                     oOo0KKoOK.load();
                     oOoOoOK.load();
                     KKKo0K.load();
                     o0o0o0Ko0K.load();
                     o0o0o0KoOK.reloadConfig();
                     KKKo0oOK.load();
                     KKoOo0KoOK.load();
                     KKo0Ko0K.reload();
                     Ko0oOK.getInstance().load();
                     o0oOKoOK.reload();
                     KKoOK.getInstance().reloadConfig();
                     o0KoOKKoOK.reload();
                     KKo0oOoOK.reload();
                     KoOK.reload();
                     Ko0o0KoOoOK.getInstance().reload();
                     KoOoOo0KoOK.reload();
                     if (Ko0o0KKoOK.getInstance() != null) {
                        Ko0o0KKoOK.getInstance().reload();
                     }

                     if (this.antiHealthIndicator != null) {
                        this.antiHealthIndicator.reload();
                     }

                     KKKoOoOK.getInstance().reloadFeatures();
                     oOoOo0o0oOK.getInstance().reloadFromConfig();
                     if (this.borderBridgeManager != null) {
                        this.borderBridgeManager.reload();
                     }

                     ChatText.clearCache();
                     CrateRewardConfig.reloadAllConfigured();
                     if (o0KoOoOo0K.getInstance() != null) {
                        o0KoOoOo0K.getInstance().reload();
                     }

                     if (o0o0oOo0K.getInstance() != null) {
                        o0o0oOo0K.getInstance().reload();
                     }

                     if (this.leaderboardRankManager != null) {
                        this.leaderboardRankManager.reload();
                     }

                     if (this.inventoryBackupService != null) {
                        this.inventoryBackupService.reload();
                     }

                     gg.drak.opendonut.stats.StatsRegistry.start(this);
                     ProgressionBootstrap.register(this);
                     CollectionsBootstrap.register(this);
                     CommunityGoalsBootstrap.register(this);
                     gg.drak.opendonut.leaderboards.gui.LeaderboardCache.start(this);

                     String var20 = oOo0o0o0KoOK.get("general.reload-success");
                     var1x.sendMessage(var20);
                     if (var5x) {
                        ChatText.sendActionBar(var6x, var20);
                     }

                     return true;
                  }
               } else {
                  if (var4x.length > 0) {
                     if (var4x[0].equalsIgnoreCase("setcrate")) {
                        if (!var5x) {
                           var1x.sendMessage(LegacyColors.color("&cThis command can only be used by players."));
                           return true;
                        }

                        if (var4x.length != 2) {
                           var6x.sendMessage(LegacyColors.color("&cUsage: /donutsmpcore setcrate <type>"));
                           return true;
                        }

                        if (!var6x.hasPermission("donutcore.admin")) {
                           var6x.sendMessage(oOo0o0o0KoOK.get("general.no-permission"));
                           return true;
                        }

                        oOo0o0o0o0K crateType = CrateTypeRegistry.resolveRuntimeType(var4x[1]);
                        if (crateType == null) {
                           var6x.sendMessage(LegacyColors.color("&cInvalid crate type! Configured: " + CrateTypeRegistry.formatTypeList()));
                           return true;
                        }

                        KoOoOo0o0K.startSetting(var6x, crateType.getConfigKey());
                        return true;
                     }

                     if (var4x[0].equalsIgnoreCase("resetallcrates")) {
                        if (!var6x.hasPermission("donutcore.admin")) {
                           var6x.sendMessage(oOo0o0o0KoOK.get("general.no-permission"));
                           return true;
                        }

                        KoOKo0o0K.getInstance().removeAllCrates();
                        var6x.sendMessage(LegacyColors.color("&aAll crates have been reset! Locations cleared and holograms removed."));
                        return true;
                     }

                     if (var4x[0].equalsIgnoreCase("removecrate")) {
                        if (!var6x.hasPermission("donutcore.admin")) {
                           var6x.sendMessage(oOo0o0o0KoOK.get("general.no-permission"));
                           return true;
                        }

                        if (var4x.length != 2) {
                           var6x.sendMessage(LegacyColors.color("&cUsage: /donutsmpcore removecrate <type>"));
                           return true;
                        }

                        if (gg.drak.opendonut.crates.CrateAdminService.removeCrate(var4x[1])) {
                           var6x.sendMessage(LegacyColors.color("&aRemoved crate location for &f" + var4x[1].toLowerCase()));
                        } else {
                           var6x.sendMessage(LegacyColors.color("&cInvalid or unsupported crate type. Configured: " + CrateTypeRegistry.formatTypeList()));
                        }
                        return true;
                     }

                     if (var4x[0].equalsIgnoreCase("resetkeysall")) {
                        if (!var6x.hasPermission("donutcore.admin")) {
                           var6x.sendMessage(oOo0o0o0KoOK.get("general.no-permission"));
                           return true;
                        }

                        java.util.List<String> resetTypes = var4x.length >= 2 ? java.util.List.of(var4x[1].toLowerCase()) : java.util.List.of("all");
                        int affected = gg.drak.opendonut.crates.CrateAdminService.resetKeysForAllPlayers(resetTypes);
                        var6x.sendMessage(LegacyColors.color("&aReset crate keys for &f" + resetTypes.get(0) + "&a. Touched approximately &f" + affected + "&a records."));
                        return true;
                     }

                     if (var4x[0].equalsIgnoreCase("givekey")) {
                        if (!var5x) {
                           var1x.sendMessage(LegacyColors.color("&cThis command can only be used by players."));
                           return true;
                        }

                        if (var4x.length != 4) {
                           var6x.sendMessage(LegacyColors.color("&cUsage: /donutsmpcore givekey <player> <type> <amount>"));
                           var6x.sendMessage(LegacyColors.color("&7Types: &f" + CrateTypeRegistry.formatTypeList()));
                           return true;
                        }

                        if (!var6x.hasPermission("donutcore.admin")) {
                           var6x.sendMessage(oOo0o0o0KoOK.get("general.no-permission"));
                           return true;
                        }

                        Player var19x = Bukkit.getPlayer(var4x[1]);
                        if (var19x == null) {
                           var6x.sendMessage(oOo0o0o0KoOK.get("general.invalid-player"));
                           return true;
                        }

                        oOo0o0o0o0K var22 = CrateTypeRegistry.resolveRuntimeType(var4x[2]);
                        if (var22 == null) {
                           var6x.sendMessage(LegacyColors.color("&cInvalid crate type! Configured: " + CrateTypeRegistry.formatTypeList()));
                           return true;
                        }

                        int var23;
                        try {
                           var23 = Integer.parseInt(var4x[3]);
                           if (var23 <= 0) {
                              throw new Exception();
                           }
                        } catch (Exception var16x) {
                           var6x.sendMessage(LegacyColors.color("&cInvalid amount! Must be a positive number."));
                           return true;
                        }

                        KoOo0KKoOK.getInstance().addKeys(var19x, var22, var23);
                        String var10x = var22.getHologramName().replace(" ß┤ä╩Çß┤Çß┤¢ß┤ç", "");
                        String var24 = "&aYou've received " + var23 + "x " + var22.getColor() + var10x + " Key" + (var23 > 1 ? "s" : "") + "&a!";
                        var19x.sendMessage(LegacyColors.color(var24));
                        var6x.sendMessage(
                           LegacyColors.color("&aGave " + var23 + "x " + var22.getHologramName() + " &aKey" + (var23 > 1 ? "s" : "") + " to " + var19x.getName())
                        );
                        return true;
                     }
                  }

                  if (var4x.length > 0 && var4x[0].equalsIgnoreCase("addorderhanditem")) {
                     if (!var5x) {
                        var1x.sendMessage(LegacyColors.color("&cThis command can only be used by players."));
                        return true;
                     } else if (!var6x.hasPermission("donutcore.admin")) {
                        var6x.sendMessage(oOo0o0o0KoOK.get("general.no-permission"));
                        return true;
                     } else {
                        ItemStack var18x = var6x.getInventory().getItemInMainHand();
                        if (var18x.getType().isAir()) {
                           var6x.sendMessage(LegacyColors.color("&cYou must hold an item in your hand!"));
                           return true;
                        } else {
                           String var21 = Ko0oOK.getInstance().addItem(var18x);
                           if (var21 != null) {
                              var6x.sendMessage(LegacyColors.color("&fAdded hand item to the select item on the order gui"));
                           } else {
                              var6x.sendMessage(LegacyColors.color("&cFailed to add item!"));
                           }

                           return true;
                        }
                     }
                  } else if (var4x.length >= 2 && var4x[0].equalsIgnoreCase("removeorderitem")) {
                     if (var5x && !var6x.hasPermission("donutcore.admin")) {
                        var6x.sendMessage(oOo0o0o0KoOK.get("general.no-permission"));
                        return true;
                     } else {
                        String var17x = var4x[1];
                        if (Ko0oOK.getInstance().removeItem(var17x)) {
                           var1x.sendMessage(LegacyColors.color("&fRemoved order item: " + var17x));
                        } else {
                           var1x.sendMessage(LegacyColors.color("&cItem not found: " + var17x));
                        }

                        return true;
                     }
                  } else if (var4x.length == 1 && var4x[0].equalsIgnoreCase("removeorderitem")) {
                     var1x.sendMessage(LegacyColors.color("&cUsage: /donutsmpcore removeorderitem <key>"));
                     return true;
                  } else if (var4x.length >= 3 && var4x[0].equalsIgnoreCase("give")) {
                     if (var5x && !var6x.hasPermission("donutcore.admin")) {
                        var6x.sendMessage(oOo0o0o0KoOK.get("general.no-permission"));
                        return true;
                     } else {
                        Player var7x = Bukkit.getPlayer(var4x[1]);
                        if (var7x == null) {
                           var1x.sendMessage(oOo0o0o0KoOK.get("general.invalid-player"));
                           return true;
                        } else {
                           String var8x = var4x[2].toLowerCase();
                           long var9x = 259200L;
                           if (var4x.length >= 4) {
                              try {
                                 var9x = this.parseDuration(var4x[3]);
                              } catch (Exception var15x) {
                                 var1x.sendMessage(LegacyColors.color("&cInvalid duration! Use e.g. 7d, 12h, 30m"));
                                 return true;
                              }
                           }

                           long var11x = Instant.now().getEpochSecond() + var9x;
                           if (var8x.equals("amethyst-pickaxe")) {
                              ItemStack var13x = KoOoOK.createAmethystPickaxe(var11x);
                              var7x.getInventory().addItem(new ItemStack[]{var13x});
                              if (var5x) {
                                 String var14x = oOo0o0o0KoOK.get(
                                       "amethyst-tools.give.amethyst-pickaxe.sender", "&aGave Amethyst Pickaxe to %player% (expires in %duration%)"
                                    )
                                    .replace("%player%", var7x.getName())
                                    .replace("%duration%", this.formatDuration(var9x));
                                 if (!var14x.isEmpty()) {
                                    var6x.sendMessage(var14x);
                                 }
                              }

                              String var30 = oOo0o0o0KoOK.get(
                                 "amethyst-tools.give.amethyst-pickaxe.receiver", "&5You received a powerful &dAmethyst Pickaxe&5! Use it wisely!"
                              );
                              if (!var30.isEmpty()) {
                                 var7x.sendMessage(var30);
                              }
                           } else if (var8x.equals("amethyst-axe")) {
                              ItemStack var25 = Ko0o0oOoOK.createAmethystAxe(var11x);
                              var7x.getInventory().addItem(new ItemStack[]{var25});
                              if (var5x) {
                                 String var31 = oOo0o0o0KoOK.get(
                                       "amethyst-tools.give.amethyst-axe.sender", "&aGave Amethyst Axe to %player% (expires in %duration%)"
                                    )
                                    .replace("%player%", var7x.getName())
                                    .replace("%duration%", this.formatDuration(var9x));
                                 if (!var31.isEmpty()) {
                                    var6x.sendMessage(var31);
                                 }
                              }

                              String var32 = oOo0o0o0KoOK.get(
                                 "amethyst-tools.give.amethyst-axe.receiver", "&5You received a powerful &dAmethyst Axe&5! Chop wisely!"
                              );
                              if (!var32.isEmpty()) {
                                 var7x.sendMessage(var32);
                              }
                           } else if (var8x.equals("amethyst-sell-axe")) {
                              ItemStack var26 = o0oOoOo0KoOK.createAmethystSellAxe(var11x);
                              var7x.getInventory().addItem(new ItemStack[]{var26});
                              if (var5x) {
                                 String var33 = oOo0o0o0KoOK.get(
                                       "amethyst-tools.give.amethyst-sell-axe.sender", "&aGave Amethyst Sell Axe to %player% (expires in %duration%)"
                                    )
                                    .replace("%player%", var7x.getName())
                                    .replace("%duration%", this.formatDuration(var9x));
                                 if (!var33.isEmpty()) {
                                    var6x.sendMessage(var33);
                                 }
                              }

                              String var34 = oOo0o0o0KoOK.get(
                                 "amethyst-tools.give.amethyst-sell-axe.receiver", "&5You received a powerful &dAmethyst Sell Axe&5! Sell chests instantly!"
                              );
                              if (!var34.isEmpty()) {
                                 var7x.sendMessage(var34);
                              }
                           } else if (var8x.equals("amethyst-shovel")) {
                              ItemStack var27 = Ko0Ko0o0K.createAmethystShovel(var11x);
                              var7x.getInventory().addItem(new ItemStack[]{var27});
                              if (var5x) {
                                 String var35 = oOo0o0o0KoOK.get("amethyst-tools.give.amethyst-shovel.sender", "&aGave Amethyst Shovel to %player%")
                                    .replace("%player%", var7x.getName())
                                    .replace("%duration%", this.formatDuration(var9x));
                                 if (!var35.isEmpty()) {
                                    var6x.sendMessage(var35);
                                 }
                              }

                              String var36 = oOo0o0o0KoOK.get("amethyst-tools.give.amethyst-shovel.receiver", "&5You received &dAmethyst Shovel&5!");
                              if (!var36.isEmpty()) {
                                 var7x.sendMessage(var36);
                              }
                           } else if (var8x.equals("amethyst-bucket")) {
                              ItemStack var28 = Ko0o0KoOK.createAmethystBucket(var11x);
                              var7x.getInventory().addItem(new ItemStack[]{var28});
                              if (var5x) {
                                 String var37 = oOo0o0o0KoOK.get("amethyst-tools.give.amethyst-bucket.sender", "&aGave Amethyst Bucket to %player%")
                                    .replace("%player%", var7x.getName())
                                    .replace("%duration%", this.formatDuration(var9x));
                                 if (!var37.isEmpty()) {
                                    var6x.sendMessage(var37);
                                 }
                              }

                              String var38 = oOo0o0o0KoOK.get("amethyst-tools.give.amethyst-bucket.receiver", "&5You received &dAmethyst Bucket&5!");
                              if (!var38.isEmpty()) {
                                 var7x.sendMessage(var38);
                              }
                           } else {
                              if (!var8x.equals("shard-booster")) {
                                 var1x.sendMessage(
                                    LegacyColors.color(
                                       "&cInvalid tool! Available: amethyst-pickaxe, amethyst-axe, amethyst-sell-axe, amethyst-shovel, amethyst-bucket, shard-booster"
                                    )
                                 );
                                 return true;
                              }

                              ItemStack var29 = o0o0o0oOo0K.createShardBooster();
                              var7x.getInventory().addItem(new ItemStack[]{var29});
                              if (var5x) {
                                 String var39 = oOo0o0o0KoOK.get("amethyst-tools.give.shard-booster.sender", "&aGave Shard Booster to %player%")
                                    .replace("%player%", var7x.getName());
                                 if (!var39.isEmpty()) {
                                    var6x.sendMessage(var39);
                                 }
                              }

                              String var40 = oOo0o0o0KoOK.get(
                                 "amethyst-tools.give.shard-booster.receiver",
                                 "&5You received a &dShard Booster&5! Right-click to activate 4x shard production!"
                              );
                              if (!var40.isEmpty()) {
                                 var7x.sendMessage(var40);
                              }
                           }

                           return true;
                        }
                     }
                  } else {
                     if (var5x) {
                        var6x.sendMessage(LegacyColors.color("&cUsage: /donutsmpcore <reload|setcrate|removecrate|resetallcrates|resetkeysall|givekey|give|addorderhanditem|removeorderitem> ..."));
                     } else {
                        var1x.sendMessage(LegacyColors.color("&cConsole usage: /donutsmpcore <reload|give> ..."));
                     }

                     return true;
                  }
               }
            }
         );
      this.getCommand("donutsmpcore").setTabCompleter((var0, var1x, var2x, var3x) -> {
         if (!(var0 instanceof Player var4x)) {
            return Collections.emptyList();
         } else if (!var4x.hasPermission("donutcore.admin")) {
            return Collections.emptyList();
         } else {
            ArrayList var5x = new ArrayList();
            if (var3x.length == 1) {
               List<String> var6x = List.of("reload", "setcrate", "removecrate", "resetallcrates", "resetkeysall", "givekey", "give", "addorderhanditem", "removeorderitem");
               String var7x = var3x[0].toLowerCase();

               for (String var9x : var6x) {
                  if (var9x.startsWith(var7x)) {
                     var5x.add(var9x);
                  }
               }
            } else if (var3x.length == 2) {
               if (var3x[0].equalsIgnoreCase("setcrate") || var3x[0].equalsIgnoreCase("removecrate") || var3x[0].equalsIgnoreCase("resetkeysall")) {
                  if (var3x[0].equalsIgnoreCase("resetkeysall") && "all".startsWith(var3x[1].toLowerCase())) {
                     var5x.add("all");
                  }
                  for (String var10x : CrateTypeRegistry.getConfiguredTypes()) {
                     if (var10x.startsWith(var3x[1].toLowerCase())) {
                        var5x.add(var10x);
                     }
                  }
               } else if (!var3x[0].equalsIgnoreCase("givekey") && !var3x[0].equalsIgnoreCase("give")) {
                  if (var3x[0].equalsIgnoreCase("removeorderitem")) {
                     String var13x = var3x[1].toLowerCase();

                     for (String var22 : Ko0oOK.getInstance().getItemKeys()) {
                        if (var22.toLowerCase().startsWith(var13x)) {
                           var5x.add(var22);
                        }
                     }
                  }
               } else {
                  for (Player var17x : Bukkit.getOnlinePlayers()) {
                     String var21 = var17x.getName();
                     if (var21.toLowerCase().startsWith(var3x[1].toLowerCase())) {
                        var5x.add(var21);
                     }
                  }
               }
            } else if (var3x.length == 3) {
               if (var3x[0].equalsIgnoreCase("give")) {
                  List<String> var14x = List.of("amethyst-pickaxe", "amethyst-axe", "amethyst-sell-axe", "amethyst-shovel", "amethyst-bucket", "shard-booster");
                  String var19x = var3x[2].toLowerCase();

                  for (String var25 : var14x) {
                     if (var25.startsWith(var19x)) {
                        var5x.add(var25);
                     }
                  }
               } else if (var3x[0].equalsIgnoreCase("givekey")) {
                  for (String var10x : CrateTypeRegistry.getConfiguredTypes()) {
                     if (var10x.startsWith(var3x[2].toLowerCase())) {
                        var5x.add(var10x);
                     }
                  }
               }
            } else if (var3x.length == 4 && var3x[0].equalsIgnoreCase("givekey")) {
               var5x.addAll(List.of("1", "5", "10", "32", "64"));
            } else if (var3x.length == 4 && var3x[0].equalsIgnoreCase("give")) {
               String var15x = var3x[2].toLowerCase();
               if (!var15x.equals("shard-booster")) {
                  var5x.addAll(List.of("1d", "3d", "7d", "30d", "permanent"));
               }
            }

            return var5x;
         }
      });
      o0o0KoOoOK.getInstance().loadAll();
      Ko0oOK.getInstance();
      this.getServer().getPluginManager().registerEvents(new RtpZoneListener(), this);
      this.getServer().getPluginManager().registerEvents(new o0KKo0o0K(legacy()), this);
      this.getCommand("rtpzone").setExecutor(new o0oOoOoOo0K());
      this.getServer().getPluginManager().registerEvents(new o0KKKKoOK(legacy()), this);
      if (this.getConfig().getBoolean("first-join-rtp.enabled", false)) {
         this.getServer().getPluginManager().registerEvents(new o0oOo0KoOoOK(), this);
         this.getLogger().info("[RTP] First-join RTP enabled");
      }

      if (this.getConfig().getBoolean("respawn-rtp.enabled", false)) {
         this.respawnRTPPool = new o0Ko0KoOK(legacy());
         this.respawnRTPPool.start();
         this.getServer().getPluginManager().registerEvents(new oOKo0KoOK(this.respawnRTPPool), this);
         this.getLogger().info("[RTP] Respawn RTP enabled (pool-backed, instant)");
      }

      this.getServer().getPluginManager().registerEvents(new Ko0Ko0o0K(), this);
      this.getServer().getPluginManager().registerEvents(new Ko0o0KoOK(), this);
      this.getServer().getPluginManager().registerEvents(new Ko0o0oOoOK(), this);
      if (this.isFeatureEnabled("features.shards-enabled")) {
         this.getServer().getPluginManager().registerEvents(new o0o0o0oOo0K(), this);
      }

      if (this.isFeatureEnabled("features.chat-hover-enabled")) {
         this.getServer().getPluginManager().registerEvents(new ChatHoverListener(), this);
      }

      MsgCommand var5 = new MsgCommand();
      if (this.getCommand("msg") != null) {
         this.getCommand("msg").setExecutor(var5);
         this.getCommand("msg").setTabCompleter(var5);
      }

      if (this.getCommand("reply") != null) {
         this.getCommand("reply").setExecutor(var5);
      }

      ChatPromptManager.register(this);
      CrateAdminCommand crateAdminCommand = new CrateAdminCommand();
      if (this.getCommand("crateadmin") != null) {
         this.getCommand("crateadmin").setExecutor(crateAdminCommand);
         this.getCommand("crateadmin").setTabCompleter(crateAdminCommand);
      }
      if (this.getCommand("crateeditor") != null) {
         this.getCommand("crateeditor").setExecutor(crateAdminCommand);
         this.getCommand("crateeditor").setTabCompleter(crateAdminCommand);
      }
      ShopEditorCommand shopEditorCommand = new ShopEditorCommand();
      if (this.getCommand("shopeditor") != null) {
         this.getCommand("shopeditor").setExecutor(shopEditorCommand);
         this.getCommand("shopeditor").setTabCompleter(shopEditorCommand);
      }
      this.getServer().getPluginManager().registerEvents(new CrateEditorListener(), this);
      this.getServer().getPluginManager().registerEvents(new ShopEditorListener(), this);
      this.getServer().getPluginManager().registerEvents(new VirtualShopGuiListener(), this);

      ShopAddHandItemCommand shopAddHandItemCommand = new ShopAddHandItemCommand();
      this.getCommand("shopaddhanditem").setExecutor(shopAddHandItemCommand);
      this.getCommand("shopaddhanditem").setTabCompleter(shopAddHandItemCommand);
      if (this.isFeatureEnabled("features.shop-enabled")) {
         this.getCommand("shop").setExecutor(new VirtualShopCommand());
         if (this.isFeatureEnabled("features.shards-enabled")) {
            this.getCommand("shardshop").setExecutor((sender, command, label, args) -> {
               if (!(sender instanceof Player player)) {
                  sender.sendMessage("Only players!");
                  return true;
               }
               VirtualShop shop = VirtualShopRegistry.get().shop("shardshop");
               if (shop == null) {
                  player.sendMessage(LegacyColors.color("#FF5555Shard shop is not configured."));
                  return true;
               }
               CentralShopMenu.openShop(player, shop, 1);
               return true;
            });
         } else {
            CommandSupport.bindDisabled(this, "shardshop", "shards-shop", "shardstore", "ss");
         }
      } else {
         CommandSupport.bindDisabled(this, "shop", "shardshop", "shards-shop", "shardstore", "ss");
      }

      if (this.isFeatureEnabled("features.auction-enabled")) {
         this.getCommand("ah").setExecutor((var0, var1x, var2x, var3x) -> {
            if (!(var0 instanceof Player var4x)) {
               var0.sendMessage("┬ºcOnly players can use this command!");
               return true;
            } else if (var3x.length == 2 && var3x[0].equalsIgnoreCase("sell")) {
               ItemStack var5x = var4x.getInventory().getItemInMainHand();
               if (var5x.getType().isAir()) {
                  var4x.sendMessage(LegacyColors.color("&cYou must hold an item."));
                  return true;
               } else {
                  double var6x;
                  try {
                     var6x = ChatText.parseFormattedPrice(var3x[1]);
                     if (var6x <= 0.0) {
                        var4x.sendMessage(LegacyColors.color("&cPrice must be greater than 0!"));
                        return true;
                     }
                  } catch (NumberFormatException var9x) {
                     var4x.sendMessage(LegacyColors.color("&cInvalid price format! Try: 500, 1k, 50M"));
                     return true;
                  }

                  ItemStack var8x = var5x.clone();
                  var4x.closeInventory();
                  new oOKo0o0KoOK(var4x, var8x, var6x, new KoOo0o0K(var4x), false).open();
                  return true;
               }
            } else {
               new KoOo0o0K(var4x).open();
               return true;
            }
         });
      }

      if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
         new oOKo0o0o0K().register();
         List var6;
         if (this.getConfig().isList("placeholderapi.auto-install-expansions")) {
            var6 = this.getConfig().getStringList("placeholderapi.auto-install-expansions");
         } else {
            var6 = Arrays.asList("Vault", "Player", "Statistic");
         }

         if (!var6.isEmpty()) {
            new KKKKo0K(legacy(), var6).scheduleInstall();
         }
      }

      if (this.isFeatureEnabled("features.teams-enabled")) {
         KKKoOoOoOK.getInstance();
         KKKoOoOoOK.getInstance().loadAllTeams();
         this.getCommand("team").setExecutor(new o0o0K());
         this.getCommand("team").setTabCompleter(new o0o0K());
         OpenDonutAPI.register(new TeamManagerWrapper(KKKoOoOoOK.getInstance()));
         this.getLogger().info("[API] DonutSMPCore API registered successfully.");
      } else {
         CommandSupport.bindDisabled(this, "team", "t", "teams");
      }

      if (this.isFeatureEnabled("features.auction-enabled")) {
         this.getCommand("auction").setExecutor(this.getCommand("ah").getExecutor());
         this.getCommand("auctionhouse").setExecutor(this.getCommand("ah").getExecutor());
      } else {
         CommandSupport.bindDisabled(this, "ah", "auction", "auctionhouse");
      }

      o0Ko0K.load();
      this.getCommand("spawn").setExecutor((var0, var1x, var2x, var3x) -> {
         if (var0 instanceof Player var4x) {
            if (var3x.length == 0) {
               new o0oOoOK(var4x, 0).open();
               return true;
            }

            if (var3x.length > 1) {
               var4x.sendMessage(ChatColor.RED + "Usage: /spawn [spawn-id]");
               return true;
            }

            final int spawnId;
            try {
               spawnId = Integer.parseInt(var3x[0]);
            } catch (NumberFormatException exception) {
               var4x.sendMessage(ChatColor.RED + "Spawn ID must be a number.");
               return true;
            }

            KKo0K spawn = o0Ko0K.getSpawn(spawnId);
            if (spawn == null) {
               var4x.sendMessage(ChatColor.RED + "That spawn does not exist.");
               return true;
            }

            new Ko0Ko0KoOK(var4x, spawn).start();
            return true;
         } else {
            var0.sendMessage("Only players!");
            return true;
         }
      });
      if (this.isFeatureEnabled("features.sell-enabled")) {
         this.getCommand("sell").setExecutor(new o0o0oOoOK());
         this.getServer().getPluginManager().registerEvents(new o0o0oOo0o0K(), this);
         this.getServer().getPluginManager().registerEvents(new SellAxeSellMultiListener(), this);
         this.getCommand("sellmulti").setExecutor((var0, var1x, var2x, var3x) -> {
            if (var0 instanceof Player var4x) {
               new KoOKo0K(var4x).open();
               return true;
            } else {
               var0.sendMessage("Only players!");
               return true;
            }
         });
         CommandSupport.bind(this, "sellhistory", new SellHistoryCommand());
      } else {
         CommandSupport.bindDisabled(this, "sell", "sellmulti", "sellhistory");
      }

      if (this.getCommand("shardshop") != null) {
         this.getCommand("shardshop").setExecutor((var1x, var2x, var3x, var4x) -> {
            if (!(var1x instanceof Player var5x)) {
               var1x.sendMessage("Only players!");
               return true;
            } else if (!this.getConfig().getBoolean("features.shards-enabled", true)) {
               ChatText.sendActionBarAndChat(var5x, "&cShards feature is currently disabled.");
               return true;
            } else if (!this.getConfig().getBoolean("features.shop-enabled", true)) {
               ChatText.sendActionBarAndChat(var5x, "&cShop is currently disabled.");
               return true;
            } else if (!this.getConfig().getBoolean("features.shardshop-direct", true)) {
               ChatText.sendActionBarAndChat(var5x, "&cDirect shard shop access is disabled. Use /shop instead.");
               return true;
            } else {
               VirtualShop shop = VirtualShopRegistry.get().shop("shardshop");
               if (shop == null) {
                  var5x.sendMessage(LegacyColors.color("#FF5555Shard shop is not configured."));
                  return true;
               }
               CentralShopMenu.openShop(var5x, shop, 1);
               return true;
            }
         });
      }

      if (this.isFeatureEnabled("features.worth-enabled")) {
         this.getCommand("worth").setExecutor((var0, var1x, var2x, var3x) -> {
            if (var0 instanceof Player var4x) {
               new o0o0o0o0KoOK(var4x, 0).open();
               return true;
            } else {
               var0.sendMessage(ChatColor.RED + "Only players can use this command!");
               return true;
            }
         });
      } else {
         CommandSupport.bindDisabled(this, "worth");
      }

      KKKoOoOK.getInstance().registerCommand("rules", (var0, var1x, var2x, var3x) -> {
         if (var0 instanceof Player var4x) {
            new oOKKoOoOoOK(var4x).open();
            return true;
         } else {
            var0.sendMessage(ChatColor.RED + "Only players can use this command!");
            return true;
         }
      });
      if (this.isFeatureEnabled("features.leaderboards-enabled")) {
         gg.drak.opendonut.leaderboards.gui.LeaderboardGuiBootstrap.ensureRegistered(this);
         this.getCommand("leaderboards").setExecutor((var0, var1x, var2x, var3x) -> {
            if (var0 instanceof Player var4x) {
               new gg.drak.opendonut.leaderboards.gui.LeaderboardsHubGui(var4x).open();
               return true;
            } else {
               var0.sendMessage(ChatColor.RED + "Only players can use this command!");
               return true;
            }
         });
      } else {
         CommandSupport.bindDisabled(this, "leaderboards");
      }

      KKKoOoOK.getInstance().registerCommand("settings", (var0, var1x, var2x, var3x) -> {
         if (var0 instanceof Player var4x) {
            new oOo0Ko0K(var4x).open();
            return true;
         } else {
            var0.sendMessage("Only players can use this command!");
            return true;
         }
      });
      oOoOoOoOK.init();
      if (this.isFeatureEnabled("features.respawn-kit-enabled")) {
         this.getServer().getPluginManager().registerEvents(new o0oOKo0K(), this);
         this.getServer().getPluginManager().registerEvents(new ChainmailRespawnListener(), this);
      } else {
         this.getServer().getPluginManager().registerEvents(new RespawnKitStripListener(), this);
         this.getLogger().info("Respawn kit disabled via features.respawn-kit-enabled");
      }
      this.getServer().getPluginManager().registerEvents(new GuiFilterDirectionListener(), this);
      this.getServer().getPluginManager().registerEvents(new BatPhantomMembraneListener(), this);
      this.getServer().getPluginManager().registerEvents(new RuntimeGuiShellListener(), this);
      this.getServer().getPluginManager().registerEvents(new SellGuiFillerGuardListener(), this);
      if (this.isFeatureEnabled("features.orders-enabled")) {
         this.getCommand("order").setExecutor((var0, var1x, var2x, var3x) -> {
            if (var0 instanceof Player var4x) {
               oOKoOoOK var5x = oOKoOoOK.getInstance();
               var5x.runAsync(() -> {
                  o0o0KoOoOK.getInstance().refreshFromDatabase();
                  var5x.runAtEntity(var4x, () -> {
                     if (var4x.isOnline()) {
                        new Ko0oOoOo0K(var4x, 1).open();
                     }
                  });
               });
               return true;
            } else {
               return true;
            }
         });
      } else {
         CommandSupport.bindDisabled(this, "order", "orders");
      }

      if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
         new oOo0oOKKoOK(legacy()).register();
      }

      if (this.isFeatureEnabled("features.leaderboard-ranks-enabled")) {
         this.leaderboardRankManager = new LeaderboardRankManager(this);
         this.leaderboardRankManager.start();
      }

      o0o0KoOoOK.getInstance();
      new o0KoOoOo0K(legacy());
      Ko0oOKKoOK.initTable();
      KKKoOoOK.getInstance().registerCommand("advent", new oOoOoOKo0K());
      oOKoOoOK.getInstance().runLater(() -> KoOKo0o0K.getInstance().load(), 1L);
      this.getServer().getPluginManager().registerEvents(new KoOo0oOoOK(legacy()), this);
      this.getServer().getPluginManager().registerEvents(new oOoOK(), this);
      this.getServer().getPluginManager().registerEvents(new o0KKoOo0K(), this);
      for (String crateType : CrateTypeRegistry.getConfiguredTypes()) {
         CrateRewardConfig.getOrCreate(crateType);
      }
      this.getCommand("setspawn").setExecutor(new KoOKKKoOK());
      this.getCommand("donutcorewand").setExecutor(new KoOKKKoOK());
      oOo0KoOo0K var16 = new oOo0KoOo0K();
      KKKoOoOK.getInstance().registerCommand("warp", var16, var16);
      if (PacketEvents.getAPI() == null) {
         this.getLogger().severe("[PacketEvents] API unavailable. Install the PacketEvents plugin on the server.");
         this.getServer().getPluginManager().disablePlugin(this);
         return;
      }

      try {
         this.getLogger().info("[PacketEvents] Detected server version: " + PacketEvents.getAPI().getServerManager().getVersion());
      } catch (Throwable var11) {
      }

      this.registerPacketListener(new oOKKKoOK());
      this.registerPacketListener(new oOo0KoOoOK(this));
      this.registerPacketListener(new o0o0oOKoOoOK());
      if (this.isFeatureEnabled("features.worth-enabled")) {
         this.registerPacketListener(new oOo0KKoOoOK());
         this.getServer().getPluginManager().registerEvents(new KKo0oOo0K(), this);
      }

      this.registerPacketListener(new oOo0o0K());
      this.registerPacketListener(new Ko0oOo0K());
      if (this.getConfig().getBoolean("anti-health-indicator.enabled", true)) {
         this.antiHealthIndicator = new o0o0oOo0oOK(legacy());
      }

      this.borderBridgeManager = new o0Ko0KoOoOK(legacy());
      this.borderBridgeManager.register();
      if (this.getConfig().getBoolean("billford-npc.enabled", true)) {
         try {
            this.billfordNPCManager = new o0oOKoOo0K(legacy());
            this.billfordNPCManager.start();
            KKKoOoOK.getInstance().registerCommand("spawnbillfordnpc", new oOKoOKKoOK(K.SPAWN, this.billfordNPCManager));
            KKKoOoOK.getInstance().registerCommand("removebillfordnpc", new oOKoOKKoOK(K.REMOVE, this.billfordNPCManager));
         } catch (Throwable billfordFailure) {
            this.billfordNPCManager = null;
            this.getLogger().severe("[BillfordNPC] Failed to start — continuing without Billford NPC.");
            this.getLogger().severe("[BillfordNPC] " + billfordFailure);
            billfordFailure.printStackTrace();
         }
      }

      this.getServer().getPluginManager().registerEvents(new o0KoOo0K(), this);
      KKKo0K.load();
      oOo0KKoOK.load();
      o0o0o0Ko0K.load();
      skido.oOKoOoOo0K.load();
      o0oOKKoOK donutWg = new o0oOKKoOK();
      CommandSupport.bind(this, "donutwg", donutWg, donutWg);
      this.getServer().getPluginManager().registerEvents(donutWg, this);
      Economy var7 = this.getEconomy();
      if (var7 != null) {
         this.initEconomyFeatures(var7);
      } else {
         this.getLogger().warning("[Economy] No economy detected at startup. Will retry in 5 seconds...");
         oOKoOoOK.getInstance()
            .runLater(
               () -> {
                  Economy var1x = null;

                  try {
                     RegisteredServiceProvider var2x = this.getServer().getServicesManager().getRegistration(Economy.class);
                     if (var2x != null) {
                        var1x = (Economy)var2x.getProvider();
                     }
                  } catch (Exception var3x) {
                  }

                  if (var1x != null) {
                     this.economy = var1x;
                     this.getLogger().info("[Economy] Found economy provider on retry: " + var1x.getName());
                     this.initEconomyFeatures(var1x);
                  } else if (this.getConfig().getBoolean("economy.enabled", true)) {
                     DonutEconomy var4x = new DonutEconomy();
                     this.getServer().getServicesManager().register(Economy.class, var4x, this, ServicePriority.Normal);
                     this.economy = var4x;
                     this.getServer().getPluginManager().registerEvents(new KoOoOKoOK(), this);
                     this.getLogger().info("[Economy] DonutEconomy enabled as fallback (no external economy found after retry).");
                     this.initEconomyFeatures(var4x);
                  } else {
                     this.getLogger()
                        .severe(
                           "[Economy] No economy provider found after retry! Leaderboards, baltop, and economy commands are DISABLED. Install an economy plugin (EssentialsX, CMI) or set economy.enabled: true in config.yml"
                        );
                  }
               },
               100L
            );
      }

      KKo0o0o0K var8 = new KKo0o0o0K();
      if (this.getCommand("leaderboard") != null) {
         this.getCommand("leaderboard").setExecutor(var8);
         this.getCommand("leaderboard").setTabCompleter(var8);
      }

      o0o0o0KoOK.reloadConfig();
      o0o0o0KoOK.getInstance().loadFromDatabase();
      o0o0o0KoOK.getInstance().startGlobalUpdater();
      if (this.isFeatureEnabled("features.afk-zones-enabled")) {
         this.getCommand("afkzonewand").setExecutor(new oOoOKKKoOK());
      }

      if (this.isFeatureEnabled("features.shards-enabled")) {
         KoOKKoOoOK.getInstance().load();
      }

      if (this.isFeatureEnabled("features.crates-enabled")) {
         KoOo0KKoOK.getInstance();
         this.getCommand("cratekeys").setExecutor(new o0o0oOoOo0K());
         this.getCommand("cratekeys").setTabCompleter(new o0o0oOoOo0K());
         this.getCommand("resetcratesall").setExecutor(new o0KoOo0oOK());
         CommandSupport.bind(this, "crates", new CratesCommand());
      } else {
         CommandSupport.bindDisabled(this, "cratekeys", "crates", "resetcratesall");
      }

      this.getServer().getPluginManager().registerEvents(new o0o0oOK(), this);
      KKKoOoOK.getInstance().registerCommand("media", new KoOo0o0o0K());
      KKKoOoOK.getInstance().registerCommand("kill", new KoOoOoOoOK(), new KoOoOoOoOK());
      KKKoOoOK.getInstance().registerCommand("ping", new o0o0KKoOK(), new o0o0KKoOK());
      StaffCommands.register(this);
      WorkbenchCommands.register(this);
      if (!this.isFeatureEnabled("features.workbenches-enabled")) {
         CommandSupport.bindDisabled(this, 
            "workbench", "workbenches", "craft", "anvil", "stonecutter", "smith", "smithing",
            "grindstone", "loom", "cartography", "enchanting", "etable"
         );
      }
      DonutDbCommand donutDbCommand = new DonutDbCommand();
      CommandSupport.bind(this, "donutdb", donutDbCommand, donutDbCommand);
      ClaimsBootstrap.register(this);
      gg.drak.opendonut.stats.StatsRegistry.start(this);
      ProgressionBootstrap.register(this);
      CollectionsBootstrap.register(this);
      CommunityGoalsBootstrap.register(this);
      RecipesBootstrap.register(this);
      ServerSettingsBootstrap.register(this);
      BackCommands.register(this);
      this.inventoryBackupService = InventoryBackupBootstrap.register(this);
      CmiHomesBootstrap.register(this);
      this.getServer().getPluginManager().registerEvents(new DoubleJumpListener(this), this);
      TagCommands.register(this);
      TrashCommands.register(this);
      EnderChestCommands.register(this);
      RepairCommands.register(this);
      RenameCommands.register(this);
      EnchantCommands.register(this);
      AliasCommands.register(this);
      DisplayBootstrap.register(this);
      CreditsBootstrap.register(this);
      KarmaBootstrap.register(this);
      AfkBootstrap.register(this);
      StreamBootstrap.register(this);
      PlaytimeBootstrap.register(this);
      gg.drak.opendonut.leaderboards.gui.LeaderboardCache.start(this);
      StoreBootstrap.register(this);
      GuideBootstrap.register(this);
      WitherToggleBootstrap.register(this);
      ExplosionToggleBootstrap.register(this);
      PacifismBootstrap.register(this);
      this.getCommand("wipe").setExecutor(new o0oOo0Ko0K());
      this.getCommand("wipe").setTabCompleter(new o0oOo0Ko0K());
      o0oOoOo0K var9 = new o0oOoOo0K();
      if (this.getCommand("spawnstash") != null) {
         this.getCommand("spawnstash").setExecutor(var9);
      }

      if (this.getCommand("unspawnstash") != null) {
         this.getCommand("unspawnstash").setExecutor(var9);
      }

      oOKoOKoOK.getInstance();
      if (this.getCommand("reports") != null) {
         this.getCommand("reports").setExecutor(new KKKoOK());
      }

      if (this.getCommand("seereports") != null) {
         this.getCommand("seereports").setExecutor(new o0oOoOKKoOK());
      }

      KKKoOoOK.getInstance().registerCommand("findplayer", new oOKK(), new oOKK());
      if (this.isFeatureEnabled("features.profile-enabled")) {
         oOo0o0Ko0K var17 = new oOo0o0Ko0K();
         this.getCommand("profile").setExecutor(var17);
         this.getCommand("profile").setTabCompleter(var17);
      } else {
         CommandSupport.bindDisabled(this, "profile", "playerprofile");
      }

      if (this.isFeatureEnabled("features.shards-enabled")) {
         Ko0oOoOK.getInstance();
         KoOo0o0KoOK.getInstance();
      }

      this.getServer().getPluginManager().registerEvents(new o0o0KoOK(), this);
      this.getServer().getPluginManager().registerEvents(new o0o0Ko0oOK(), this);
      this.getServer().getPluginManager().registerEvents(new oOoOo0oOo0K(), this);
      this.getServer().getPluginManager().registerEvents(new KKoOKKoOK(), this);
      this.getServer().getPluginManager().registerEvents(new o0o0oOKKoOK(), this);
      if (this.isFeatureEnabled("features.shards-enabled")) {
         KoOKo0KoOK var18 = new KoOKo0KoOK();
         this.getCommand("shards").setExecutor(var18);
         this.getCommand("shards").setTabCompleter(var18);
      } else {
         CommandSupport.bindDisabled(this, "shards", "shardshop");
      }

      Ko0o0KoOoOK.getInstance().reload();
      if (this.isFeatureEnabled("features.worth-enabled")) {
         WorthReflectionCompat.ensureInitialized(this.getLogger());
         this.getServer().getPluginManager().registerEvents(new o0KoOKoOK(), this);
      }

      if (this.isFeatureEnabled("features.duels-enabled")) {
         oOKo0oOo0K.getInstance();
         KKKKoOK.getInstance();
         oOKKo0KoOK var19 = new oOKKo0KoOK();
         this.getCommand("queue").setExecutor(var19);
         this.getCommand("queue").setExecutor(new oOKKo0KoOK());
         KKoOKoOK var10 = new KKoOKoOK();
         this.getCommand("duel").setExecutor(var10);
         this.getCommand("duel").setTabCompleter(var10);
         this.getCommand("leave").setExecutor(new DuelLeaveCommand());
         this.getServer().getPluginManager().registerEvents(new DuelEventListener(), this);
         gg.drak.opendonut.duels.DuelBootstrap.register(this);
      } else {
         CommandSupport.bindDisabled(this, "duel", "duels", "leave", "queue");
      }

      if (this.getConfig().getBoolean("features.enderchest-enabled", false)) {
         this.getServer().getPluginManager().registerEvents(new KoOKoOK(), this);
         this.getLogger().info("[DonutEnderChest] Expanded ender chest (54 slots) enabled!");
      }
   }

   private void initEconomyFeatures(Economy var1) {
      if (!this.economyFeaturesInitialized) {
         this.economyFeaturesInitialized = true;
         if (var1 instanceof DonutEconomy var2) {
            var2.startLeaderboardUpdates();
         }

         new KoOoOo0oOK(var1).startUpdates();
         KKo0oOK.init();
         if (this.getCommand("baltop") != null) {
            KKKoOoOK.getInstance().registerCommand("baltop", new o0KK());
         }

         o0Ko0o0o0K var3 = new o0Ko0o0o0K();
         if (this.getCommand("balance") != null) {
            this.getCommand("balance").setExecutor(var3);
            this.getCommand("balance").setTabCompleter(var3);
         }

         if (this.getCommand("pay") != null) {
            this.getCommand("pay").setExecutor(var3);
            this.getCommand("pay").setTabCompleter(var3);
         }

         if (this.getCommand("eco") != null) {
            this.getCommand("eco").setExecutor(var3);
            this.getCommand("eco").setTabCompleter(var3);
         }

         if (this.isFeatureEnabled("features.leaderboards-enabled")) {
            this.leaderboardHologramManager = new o0KoOKoOoOK(legacy(), var1);
            this.getLogger().info("[LeaderboardHologram] Leaderboard hologram system initialized!");
         }

         this.getLogger().info("[Economy] Economy features initialized with provider: " + var1.getName());
      }
   }

   private boolean setupEconomy() {
      if (this.getServer().getPluginManager().getPlugin("Vault") == null) {
         this.getLogger().severe("Vault not found! Economy features disabled.");
         return false;
      } else {
         if (this.getConfig().getBoolean("economy.enabled", false)) {
            DonutEconomy var1 = new DonutEconomy();
            this.getServer().getServicesManager().register(Economy.class, var1, this, ServicePriority.Highest);
            this.economy = var1;
            this.getServer().getPluginManager().registerEvents(new KoOoOKoOK(), this);
            this.getLogger().info("[Economy] DonutEconomy enabled as primary provider (shared MySQL).");
         } else {
            RegisteredServiceProvider var2 = this.getServer().getServicesManager().getRegistration(Economy.class);
            if (var2 == null) {
               this.getLogger().severe("[Economy] No economy provider found! Set economy.enabled: true in config.yml or install an economy plugin.");
               return false;
            }

            this.economy = (Economy)var2.getProvider();
            this.getLogger().info("[Economy] Using external economy provider: " + this.economy.getName());
         }

         o0Ko0o0o0K var3 = new o0Ko0o0o0K();
         this.getCommand("balance").setExecutor(var3);
         this.getCommand("balance").setTabCompleter(var3);
         this.getCommand("pay").setExecutor(var3);
         this.getCommand("pay").setTabCompleter(var3);
         this.getCommand("eco").setExecutor(var3);
         this.getCommand("eco").setTabCompleter(var3);
         return true;
      }
   }

   public Economy getEconomy() {
      return this.economy;
   }

   private long parseDuration(String var1) {
      var1 = var1.toLowerCase();
      if (!var1.equals("permanent") && !var1.equals("perm") && !var1.equals("forever")) {
         long var2 = 0L;
         StringBuilder var4 = new StringBuilder();

         for (char var8 : var1.toCharArray()) {
            if (Character.isDigit(var8)) {
               var4.append(var8);
            } else {
               if (var4.length() == 0) {
                  throw new IllegalArgumentException();
               }

               long var9 = Long.parseLong(var4.toString());

               var2 = switch (var8) {
                  case 'd' -> var9 * 86400L;
                  case 'h' -> var9 * 3600L;
                  case 'm' -> var9 * 60L;
                  case 's' -> var9;
                  default -> throw new IllegalArgumentException();
               };
               var4 = new StringBuilder();
            }
         }

         return var2;
      } else {
         return 3153600000L;
      }
   }

   public o0o0oOo0oOK getAntiHealthIndicator() {
      return this.antiHealthIndicator;
   }

   public String formatDuration(long var1) {
      if (var1 >= 3153600000L) {
         return "Permanent";
      } else {
         long var3 = var1 / 86400L;
         var1 %= 86400L;
         long var5 = var1 / 3600L;
         var1 %= 3600L;
         long var7 = var1 / 60L;
         StringBuilder var9 = new StringBuilder();
         if (var3 > 0L) {
            var9.append(var3).append("d ");
         }

         if (var5 > 0L) {
            var9.append(var5).append("h ");
         }

         if (var7 > 0L) {
            var9.append(var7).append("m");
         }

         return var9.toString().trim();
      }
   }

   private void registerPacketListener(PacketListenerAbstract listener) {
      PacketListenerCommon guarded = new PluginGuardedPacketListener(this, listener);
      PacketListenerCommon registered = PacketEvents.getAPI().getEventManager().registerListener(guarded);
      this.packetListeners.add(registered != null ? registered : guarded);
   }

   private void unregisterPacketListeners() {
      try {
         if (PacketEvents.getAPI() == null) {
            this.packetListeners.clear();
            return;
         }

         for (PacketListenerCommon listener : this.packetListeners) {
            try {
               PacketEvents.getAPI().getEventManager().unregisterListener(listener);
            } catch (Throwable ignored) {
            }
         }
      } catch (Throwable ignored) {
      } finally {
         this.packetListeners.clear();
      }
   }

   @Override
   public void onBaseDisable() {
      try {
         gg.drak.opendonut.stats.StatsRegistry registry = gg.drak.opendonut.stats.StatsRegistry.get();
         if (registry != null) {
            registry.saveDirty();
         }
         ProgressionService progression = ProgressionService.getInstance();
         if (progression != null) {
            progression.saveDirtyPlayers();
         }
      } catch (Throwable ignored) {
      }

      try {
         gg.drak.opendonut.afk.AfkService afk = gg.drak.opendonut.afk.AfkService.getInstance();
         if (afk != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
               afk.unloadPlayer(player);
            }
         }
      } catch (Throwable ignored) {
      }

      // Stop leaderboard refreshes before closing the database. Their own
      // executor is separate from Bukkit's task scheduler.
      gg.drak.opendonut.stats.StatsRegistry.resetForPluginReload();
      gg.drak.opendonut.leaderboards.gui.LeaderboardCache.resetForPluginReload();

      // PlugMan may re-enable the same plugin instance. Clear lifecycle guards
      // before Bukkit unregisters listeners so every bootstrap registers its
      // listeners again on the next enable.
      AfkBootstrap.resetForPluginReload();
      ClaimsBootstrap.resetForPluginReload();
      CollectionsBootstrap.resetForPluginReload();
      CommunityGoalsBootstrap.resetForPluginReload();
      ExplosionToggleBootstrap.resetForPluginReload();
      KarmaBootstrap.resetForPluginReload();
      PacifismBootstrap.resetForPluginReload();
      RecipesBootstrap.resetForPluginReload();
      WitherToggleBootstrap.resetForPluginReload();
      ProgressionBootstrap.resetForPluginReload();
      LeaderboardGuiBootstrap.resetForPluginReload();
      YamlMenuBootstrap.resetForPluginReload();

      try {
         StaffInventorySyncService service = StaffInventorySyncService.getInstance();
         if (service != null) {
            service.shutdown();
         }
      } catch (Throwable ignored) {
      }

      CommandSupport.unregisterPluginCommands(this);
      // Unregister before closing the classloader JAR so PacketEvents cannot call into a closed ZipFile.
      this.unregisterPacketListeners();
      try {
         RotationScheduler.get().stop();
         VirtualShopRegistry.get().saveState();
         ShopAliasCommands.get().unregisterAll();
      } catch (Throwable ignored) {
      }
      if (this.antiHealthIndicator != null) {
         try {
            this.antiHealthIndicator.shutdown();
         } catch (Throwable ignored) {
         }
         this.antiHealthIndicator = null;
      }

      try {
         if (this.inventoryBackupService != null) {
            this.inventoryBackupService.shutdown();
         }
      } catch (Throwable ignored) {
      }

      try {
         if (this.respawnRTPPool != null) {
            this.respawnRTPPool.stop();
         }
      } catch (Throwable var27) {
      }

      OpenDonutAPI.unregister();

      try {
         MsgManager.setDispatcher(null);
      } catch (Throwable var26) {
      }

      boolean var1 = o0KoOo0o0K.isInitialized();
      if (var1) {
         try {
            oOKo0o0K.getInstance().shutdown();
         } catch (Exception var25) {
         }

         try {
            KKKoOoOoOK.getInstance().saveAllTeams();
         } catch (Exception var24) {
         }

         try {
            oOoOoOKoOoOK.saveSync();
         } catch (Exception var23) {
         }

         try {
            o0Ko0K.save();
         } catch (Exception var22) {
         }

         try {
            o0o0KKoOoOK.getInstance().save();
         } catch (Exception var21) {
         }

         try {
            o0o0KoOoOK.getInstance().saveAll();
         } catch (Exception var20) {
         }

         try {
            KKoOK.getInstance().saveAll();
         } catch (Exception var19) {
         }

         try {
            o0oOKo0oOK.getInstance().save();
         } catch (Exception var18) {
         }

         try {
            KoOKo0o0K.getInstance().shutdown();
         } catch (Exception var17) {
         }

         try {
            KoOKo0o0K.getInstance().save();
         } catch (Exception var16) {
         }

         if (this.isFeatureEnabled("features.shards-enabled")) {
            try {
               KoOKKoOoOK.getInstance().save();
            } catch (Exception var15) {
            }

            try {
               oOo0Ko0KoOK.getInstance().cleanup();
            } catch (Exception var14) {
            }

            Ko0oOoOK.shutdownIfInitialized();
         }

         try {
            KKo0o0K.getInstance().saveAll();
         } catch (Exception var13) {
         }

         try {
            o0KoOo0KoOK.shutdown();
         } catch (Exception var12) {
         }

         try {
            CrossServerShutdown.shutdown(this);
         } catch (Throwable shutdownError) {
            this.getLogger().log(java.util.logging.Level.WARNING, "[CrossServer] Shutdown error", shutdownError);
         }
      } else {
         this.getLogger().warning("Database was not initialized ΓÇö skipping save operations.");
      }

      try {
         oOKo0oOo0K.getInstance().shutdown();
      } catch (Exception var10) {
      }

      try {
         oOoOo0KoOK.getInstance().shutdown();
      } catch (Exception var9) {
      }

      if (Ko0o0KKoOK.getInstance() != null) {
         try {
            Ko0o0KKoOK.getInstance().stop();
         } catch (Exception var8) {
         }
      }

      if (this.leaderboardHologramManager != null) {
         try {
            this.leaderboardHologramManager.shutdown();
         } catch (Exception var7) {
         }
      }

      if (this.billfordNPCManager != null) {
         try {
            this.billfordNPCManager.shutdown();
         } catch (Exception var5) {
         }
      }

      // Cancel delayed work before the classloader/database is torn down.
      // The final call below remains as a defensive cleanup for tasks queued
      // during the shutdown sequence.
      try {
         oOKoOoOK.getInstance().cancelAllTasks();
      } catch (Exception ignored) {
      }

      if (var1) {
         o0KoOo0o0K.close();
      }

      try {
         this.getServer().getServicesManager().unregisterAll(this);
      } catch (Throwable ignored) {
      }
      this.economy = null;
      this.economyFeaturesInitialized = false;
      instance = null;

      try {
         oOKoOoOK.getInstance().cancelAllTasks();
      } catch (Exception var3) {
      }
   }
}
