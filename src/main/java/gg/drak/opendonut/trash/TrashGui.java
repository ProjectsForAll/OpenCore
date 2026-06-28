package gg.drak.opendonut.trash;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;

public final class TrashGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FF5555Trash Can";
   public static final String TITLE = LegacyColors.color(TITLE_RAW);

   public TrashGui(Player player) {
      super(AbstractInventoryGui.GuiConfig.builder(player).cornerColorFromTitle(TITLE_RAW).build());
      this.beginShell(GuiLayout.SIZE_LARGE, TITLE_RAW);
   }

   public void open() {
      this.player.openInventory(this.inventory);
   }
}
