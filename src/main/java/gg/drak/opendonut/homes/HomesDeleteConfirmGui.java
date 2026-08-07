package gg.drak.opendonut.homes;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import skido.KKo0KKoOK;

public final class HomesDeleteConfirmGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FF5555Confirm Delete";
   public static final String KEY_CANCEL = "cancel";
   public static final String KEY_CONFIRM = "confirm";

   private final int homeNumber;
   private final String homeLabel;
   private final boolean returnToAllGui;
   private final int allGuiPage;

   public HomesDeleteConfirmGui(
      Player viewer,
      KKo0KKoOK home,
      boolean returnToAllGui,
      int allGuiPage
   ) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.homeNumber = home.getNumber();
      this.homeLabel = "#" + home.getNumber() + HomesSupport.nameSuffix(home);
      this.returnToAllGui = returnToAllGui;
      this.allGuiPage = allGuiPage;
      this.populate();
   }

   public void open() {
      this.player.openInventory(this.inventory);
   }

   public int homeNumber() {
      return this.homeNumber;
   }

   public boolean returnToAllGui() {
      return this.returnToAllGui;
   }

   public int allGuiPage() {
      return this.allGuiPage;
   }

   private void populate() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_SMALL, TITLE_RAW);

      contents[11] = GuiItems.button(
         Material.RED_STAINED_GLASS_PANE,
         "#FF1D1DCancel",
         List.of("#FFFFFFClick to cancel")
      );
      this.bindSlot(11, KEY_CANCEL);

      contents[13] = GuiItems.button(
         Material.BLUE_DYE,
         "#37A2FFHome " + this.homeLabel,
         List.of("#AAAAAAConfirm deletion below.")
      );

      contents[15] = GuiItems.button(
         Material.LIME_STAINED_GLASS_PANE,
         "#3AFF00Confirm",
         List.of("#FFFFFFClick to delete")
      );
      this.bindSlot(15, KEY_CONFIRM);

      this.inventory.setContents(contents);
   }
}
