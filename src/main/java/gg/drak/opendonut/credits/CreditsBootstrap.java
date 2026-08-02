package gg.drak.opendonut.credits;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.commands.CommandSupport;
import gg.drak.opendonut.credits.shop.CreditsEditorGuiListener;
import gg.drak.opendonut.credits.shop.CreditsShopGuiListener;
import gg.drak.opendonut.credits.shop.CreditsShopManager;
import gg.drak.opendonut.credits.shop.CreditsShopRepository;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class CreditsBootstrap {
   private static final String[] COMMANDS = {"credits", "creditshop", "creditseditor"};

   private CreditsBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      if (!plugin.getConfig().getBoolean("credits.enabled", true)) {
         CommandSupport.bindDisabled(plugin, COMMANDS);
         plugin.getLogger().info("[Credits] Credits system is disabled in config.");
         return;
      }

      DonutSMPCore core = DonutSMPCore.getInstance();
      CreditsRepository creditsRepository = new CreditsRepository();
      new CreditsManager(creditsRepository);

      CreditsShopRepository shopRepository = new CreditsShopRepository();
      new CreditsShopManager(shopRepository);

      plugin.getServer().getPluginManager().registerEvents(new CreditsPlayerListener(), plugin);
      plugin.getServer().getPluginManager().registerEvents(new CreditsPaymentRequestManager(core), plugin);
      plugin.getServer().getPluginManager().registerEvents(new CreditsShopGuiListener(), plugin);
      plugin.getServer().getPluginManager().registerEvents(new CreditsEditorGuiListener(), plugin);

      for (Player online : Bukkit.getOnlinePlayers()) {
         CreditsManager.getInstance().loadPlayer(online.getUniqueId());
      }

      CreditsCommand creditsCommand = new CreditsCommand();
      CommandSupport.bind(plugin, "credits", creditsCommand, creditsCommand);
      CommandSupport.bind(plugin, "creditshop", new CreditShopCommand());
      CommandSupport.bind(plugin, "creditseditor", new CreditsEditorCommand());

      plugin.getLogger().info("[Credits] Credits system initialized.");
   }
}
