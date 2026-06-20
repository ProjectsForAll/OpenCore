package gg.drak.opendonut.alias;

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
   public static final String LIST_TITLE = KoOKKo0K.color("#38C1FCCustom Aliases");
   public static final String COMMAND_TITLE = KoOKKo0K.color("#38C1FCEdit Alias");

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
            meta.setDisplayName(KoOKKo0K.color("#00FC88/" + entry.name()));
            List<String> lore = new ArrayList<>();
            lore.add(KoOKKo0K.color("#AAAAAABranches: &f" + entry.branches().size()));
            if (entry.permission() != null && !entry.permission().isBlank()) {
               lore.add(KoOKKo0K.color("#AAAAAAPermission: &f" + entry.permission()));
            }
            lore.add("");
            lore.add(KoOKKo0K.color("#38C1FCClick to edit commands"));
            meta.setLore(lore);
            item.setItemMeta(meta);
         }
         this.inventory.setItem(slot++, item);
      }

      ItemStack help = new ItemStack(Material.BOOK);
      ItemMeta helpMeta = help.getItemMeta();
      if (helpMeta != null) {
         helpMeta.setDisplayName(KoOKKo0K.color("#FFED6AAlias Help"));
         helpMeta.setLore(List.of(
            KoOKKo0K.color("#AAAAAAUse /aliaseditor new alias-command"),
            KoOKKo0K.color("#AAAAAAExample: /aliaseditor new h-heal [playerName]"),
            KoOKKo0K.color("#AAAAAASupports CMI specialized commands")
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
               meta.setDisplayName(KoOKKo0K.color("#00FC88" + commandLine));
               meta.setLore(List.of(
                  KoOKKo0K.color("#AAAAAABranch: &f" + branchLabel),
                  KoOKKo0K.color("#AAAAAAOrder: &f" + (slot + 1))
               ));
               item.setItemMeta(meta);
            }
            this.inventory.setItem(slot++, item);
         }
      }

      ItemStack back = new ItemStack(Material.ARROW);
      ItemMeta backMeta = back.getItemMeta();
      if (backMeta != null) {
         backMeta.setDisplayName(KoOKKo0K.color("#FF5555Back"));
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
