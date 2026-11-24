package gg.drak.opendonut.homes;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.PagedMenu;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** {@code /homes <player>}: another player's homes, read-only; clicking one teleports the viewer there. */
final class OtherHomesMenu extends PagedMenu<HomesModule.Home> {
    private final HomesModule homes = OpenDonut.getInstance().getHomes();
    private final YamlConfiguration layout = OpenDonut.getInstance().getFiles().get("guis/donuthomesgui.yml");
    private final List<HomesModule.Home> owned;

    OtherHomesMenu(Player viewer, String ownerName, List<HomesModule.Home> owned) {
        super(viewer, Lang.text("menus.homes.other-title", "player", ownerName), 6);
        this.owned = owned;
    }

    @Override
    protected List<HomesModule.Home> entries() {
        return owned;
    }

    @Override
    protected int[] contentSlots() {
        return innerSlots(6);
    }

    @Override
    protected void drawChrome() {
        if (owned.isEmpty()) {
            set(22, Items.of(Material.BARRIER).name(Lang.text("menus.homes.none")).build());
        }
    }

    @Override
    protected ItemStack render(HomesModule.Home home) {
        return Items.from(layout.getConfigurationSection("items.existing-bed"),
                        "number", home.slot(), "name", home.name() == null ? "" : " (" + home.name() + ")")
                .lore(Lang.lines("menus.homes.other-lore", "location", home.location().describe()))
                .build();
    }

    @Override
    protected void onClick(HomesModule.Home home, InventoryClickEvent event) {
        getPlayer().closeInventory();
        homes.teleport(getPlayer(), home);
    }
}
