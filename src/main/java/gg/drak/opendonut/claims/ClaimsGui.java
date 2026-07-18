package gg.drak.opendonut.claims;

import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ClaimsGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#38C1FCLands";
   public static final String TITLE = LegacyColors.color(TITLE_RAW);

   public static final String KEY_CLAIMS = "claims";
   public static final String KEY_LEVEL = "level";
   public static final String KEY_MEMBERS = "members";
   public static final String KEY_ROLES = "roles";
   public static final String KEY_BANK = "bank";
   public static final String KEY_CLOSE = "close";

   private static final int SLOT_CLAIMS = 20;
   private static final int SLOT_LEVEL = 22;
   private static final int SLOT_MEMBERS = 24;
   private static final int SLOT_ROLES = 30;
   private static final int SLOT_BANK = 32;
   private static final int SLOT_CLOSE = GuiLayout.defaultBackSlot(GuiLayout.SIZE_LARGE);

   public ClaimsGui(Player player) {
      super(GuiConfig.builder(player).cornerColorFromTitle(TITLE_RAW).build());
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   private void populate() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, TITLE_RAW);
      ClaimsService service = ClaimsService.getInstance();
      ITeam team = LandScoreHelper.resolveTeam(this.player.getUniqueId());

      int claimCount = 0;
      int level = 1;
      int maxChunks = service == null ? 0 : service.getConfig().getMaxChunksBase();
      int memberCount = 0;
      double bank = 0.0;

      if (team != null && service != null) {
         claimCount = service.countTeamClaims(team.getName());
         ClaimsConfig.LevelEntry levelEntry = service.getTeamLevelEntry(team);
         level = levelEntry.level();
         maxChunks = levelEntry.maxChunks();
         memberCount = team.getMemberCount();
         bank = service.getBankBalance(team.getName());
      }

      contents[SLOT_CLAIMS] = button(
         Material.GRASS_BLOCK,
         "#38C1FCClaims",
         List.of(
            "#AAAAAAOwned: #FFFFFF" + claimCount + " / " + maxChunks,
            "#AAAAAAClick for claim info"
         )
      );
      this.bindSlot(SLOT_CLAIMS, KEY_CLAIMS);

      contents[SLOT_LEVEL] = button(
         Material.EXPERIENCE_BOTTLE,
         "#38C1FCLand Level",
         List.of(
            "#AAAAALevel: #FFFFFF" + level,
            "#AAAAAAScore from members & collections"
         )
      );
      this.bindSlot(SLOT_LEVEL, KEY_LEVEL);

      contents[SLOT_MEMBERS] = button(
         Material.PLAYER_HEAD,
         "#38C1FCMembers",
         List.of(
            "#AAAAAATeam members: #FFFFFF" + memberCount,
            "#AAAAAAManage via /team"
         )
      );
      this.bindSlot(SLOT_MEMBERS, KEY_MEMBERS);

      contents[SLOT_ROLES] = button(
         Material.NAME_TAG,
         "#38C1FCRoles",
         List.of(
            "#AAAAAAUse #FFFFFF/lands role",
            "#AAAAAAto manage roles & flags"
         )
      );
      this.bindSlot(SLOT_ROLES, KEY_ROLES);

      contents[SLOT_BANK] = button(
         Material.GOLD_INGOT,
         "#38C1FCBank",
         List.of(
            "#AAAAAABalance: #FFFFFF" + String.format("%.2f", bank),
            "#AAAAAABank withdrawals need BANK_WITHDRAW"
         )
      );
      this.bindSlot(SLOT_BANK, KEY_BANK);

      contents[SLOT_CLOSE] = button(
         Material.BARRIER,
         "#FF5555Close",
         List.of("#AAAAAAClick to close")
      );
      this.bindSlot(SLOT_CLOSE, KEY_CLOSE);

      if (team == null) {
         contents[13] = button(
            Material.BARRIER,
            "#FF5555No Team",
            List.of("#AAAAAAJoin a team to claim land.")
         );
      }

      this.inventory.setContents(contents);
   }

   public int getCloseSlot() {
      return SLOT_CLOSE;
   }

   private static ItemStack button(Material material, String name, List<String> loreLines) {
      ItemStack item = new ItemStack(material);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color(name));
         meta.setLore(loreLines.stream().map(LegacyColors::color).toList());
         item.setItemMeta(meta);
      }
      return item;
   }
}
