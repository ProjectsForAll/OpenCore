package gg.drak.opendonut.menu;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

public final class YamlMenuGui extends AbstractInventoryGui {
   private final YamlMenuConfig config;
   private final String menuId;
   private final String featureLabel;

   public YamlMenuGui(Player player, YamlMenuConfig config, String menuId, String featureLabel) {
      super(AbstractInventoryGui.GuiConfig.builder(player)
         .cornerColorFromTitle(config.getPage(menuId).title())
         .build());
      this.config = config;
      this.menuId = menuId == null || menuId.isBlank() ? YamlMenuConfig.MAIN_MENU : menuId.toLowerCase(Locale.ROOT);
      this.featureLabel = featureLabel == null ? "Menu" : featureLabel;
   }

   public static YamlMenuGui openMain(Player player, YamlMenuConfig config, String featureLabel) {
      YamlMenuGui gui = new YamlMenuGui(player, config, YamlMenuConfig.MAIN_MENU, featureLabel);
      gui.open();
      return gui;
   }

   public void open() {
      YamlMenuPage page = this.config.getPage(this.menuId);
      ItemStack[] contents = this.beginShell(page.size(), page.title());

      for (YamlMenuItem item : page.items().values()) {
         if (item.slot() < 0 || item.slot() >= contents.length) {
            continue;
         }
         contents[item.slot()] = this.buildItem(item);
         String action = item.action() == null ? "none" : item.action().toLowerCase(Locale.ROOT);
         if (!"none".equals(action) && !action.isBlank()) {
            this.bindSlot(item.slot(), item.key());
         }
      }

      this.inventory.setContents(contents);
      this.player.openInventory(this.inventory);
   }

   public YamlMenuConfig getConfig() {
      return this.config;
   }

   public String getMenuId() {
      return this.menuId;
   }

   public String getFeatureLabel() {
      return this.featureLabel;
   }

   public YamlMenuItem getItem(String key) {
      if (key == null) {
         return null;
      }
      return this.config.getPage(this.menuId).items().get(key);
   }

   private ItemStack buildItem(YamlMenuItem item) {
      Material material = Material.matchMaterial(item.material() == null ? "STONE" : item.material());
      if (material == null || material.isAir()) {
         material = Material.STONE;
      }
      ItemStack stack = new ItemStack(material, item.amount());
      ItemMeta meta = stack.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color(item.name() == null ? item.key() : item.name()));
         List<String> lore = item.lore();
         if (lore != null && !lore.isEmpty()) {
            ArrayList<String> colored = new ArrayList<>(lore.size());
            for (String line : lore) {
               colored.add(LegacyColors.color(line == null ? "" : line));
            }
            meta.setLore(colored);
         }
         if (meta instanceof LeatherArmorMeta leather && item.leatherColor() != null && !item.leatherColor().isBlank()) {
            Color color = parseHexColor(item.leatherColor());
            if (color != null) {
               leather.setColor(color);
            }
         }
         stack.setItemMeta(meta);
      }
      return stack;
   }

   private static Color parseHexColor(String raw) {
      String hex = raw.trim();
      if (hex.startsWith("#")) {
         hex = hex.substring(1);
      }
      if (hex.length() != 6) {
         return null;
      }
      try {
         int rgb = Integer.parseInt(hex, 16);
         return Color.fromRGB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
      } catch (NumberFormatException ignored) {
         return null;
      }
   }
}
