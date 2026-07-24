package gg.drak.opendonut.gui.bou;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.serversettings.ServerSettingsCommand;
import gg.drak.opendonut.serversettings.ServerSettingsHubGui;
import gg.drak.opendonut.serversettings.ServerSettingsService;
import host.plas.bou.BetterPlugin;
import host.plas.bou.gui.InventorySheet;
import host.plas.bou.gui.icons.BasicIcon;
import host.plas.bou.gui.screens.ScreenInstance;
import host.plas.bou.gui.slots.SlotType;
import host.plas.bou.items.ItemUtils;
import host.plas.bou.utils.MessageUtils;
import mc.obliviate.inventory.Icon;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Custom OpenDonut screen opened from BOU's {@code /boup menu OpenDonut} (Plugin Provided Menu).
 */
public final class OpenDonutPluginMenu extends ScreenInstance {
   private final BetterPlugin plugin;

   public OpenDonutPluginMenu(@NotNull Player player, @NotNull BetterPlugin plugin) {
      super(player, OpenDonutGuiTypes.PLUGIN_MENU, buildSheet(player, plugin), true);
      this.plugin = plugin;
      updateTitle(MessageUtils.codedString("&8OpenDonut &7| &bControl Panel"));
   }

   private static InventorySheet buildSheet(Player player, BetterPlugin plugin) {
      InventorySheet sheet = InventorySheet.empty(27);
      DonutSMPCore core = plugin instanceof DonutSMPCore donut ? donut : DonutSMPCore.getInstance();

      ItemStack filler = ItemUtils.make(Material.GRAY_STAINED_GLASS_PANE, "&7");
      for (int slot = 0; slot < 27; slot++) {
         sheet.setIcon(slot, filler, SlotType.STATIC);
      }

      sheet.setIcon(10, ItemUtils.make(Material.BOOK,
            "&ePlugin",
            "&7Name: &f" + plugin.getName(),
            "&7Version: &f" + plugin.getDescription().getVersion(),
            "&7Status: " + (plugin.isEnabled() ? "&aEnabled" : "&cDisabled"),
            "&7Uptime: &f" + plugin.getFormattedUptime()), SlotType.BUTTON);

      FeatureSummary features = summarizeFeatures(core);
      sheet.setIcon(11, ItemUtils.make(Material.COMPARATOR,
            "&eFeatures",
            "&7Enabled: &a" + features.enabled(),
            "&7Disabled: &c" + features.disabled(),
            "&7Total toggles: &f" + features.total(),
            "",
            "&7Edit live with &f/serversettings"), SlotType.BUTTON);

      sheet.setIcon(12, ItemUtils.make(Material.GOLD_INGOT,
            "&eEconomy",
            buildEconomyLore(core).toArray(new String[0])), SlotType.BUTTON);

      String serverId = core != null
            ? core.getConfig().getString("server-id", "server-1")
            : "unknown";
      boolean redis = core != null && core.getConfig().getBoolean("redis.enabled", false);
      sheet.setIcon(13, ItemUtils.make(Material.ENDER_EYE,
            "&eNetwork",
            "&7Server ID: &f" + serverId,
            "&7Redis: " + (redis ? "&aEnabled" : "&cDisabled"),
            "&7Online here: &f" + plugin.getServer().getOnlinePlayers().size()), SlotType.BUTTON);

      sheet.setIcon(14, ItemUtils.make(Material.PLAYER_HEAD,
            "&ePlayers",
            "&7Online: &f" + plugin.getServer().getOnlinePlayers().size(),
            "&7Max: &f" + plugin.getServer().getMaxPlayers()), SlotType.BUTTON);

      Icon settings = new BasicIcon(ItemUtils.make(Material.COMMAND_BLOCK,
            "&aServer Settings",
            "&7Open the live feature toggle GUI.",
            "",
            player.hasPermission(ServerSettingsCommand.PERMISSION)
                  ? "&eClick to open"
                  : "&cRequires &f" + ServerSettingsCommand.PERMISSION)).onClick(event -> {
         Player clicker = (Player) event.getWhoClicked();
         if (!clicker.hasPermission(ServerSettingsCommand.PERMISSION)) {
            MessageUtils.sendMessage(clicker, "&cYou don't have permission for server settings.");
            return;
         }
         if (ServerSettingsService.getInstance() == null) {
            MessageUtils.sendMessage(clicker, "&cServer settings are unavailable.");
            return;
         }
         clicker.closeInventory();
         new ServerSettingsHubGui(clicker).open();
      });
      sheet.setIcon(16, settings);

      return sheet;
   }

   private static List<String> buildEconomyLore(DonutSMPCore core) {
      List<String> lore = new ArrayList<>();
      if (core == null) {
         lore.add("&cPlugin instance unavailable.");
         return lore;
      }

      Economy economy = core.getEconomy();
      if (economy == null) {
         lore.add("&cNo Vault economy provider.");
         lore.add("&7Built-in economy may still apply.");
         return lore;
      }

      lore.add("&7Provider: &f" + economy.getName());
      lore.add("&7Configured: " + (core.getConfig().getBoolean("economy.enabled", true) ? "&aYes" : "&cNo"));
      return lore;
   }

   private static FeatureSummary summarizeFeatures(DonutSMPCore core) {
      if (core == null) {
         return new FeatureSummary(0, 0);
      }

      ConfigurationSection section = core.getConfig().getConfigurationSection("features");
      if (section == null) {
         return new FeatureSummary(0, 0);
      }

      int enabled = 0;
      int disabled = 0;
      for (String key : section.getKeys(false)) {
         if (section.isConfigurationSection(key)) {
            continue;
         }
         if (section.getBoolean(key, true)) {
            enabled++;
         } else {
            disabled++;
         }
      }
      return new FeatureSummary(enabled, disabled);
   }

   private record FeatureSummary(int enabled, int disabled) {
      int total() {
         return this.enabled + this.disabled;
      }
   }

   @Override
   public String toString() {
      return "OpenDonutPluginMenu{" + this.plugin.getName().toLowerCase(Locale.ROOT) + "}";
   }
}
