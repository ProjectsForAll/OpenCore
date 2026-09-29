package gg.drak.opendonut.staff;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import host.plas.bou.commands.CommandContext;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /wipe <player>} — pick which of a player's data to reset, then confirm with a
 * shift-click. Works on offline players; an inventory wipe for an offline player is
 * applied when they next join.
 */
public final class WipeCommand extends OdCommand {
    enum Part {
        MONEY(Material.EMERALD, "ᴍᴏɴᴇʏ"),
        SHARDS(Material.AMETHYST_SHARD, "ѕʜᴀʀᴅѕ"),
        CREDITS(Material.SUNFLOWER, "ᴄʀᴇᴅɪᴛѕ"),
        HOMES(Material.RED_BED, "ʜᴏᴍᴇѕ"),
        TEAM(Material.WHITE_BANNER, "ᴛᴇᴀᴍ"),
        INVENTORY(Material.CHEST, "ɪɴᴠᴇɴᴛᴏʀʏ"),
        ENDERCHEST(Material.ENDER_CHEST, "ᴇxᴛʀᴀ ᴇɴᴅᴇʀ ᴄʜᴇѕᴛ"),
        STATS(Material.BOOK, "ѕᴛᴀᴛѕ"),
        TAGS(Material.NAME_TAG, "ᴛᴀɢѕ"),
        NICKNAME(Material.OAK_SIGN, "ɴɪᴄᴋɴᴀᴍᴇ"),
        SETTINGS(Material.COMPARATOR, "ѕᴇᴛᴛɪɴɢѕ"),
        LOCATIONS(Material.COMPASS, "ʙᴀᴄᴋ ʟᴏᴄᴀᴛɪᴏɴѕ"),
        STAFF_STATE(Material.GOLDEN_HELMET, "ɢᴏᴅ / ꜰʟʏ / ꜰʀᴇᴇᴢᴇ"),
        BACKUPS(Material.BARREL, "ɪɴᴠᴇɴᴛᴏʀʏ ʙᴀᴄᴋᴜᴘѕ");

        private final Material icon;
        private final String label;

        Part(Material icon, String label) {
            this.icon = icon;
            this.label = label;
        }
    }

    public WipeCommand(DonutSMPCore plugin) {
        super(plugin, "wipe");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player staff = player(ctx);
        if (staff == null) {
            return;
        }
        if (argCount(ctx) < 1) {
            msg(staff, "staff.wipe-usage");
            return;
        }
        known(ctx, arg(ctx, 0)).ifPresent(target -> new WipeMenu(staff, target).open());
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
    }

    private void wipe(OfflinePlayer target, Set<Part> parts) {
        UUID uuid = target.getUniqueId();
        Player online = target.getPlayer();
        for (Part part : parts) {
            switch (part) {
                case MONEY -> plugin.economy().reset(uuid);
                case SHARDS -> plugin.shards().store().reset(uuid);
                case CREDITS -> plugin.credits().store().set(uuid, 0);
                case HOMES -> plugin.homes().wipe(uuid);
                case TEAM -> plugin.teams().wipe(uuid);
                case INVENTORY -> {
                    if (online != null) {
                        online.getInventory().clear();
                        online.setLevel(0);
                        online.setExp(0);
                    } else {
                        plugin.inventories().writePending(uuid, new ItemStack[InventoryStore.SIZE]);
                    }
                }
                case ENDERCHEST -> {
                    if (online != null) {
                        online.getEnderChest().clear();
                    }
                    plugin.enderChests().wipe(uuid);
                }
                case STATS -> plugin.stats().wipe(uuid);
                case TAGS -> plugin.tags().wipe(uuid);
                case NICKNAME -> plugin.display().wipe(uuid);
                case SETTINGS -> plugin.playerSettings().wipe(uuid);
                case LOCATIONS -> plugin.locations().wipe(uuid);
                case STAFF_STATE -> plugin.staff().wipe(uuid);
                case BACKUPS -> plugin.backups().wipe(uuid);
            }
        }
    }

    private final class WipeMenu extends Menu {
        private final OfflinePlayer target;
        private final Set<Part> selected = EnumSet.noneOf(Part.class);

        WipeMenu(Player staff, OfflinePlayer target) {
            super(staff, "#FF5555ᴡɪᴘᴇ » " + target.getName(), 4);
            this.target = target;
        }

        @Override
        protected void draw() {
            Part[] parts = Part.values();
            for (int i = 0; i < parts.length; i++) {
                Part part = parts[i];
                boolean on = selected.contains(part);
                set(i < 7 ? 10 + i : 12 + i, Items.of(on ? part.icon : Material.GRAY_DYE)
                        .name((on ? "#FF5555" : "#AAAAAA") + part.label)
                        .lore(on ? "#FF5555Will be wiped" : "#AAAAAAClick to select").build(),
                        Click.of(() -> {
                            if (!selected.remove(part)) {
                                selected.add(part);
                            }
                            refresh();
                        }));
            }
            set(31, Items.of(Material.TNT).name("#FF0000ᴡɪᴘᴇ ѕᴇʟᴇᴄᴛᴇᴅ")
                    .lore("#AAAAAA" + selected.size() + " selected", "#FF5555Shift-click to confirm").build(), event -> {
                        if (!event.isShiftClick() || selected.isEmpty()) {
                            return;
                        }
                        wipe(target, selected);
                        getPlayer().closeInventory();
                        msg(getPlayer(), "staff.wiped", "player", target.getName(), "count", selected.size());
                    });
            fillEmpty(Items.blackPane());
        }
    }
}
