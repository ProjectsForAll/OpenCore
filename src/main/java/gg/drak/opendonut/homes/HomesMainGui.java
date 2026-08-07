package gg.drak.opendonut.homes;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import skido.KKo0KKoOK;

/**
 * Primary {@code /homes} menu: shows the first five set homes (by slot number).
 * When the player has more than five homes set, a button opens the paginated all-homes GUI.
 */
public final class HomesMainGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#37A2FFHomes";
   public static final String KEY_ALL = "all-homes";
   public static final String KEY_TELEPORT = "tp:";
   public static final String KEY_DELETE = "del:";
   public static final String KEY_SET = "set:";

   private static final int[] BED_SLOTS = {12, 13, 14, 15, 16};
   private static final int[] DYE_SLOTS = {21, 22, 23, 24, 25};
   private static final int ALL_HOMES_SLOT = 4;

   private final List<KKo0KKoOK> homes;

   public HomesMainGui(Player viewer, List<KKo0KKoOK> homes) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.homes = HomesSupport.sortedHomes(homes);
      this.populate();
   }

   public static void open(Player player) {
      HomesSupport.getHomes(player.getUniqueId()).whenComplete((homes, error) -> HomesSupport.runOnPlayer(player, () -> {
         if (error != null) {
            HomesSupport.send(player, "homes.set-failed", "&cFailed to load homes!");
            return;
         }
         new HomesMainGui(player, homes == null ? List.of() : homes).finishOpen();
      }));
   }

   public void finishOpen() {
      this.player.openInventory(this.inventory);
   }

   public List<KKo0KKoOK> homes() {
      return this.homes;
   }

   private void populate() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_MEDIUM, TITLE_RAW);
      List<KKo0KKoOK> first = HomesSupport.firstMainHomes(this.homes);
      boolean canSetMore = HomesSupport.canSetMoreHomes(this.player, this.homes);

      for (int i = 0; i < BED_SLOTS.length; i++) {
         int bedSlot = BED_SLOTS[i];
         int dyeSlot = DYE_SLOTS[i];

         if (i < first.size()) {
            KKo0KKoOK home = first.get(i);
            contents[bedSlot] = existingBed(home);
            contents[dyeSlot] = existingDye(home);
            this.bindSlot(bedSlot, KEY_TELEPORT + home.getNumber());
            this.bindSlot(dyeSlot, KEY_DELETE + home.getNumber());
         } else if (canSetMore) {
            int nextSlot = HomesSupport.pickFreeSlot(this.homes, HomesSupport.getMaxHomes(this.player));
            if (nextSlot > 0 && i == first.size()) {
               // Only the first empty display slot offers "set next free".
               contents[bedSlot] = emptyBed(nextSlot);
               contents[dyeSlot] = emptyDye(nextSlot);
               this.bindSlot(bedSlot, KEY_SET + nextSlot);
               this.bindSlot(dyeSlot, KEY_SET + nextSlot);
            } else {
               contents[bedSlot] = emptyBedPlaceholder();
               contents[dyeSlot] = emptyDyePlaceholder();
            }
         } else {
            contents[bedSlot] = noPermissionBed();
            contents[dyeSlot] = noPermissionDye();
         }
      }

      if (this.homes.size() > HomesSupport.MAIN_GUI_HOME_COUNT) {
         contents[ALL_HOMES_SLOT] = GuiItems.button(
            Material.CHEST,
            "#FFED6A&lAll Homes",
            List.of(
               "#AAAAAAYou have #FFFFFF" + this.homes.size() + " #AAAAAAhomes set.",
               "#AAAAAAShowing the first #FFFFFF5#AAAAAA here.",
               "",
               "#bdc8c9Click: #bbff6aBrowse all homes"
            )
         );
         this.bindSlot(ALL_HOMES_SLOT, KEY_ALL);
      }

      this.inventory.setContents(contents);
   }

   private static ItemStack existingBed(KKo0KKoOK home) {
      return GuiItems.button(
         Material.LIGHT_BLUE_BED,
         "#37A2FFHome #" + home.getNumber() + HomesSupport.nameSuffix(home),
         List.of(
            "#AAAAAAWorld: #FFFFFF" + nullToUnknown(home.getWorldName()),
            "",
            "#00FC88Click #FFFFFF→ teleport"
         )
      );
   }

   private static ItemStack existingDye(KKo0KKoOK home) {
      return GuiItems.button(
         Material.BLUE_DYE,
         "#37A2FFDelete #" + home.getNumber() + HomesSupport.nameSuffix(home),
         List.of("#FF5555Click #FFFFFF→ delete this home")
      );
   }

   private static ItemStack emptyBed(int number) {
      return GuiItems.button(
         Material.LIGHT_GRAY_BED,
         "&7No home set",
         List.of("&7- &fClick to set home #37A2FF#" + number)
      );
   }

   private static ItemStack emptyDye(int number) {
      return GuiItems.button(
         Material.GRAY_DYE,
         "&7No home set",
         List.of("&7- &fClick to set home #37A2FF#" + number)
      );
   }

   private static ItemStack emptyBedPlaceholder() {
      return GuiItems.button(Material.LIGHT_GRAY_BED, "&7No home set", List.of("&8Available slot"));
   }

   private static ItemStack emptyDyePlaceholder() {
      return GuiItems.button(Material.GRAY_DYE, "&7No home set", List.of("&8Available slot"));
   }

   private static ItemStack noPermissionBed() {
      return GuiItems.button(
         Material.RED_BED,
         "#FF1D1DNo permission",
         List.of("#AAAAAABuy #2399FFDonut+ #AAAAAAin /store")
      );
   }

   private static ItemStack noPermissionDye() {
      return GuiItems.button(
         Material.RED_DYE,
         "#FF1D1DNo permission",
         List.of("#AAAAAABuy #2399FFDonut+ #AAAAAAin /store")
      );
   }

   private static String nullToUnknown(String value) {
      return value == null || value.isBlank() ? "unknown" : value;
   }
}
