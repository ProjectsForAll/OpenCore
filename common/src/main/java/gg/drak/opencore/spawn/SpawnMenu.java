package gg.drak.opencore.spawn;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.PagedMenu;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** The spawn picker ({@code /spawns}), laid out by {@code guis/spawngui.yml}. */
final class SpawnMenu extends PagedMenu<Spawn> {
    private final OpenCore plugin = OpenCore.getInstance();
    private final SpawnModule spawns = plugin.getSpawns();
    private final YamlConfiguration layout;

    SpawnMenu(Player player) {
        super(player, Layouts.text(OpenCore.getInstance().getFiles().get("guis/spawngui.yml"), "gui.title", "ѕᴘᴀᴡɴѕ"), 6);
        this.layout = plugin.getFiles().get("guis/spawngui.yml");
    }

    @Override
    protected List<Spawn> entries() {
        return spawns.spawns();
    }

    @Override
    protected int[] contentSlots() {
        return innerSlots(6);
    }

    @Override
    protected int previousSlot() {
        return Layouts.number(layout, "buttons.back.slot", 48);
    }

    @Override
    protected int nextSlot() {
        return Layouts.number(layout, "buttons.next.slot", 50);
    }

    @Override
    protected void drawChrome() {
        ConfigurationSection random = layout.getConfigurationSection("buttons.random");
        if (random != null) {
            set(Layouts.number(random, "slot", 49), Items.from(random).build(), Click.of(() -> {
                Spawn quietest = spawns.quietest();
                if (quietest != null) {
                    getPlayer().closeInventory();
                    spawns.teleport(getPlayer(), quietest);
                }
            }));
        }
    }

    @Override
    protected ItemStack render(Spawn spawn) {
        boolean here = spawn.contains(getPlayer());
        ConfigurationSection item = layout.getConfigurationSection("spawn-item");
        if (item == null) {
            return Items.of(Material.ITEM_FRAME).name(Lang.text("menus.spawns.fallback-name", "id", spawn.getId())).build();
        }
        Object[] placeholders = {"id", spawn.getId(), "players", spawn.population(), "max", spawn.getMaxPlayers()};
        return Items.of(Items.material(item.getString(here ? "material-current" : "material"), Material.ITEM_FRAME))
                .name(Messages.apply(Layouts.text(item, here ? "name-current" : "name", "%id%"), placeholders))
                .lore(Items.apply(item.getStringList(here ? "lore-current" : "lore"), placeholders))
                .build();
    }

    @Override
    protected void onClick(Spawn spawn, InventoryClickEvent event) {
        getPlayer().closeInventory();
        spawns.teleport(getPlayer(), spawn);
    }
}
