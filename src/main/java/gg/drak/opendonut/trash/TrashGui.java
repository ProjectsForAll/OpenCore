package gg.drak.opendonut.trash;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import skido.KoOKKo0K;

public final class TrashGui implements InventoryHolder {
   public static final String TITLE = LegacyColors.color("#FF5555Trash Can");

   private final Player player;
   private final Inventory inventory;

   public TrashGui(Player player) {
      this.player = player;
      this.inventory = Bukkit.createInventory(this, 54, TITLE);
   }

   public void open() {
      this.player.openInventory(this.inventory);
   }

   @Override
   public Inventory getInventory() {
      return this.inventory;
   }
}
