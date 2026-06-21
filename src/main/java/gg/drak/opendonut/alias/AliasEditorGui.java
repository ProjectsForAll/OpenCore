package gg.drak.opendonut.alias;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import skido.KoOKKo0K;

public final class AliasEditorGui implements InventoryHolder {
   public static final String LIST_TITLE = LegacyColors.color("#38C1FCCustom Aliases");
   public static final String COMMAND_TITLE = LegacyColors.color("#38C1FCEdit Alias");

   private final Player player;
   private final CustomAlias alias;
   private Inventory inventory;
   private Mode mode = Mode.LIST;

   private enum Mode {
      LIST,
      COMMANDS
   }

   public AliasEditorGui(Player player) {
      this(player, null);
   }

   public AliasEditorGui(Player player, CustomAlias alias) {
      this.player = player;
      this.alias = alias;
   }

   public void openList() {
      this.mode = Mode.LIST;
      this.inventory = Bukkit.createInventory(this, 54, LIST_TITLE);
      this.populateList();
      this.player.openInventory(this.inventory);
   }

   public void openCommands() {
      this.mode = Mode.COMMANDS;
      this.inventory = Bukkit.createInventory(this, 54, COMMAND_TITLE + " - /" + this.alias.name());
      this.populateCommands();
      this.player.openInventory(this.inventory);
   }

   private void populateList() {
      this.inventory.clear();
      AliasManager manager = AliasManager.getInstance();
      if (manager == null) {
         return;
      }

      int slot = 0;
      for (CustomAlias entry : manager.getAliases().values()) {
         if (slot >= 45) {
            break;
         }
         ItemStack item = new ItemStack(Material.COMMAND_BLOCK);
         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color("#00FC88/" + entry.name()));
            List<String> lore = new ArrayList<>();
            lore.add(LegacyColors.color("#AAAAAABranches: &f" + entry.branches().size()));
            if (entry.permission() != null && !entry.permission().isBlank()) {
               lore.add(LegacyColors.color("#AAAAAAPermission: &f" + entry.permission()));
            }
            lore.add("");
            lore.add(LegacyColors.color("#38C1FCClick to edit commands"));
            meta.setLore(lore);
            item.setItemMeta(meta);
         }
         this.inventory.setItem(slot++, item);
      }

      ItemStack help = new ItemStack(Material.BOOK);
      ItemMeta helpMeta = help.getItemMeta();
      if (helpMeta != null) {
         helpMeta.setDisplayName(LegacyColors.color("#FFED6AAlias Help"));
         helpMeta.setLore(List.of(
            LegacyColors.color("#AAAAAAUse /aliaseditor new alias-command"),
            LegacyColors.color("#AAAAAAExample: /aliaseditor new h-heal [playerName]"),
            LegacyColors.color("#AAAAAASupports CMI specialized commands")
         ));
         help.setItemMeta(helpMeta);
      }
      this.inventory.setItem(49, help);
   }

   private void populateCommands() {
      this.inventory.clear();
      if (this.alias == null) {
         return;
      }

      int slot = 0;
      for (CustomAlias.Branch branch : this.alias.branches()) {
         for (String commandLine : branch.commands()) {
            if (slot >= 45) {
               break;
            }
            ItemStack item = new ItemStack(Material.PAPER);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
               String branchLabel = branch.matchKey() == null || branch.matchKey().isBlank() ? "default" : branch.matchKey();
               meta.setDisplayName(LegacyColors.color("#00FC88" + commandLine));
               meta.setLore(List.of(
                  LegacyColors.color("#AAAAAABranch: &f" + branchLabel),
                  LegacyColors.color("#AAAAAAOrder: &f" + (slot + 1))
               ));
               item.setItemMeta(meta);
            }
            this.inventory.setItem(slot++, item);
         }
      }

      ItemStack back = new ItemStack(Material.ARROW);
      ItemMeta backMeta = back.getItemMeta();
      if (backMeta != null) {
         backMeta.setDisplayName(LegacyColors.color("#FF5555Back"));
         back.setItemMeta(backMeta);
      }
      this.inventory.setItem(49, back);
   }

   public boolean isListMode() {
      return this.mode == Mode.LIST;
   }

   public Mode getMode() {
      return this.mode;
   }

   public CustomAlias getAlias() {
      return this.alias;
   }

   public String getAliasNameAtSlot(int slot) {
      AliasManager manager = AliasManager.getInstance();
      if (manager == null) {
         return null;
      }
      int index = 0;
      for (CustomAlias aliasEntry : manager.getAliases().values()) {
         if (index == slot) {
            return aliasEntry.name();
         }
         index++;
      }
      return null;
   }

   @Override
   public Inventory getInventory() {
      return this.inventory;
   }
}
