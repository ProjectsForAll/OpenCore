package gg.drak.opendonut.serversettings;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class ServerSettingsCategoryGui extends AbstractInventoryGui {
   public static final String KEY_PREV = "prev";
   public static final String KEY_NEXT = "next";
   public static final String KEY_BACK = "back";

   private final ServerSetting.Category category;
   private final int page;
   private final Map<Integer, ServerSetting> slotSettings = new HashMap<>();
   private final int[] contentSlots;

   public ServerSettingsCategoryGui(Player viewer, ServerSetting.Category category, int page) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(category.accent() + category.displayName()).build());
      this.category = category;
      this.contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      List<ServerSetting> settings = ServerSettingsRegistry.byCategory(category);
      int maxPage = Math.max(0, (settings.size() - 1) / Math.max(1, this.contentSlots.length));
      this.page = Math.max(0, Math.min(page, maxPage));
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public void refresh() {
      this.populate();
   }

   public ServerSetting.Category getCategory() {
      return this.category;
   }

   public int getPage() {
      return this.page;
   }

   public ServerSetting getSettingAtSlot(int slot) {
      return this.slotSettings.get(slot);
   }

   public void openPage(int newPage) {
      new ServerSettingsCategoryGui(this.player, this.category, newPage).open();
   }

   private void populate() {
      this.slotSettings.clear();
      String title = this.category.accent() + "&l" + this.category.displayName() + " #AAAAAA#" + (this.page + 1);
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title);

      ServerSettingsService service = ServerSettingsService.getInstance();
      List<ServerSetting> settings = ServerSettingsRegistry.byCategory(this.category);
      int pageSize = this.contentSlots.length;
      int start = this.page * pageSize;
      int end = Math.min(settings.size(), start + pageSize);

      for (int i = start; i < end; i++) {
         ServerSetting setting = settings.get(i);
         int slot = this.contentSlots[i - start];
         boolean enabled = service != null && service.get(setting);
         contents[slot] = toggleItem(setting, enabled);
         this.slotSettings.put(slot, setting);
         this.bindSlot(slot, "setting:" + setting.path());
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, KEY_BACK);

      if (this.page > 0) {
         int prev = GuiLayout.pagePrevSlot(backSlot);
         contents[prev] = GuiItems.pagePreviousButton(this.page);
         this.bindSlot(prev, KEY_PREV);
      }
      if (end < settings.size()) {
         int next = GuiLayout.pageNextSlot(backSlot);
         contents[next] = GuiItems.pageNextButton(this.page + 2);
         this.bindSlot(next, KEY_NEXT);
      }

      this.inventory.setContents(contents);
   }

   private static ItemStack toggleItem(ServerSetting setting, boolean enabled) {
      Material material = enabled ? Material.LIME_DYE : Material.GRAY_DYE;
      if (setting.icon() != null && setting.icon() != Material.CLOCK) {
         material = setting.icon();
      }
      String status = enabled ? "#00FC88ON" : "#FF5555OFF";
      return GuiItems.button(
         material,
         (enabled ? "#00FC88" : "#FF5555") + "&l" + setting.displayName(),
         List.of(
            "#AAAAAA" + setting.description(),
            "",
            "#AAAAAAPath: #FFFFFF" + setting.path(),
            "#AAAAAAStatus: " + status,
            "",
            enabled ? "#AAAAAAClick to turn #FF5555OFF" : "#AAAAAAClick to turn #00FC88ON"
         )
      );
   }
}
