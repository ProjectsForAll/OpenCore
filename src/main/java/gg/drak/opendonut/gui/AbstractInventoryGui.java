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
 * Base inventory GUI: air interior, colored corner panes, shared slot-key binding.
 */
public abstract class AbstractInventoryGui implements InventoryHolder {
   protected final Player player;
   protected final CornerColor cornerColor;
   protected Inventory inventory;
   protected final Map<Integer, String> slotKeys = new HashMap<>();

   protected AbstractInventoryGui(Player player, CornerColor cornerColor) {
      this.player = player;
      this.cornerColor = cornerColor == null ? CornerColor.YELLOW : cornerColor;
   }

   protected AbstractInventoryGui(GuiConfig config) {
      this(config.player(), config.cornerColor());
   }

   protected ItemStack[] beginShell(int size, String title) {
      this.slotKeys.clear();
      this.inventory = Bukkit.createInventory(this, size, LegacyColors.color(title));
      return GuiLayout.createShell(size, this.cornerColor);
   }

   protected ItemStack[] beginShell(int size, String title, CornerColor cornerColor) {
      this.slotKeys.clear();
      this.inventory = Bukkit.createInventory(this, size, LegacyColors.color(title));
      return GuiLayout.createShell(size, cornerColor == null ? this.cornerColor : cornerColor);
   }

   protected void finishAndOpen(ItemStack[] contents) {
      this.inventory.setContents(contents);
      this.player.openInventory(this.inventory);
   }

   protected void bindSlot(int slot, String key) {
      this.slotKeys.put(slot, key);
   }

   public String getKeyAtSlot(int slot) {
      return this.slotKeys.get(slot);
   }

   public Player getPlayer() {
      return this.player;
   }

   @Override
   public Inventory getInventory() {
      return this.inventory;
   }

   public record GuiConfig(Player player, CornerColor cornerColor) {
      public static Builder builder(Player player) {
         return new Builder(player);
      }

      public static final class Builder {
         private final Player player;
         private CornerColor cornerColor = CornerColor.YELLOW;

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

         public GuiConfig build() {
            return new GuiConfig(this.player, this.cornerColor);
         }
      }
   }
}
