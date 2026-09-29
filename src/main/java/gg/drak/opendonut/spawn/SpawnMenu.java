package gg.drak.opendonut.spawn;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.Messages;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.PagedMenu;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** The spawn picker ({@code /spawns}), laid out by {@code guis/spawngui.yml}. */
final class SpawnMenu extends PagedMenu<Spawn> {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private final SpawnModule spawns = plugin.getSpawns();
    private final YamlConfiguration layout;

    SpawnMenu(Player player) {
        super(player, OpenDonut.getInstance().getFiles().get("guis/spawngui.yml").getString("gui.title", "ѕᴘᴀᴡɴѕ"), 6);
        this.layout = plugin.getFiles().get("guis/spawngui.yml");
    }

    @Override
    protected List<Spawn> entries() {
        return spawns.spawns();
    }

    @Override
    protected int[] contentSlots() {
        return allButBottom(6);
    }

    @Override
    protected int previousSlot() {
        return layout.getInt("buttons.back.slot", 45);
    }

    @Override
    protected int nextSlot() {
        return layout.getInt("buttons.next.slot", 53);
    }

    @Override
    protected void drawChrome() {
        for (int slot = 45; slot < 54; slot++) {
            set(slot, Items.blackPane());
        }
        ConfigurationSection random = layout.getConfigurationSection("buttons.random");
        if (random != null) {
            set(random.getInt("slot", 49), Items.from(random).build(), Click.of(() -> {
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
            return Items.of(Material.ITEM_FRAME).name("ѕᴘᴀᴡɴ " + spawn.getId()).build();
        }
        Object[] placeholders = {"id", spawn.getId(), "players", spawn.population(), "max", spawn.getMaxPlayers()};
        return Items.of(Items.material(item.getString(here ? "material-current" : "material"), Material.ITEM_FRAME))
                .name(Messages.apply(item.getString(here ? "name-current" : "name", "%id%"), placeholders))
                .lore(Items.apply(item.getStringList(here ? "lore-current" : "lore"), placeholders))
                .build();
    }

    @Override
    protected void onClick(Spawn spawn, InventoryClickEvent event) {
        getPlayer().closeInventory();
        spawns.teleport(getPlayer(), spawn);
    }
}
