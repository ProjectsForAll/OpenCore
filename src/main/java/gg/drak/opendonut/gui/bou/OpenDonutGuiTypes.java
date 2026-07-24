package gg.drak.opendonut.gui.bou;

import host.plas.bou.gui.GuiType;

/**
 * BOU {@link GuiType} entries owned by OpenDonut.
 */
public enum OpenDonutGuiTypes implements GuiType {
   PLUGIN_MENU("OpenDonut");

   private final String title;

   OpenDonutGuiTypes(String title) {
      this.title = title;
   }

   @Override
   public String getTitle() {
      return this.title;
   }
}
