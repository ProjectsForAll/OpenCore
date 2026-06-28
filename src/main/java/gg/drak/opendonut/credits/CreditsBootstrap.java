package gg.drak.opendonut.credits;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.credits.shop.CreditsEditorGuiListener;
import gg.drak.opendonut.credits.shop.CreditsShopGuiListener;
import gg.drak.opendonut.credits.shop.CreditsShopManager;
import gg.drak.opendonut.credits.shop.CreditsShopRepository;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class CreditsBootstrap {
   private CreditsBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      if (!plugin.getConfig().getBoolean("credits.enabled", true)) {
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
      bind(plugin, "credits", creditsCommand, creditsCommand);
      bind(plugin, "creditshop", new CreditShopCommand(), null);
      bind(plugin, "creditseditor", new CreditsEditorCommand(), null);

      plugin.getLogger().info("[Credits] Credits system initialized.");
   }

   private static void bind(JavaPlugin plugin, String name, Object executor, Object completer) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("Credits command /" + name + " is missing from plugin.yml");
         return;
      }

      if (executor instanceof org.bukkit.command.CommandExecutor commandExecutor) {
         command.setExecutor(commandExecutor);
      }
      if (completer instanceof org.bukkit.command.TabCompleter tabCompleter) {
         command.setTabCompleter(tabCompleter);
      }
   }
}
