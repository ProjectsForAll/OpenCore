package gg.drak.opendonut.karma;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.List;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class KarmaToggleGui extends AbstractInventoryGui {
   public enum Mode {
      WELCOME_BACK("wb", "#00FC88Auto Welcome Back", "wb"),
      GG("gg", "#00FC88Auto GG", "gg");

      private final String command;
      private final String title;
      private final String label;

      Mode(String command, String title, String label) {
         this.command = command;
         this.title = title;
         this.label = label;
      }

      public String command() {
         return this.command;
      }
   }

   public static final int TOGGLE_SLOT = 13;

   private final Mode mode;
   private final UUID targetId;
   private final String targetName;

   public KarmaToggleGui(Player viewer, Mode mode) {
      this(viewer, mode, viewer.getUniqueId(), viewer.getName());
   }

   public KarmaToggleGui(Player viewer, Mode mode, UUID targetId, String targetName) {
      super(AbstractInventoryGui.GuiConfig.builder(viewer).cornerColorFromTitle(mode.title).build());
      this.mode = mode;
      this.targetId = targetId;
      this.targetName = targetName;
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public void refresh() {
      this.populate();
   }

   public Mode getMode() {
      return this.mode;
   }

   public UUID getTargetId() {
      return this.targetId;
   }

   public String getTargetName() {
      return this.targetName;
   }

   private void populate() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_SMALL, this.mode.title);
      KarmaService service = KarmaService.getInstance();
      boolean enabled = this.mode == Mode.WELCOME_BACK
         ? service.isAutoWb(this.targetId)
         : service.isAutoGg(this.targetId);

      Material material = enabled ? Material.LIME_DYE : Material.GRAY_DYE;
      String status = enabled ? "#00FC88ON" : "#FF5555OFF";
      String action = enabled ? "#AAAAAAClick to turn #FF5555OFF" : "#AAAAAAClick to turn #00FC88ON";

      contents[TOGGLE_SLOT] = GuiItems.button(
         material,
         this.mode.title,
         List.of(
            "#AAAAAAPlayer: &f" + this.targetName,
            "#AAAAAAStatus: " + status,
            "",
            action
         )
      );
      this.bindSlot(TOGGLE_SLOT, "toggle");
      this.inventory.setContents(contents);
   }
}
