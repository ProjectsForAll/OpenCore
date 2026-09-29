package gg.drak.opendonut.spawn;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.PagedMenu;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** {@code /spawn (spawn-id)} — teleport to a spawn, or pick one from the menu. */
final class SpawnCommand extends OdCommand {
    private final SpawnModule spawns;

    SpawnCommand(DonutSMPCore plugin, SpawnModule spawns) {
        super(plugin, "spawn", "spawn");
        this.spawns = spawns;
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (spawns.spawns().isEmpty()) {
            msg(player, "spawn.no-spawns");
            return;
        }
        if (argCount(ctx) >= 1) {
            Spawn spawn = spawns.spawn(arg(ctx, 0));
            if (spawn == null) {
                msg(player, "spawn.unknown", "id", arg(ctx, 0));
                return;
            }
            spawns.teleport(player, spawn);
            return;
        }
        new SpawnMenu(player).open();
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? filter(spawns.spawns().stream().map(Spawn::id).toList(), arg(ctx, 0)) : List.of();
    }

    private final class SpawnMenu extends PagedMenu<Spawn> {
        private final YamlConfiguration layout;

        SpawnMenu(Player player) {
            super(player, plugin.files().get("guis/spawngui.yml").getString("gui.title", "ѕᴘᴀᴡɴѕ"), 6);
            this.layout = plugin.files().get("guis/spawngui.yml");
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
                return Items.of(org.bukkit.Material.ITEM_FRAME).name("ѕᴘᴀᴡɴ " + spawn.id()).build();
            }
            Object[] placeholders = {"id", spawn.id(), "players", spawn.population(), "max", spawn.maxPlayers()};
            return Items.of(Items.material(item.getString(here ? "material-current" : "material"), org.bukkit.Material.ITEM_FRAME))
                    .name(gg.drak.opendonut.config.Messages.apply(item.getString(here ? "name-current" : "name", "%id%"), placeholders))
                    .lore(Items.apply(item.getStringList(here ? "lore-current" : "lore"), placeholders))
                    .build();
        }

        @Override
        protected void onClick(Spawn spawn, InventoryClickEvent event) {
            getPlayer().closeInventory();
            spawns.teleport(getPlayer(), spawn);
        }
    }
}
