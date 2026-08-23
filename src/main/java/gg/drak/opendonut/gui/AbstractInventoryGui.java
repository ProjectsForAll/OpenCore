package gg.drak.opendonut.gui;

import gg.drak.opendonut.util.LegacyColors;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * Base inventory GUI: black border, colored corner panes, air interior, shared slot-key binding.
 */
public abstract class AbstractInventoryGui implements InventoryHolder {
   protected final Player player;
   protected final GuiConfig config;
   protected final CornerColor cornerColor;
   protected Inventory inventory;
   protected final Map<Integer, String> slotKeys = new HashMap<>();

   protected AbstractInventoryGui(Player player, CornerColor cornerColor) {
      this(GuiConfig.builder(player).cornerColor(cornerColor).build());
   }

   protected AbstractInventoryGui(GuiConfig config) {
      this.player = config.player();
      this.config = config;
      this.cornerColor = config.cornerColor() == null ? CornerColor.YELLOW : config.cornerColor();
   }

   protected ItemStack[] beginShell(int size, String title) {
      this.slotKeys.clear();
      this.inventory = Bukkit.createInventory(this, size, LegacyColors.color(title));
      return GuiLayout.createShell(size, this.cornerColor);
   }

   /** Rebuilds shell contents without replacing the already-open inventory. */
   protected ItemStack[] beginOrReuseShell(int size, String title) {
      if (this.inventory != null && this.inventory.getSize() == size) {
         this.slotKeys.clear();
         return GuiLayout.createShell(size, this.cornerColor);
      }
      return this.beginShell(size, title);
   }

   protected ItemStack[] beginShell(int size, String title, CornerColor cornerColor) {
      this.slotKeys.clear();
      this.inventory = Bukkit.createInventory(this, size, LegacyColors.color(title));
      return GuiLayout.createShell(size, cornerColor == null ? this.cornerColor : cornerColor);
   }

   protected ItemStack[] beginPlain(int size, String title) {
      this.slotKeys.clear();
      this.inventory = Bukkit.createInventory(this, size, LegacyColors.color(title));
      return new ItemStack[size];
   }

   protected void finishAndOpen(ItemStack[] contents) {
      this.finishAndOpen(contents, true);
   }

   protected void finishAndOpen(ItemStack[] contents, boolean reopen) {
      this.inventory.setContents(contents);
      if (reopen || this.player.getOpenInventory().getTopInventory() != this.inventory) {
         this.player.openInventory(this.inventory);
      }
   }

   protected int resolveBackSlot(int size) {
      return this.config.resolveBackSlot(size);
   }

   protected void placeBalanceHeader(ItemStack[] contents, String formattedBalance) {
      contents[GuiLayout.defaultBalanceSlot(contents.length)] = GuiItems.balanceButton(formattedBalance);
   }

   protected void bindSlot(int slot, String key) {
      this.slotKeys.put(slot, key);
   }

   public String getKeyAtSlot(int slot) {
      return this.slotKeys.get(slot);
   }

   public int getBackSlot() {
      return this.inventory == null ? GuiLayout.defaultBackSlot(GuiLayout.SIZE_LARGE) : this.resolveBackSlot(this.inventory.getSize());
   }

   public Player getPlayer() {
      return this.player;
   }

   @Override
   public Inventory getInventory() {
      return this.inventory;
   }

   public record GuiConfig(Player player, CornerColor cornerColor, Integer backSlot, String balanceText) {
      public static Builder builder(Player player) {
         return new Builder(player);
      }

      public int resolveBackSlot(int size) {
         return this.backSlot != null ? this.backSlot : GuiLayout.defaultBackSlot(size);
      }

      public static final class Builder {
         private final Player player;
         private CornerColor cornerColor = CornerColor.YELLOW;
         private Integer backSlot;
         private String balanceText;

         private Builder(Player player) {
            this.player = player;
         }

         public Builder cornerColor(CornerColor cornerColor) {
            this.cornerColor = cornerColor;
            return this;
         }

         public Builder cornerColorFromTitle(String title) {
            this.cornerColor = CornerColor.fromDisplayText(title);
            return this;
         }

         public Builder backSlot(int backSlot) {
            this.backSlot = backSlot;
            return this;
         }

         public Builder balanceText(String balanceText) {
            this.balanceText = balanceText;
            return this;
         }

         public GuiConfig build() {
            return new GuiConfig(this.player, this.cornerColor, this.backSlot, this.balanceText);
         }
      }
   }
}
