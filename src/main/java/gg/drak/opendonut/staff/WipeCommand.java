package gg.drak.opendonut.staff;

import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import host.plas.bou.commands.CommandContext;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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
    @RequiredArgsConstructor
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
        BACKUPS(Material.BARREL, "ɪɴᴠᴇɴᴛᴏʀʏ ʙᴀᴄᴋᴜᴘѕ"),
        KARMA(Material.NETHER_STAR, "ᴋᴀʀᴍᴀ"),
        COLLECTIONS(Material.BOOKSHELF, "ᴄᴏʟʟᴇᴄᴛɪᴏɴѕ"),
        BOUNTY(Material.GOLD_INGOT, "ʙᴏᴜɴᴛʏ"),
        PACIFISM(Material.SHIELD, "ᴘᴠᴘ ᴛᴏɢɢʟᴇ"),
        COMMUNITY_GOALS(Material.NETHER_STAR, "ᴄᴏᴍᴍᴜɴɪᴛʏ ɢᴏᴀʟ ѕᴄᴏʀᴇѕ"),
        ORDERS(Material.WRITABLE_BOOK, "ᴏʀᴅᴇʀѕ (ɴᴏ ʀᴇꜰᴜɴᴅ)");

        private final Material icon;
        private final String label;
    }

    public WipeCommand() {
        super("wipe");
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
                case MONEY -> plugin.getEconomy().reset(uuid);
                case SHARDS -> plugin.getShards().getStore().reset(uuid);
                case CREDITS -> plugin.getCredits().getStore().set(uuid, 0);
                case HOMES -> plugin.getHomes().wipe(uuid);
                case TEAM -> plugin.getTeams().wipe(uuid);
                case INVENTORY -> {
                    if (online != null) {
                        online.getInventory().clear();
                        online.setLevel(0);
                        online.setExp(0);
                    } else {
                        plugin.getInventories().writePending(uuid, new ItemStack[InventoryStore.SIZE]);
                    }
                }
                case ENDERCHEST -> {
                    if (online != null) {
                        online.getEnderChest().clear();
                    }
                    plugin.getEnderChests().wipe(uuid);
                }
                case STATS -> {
                    plugin.getStats().wipe(uuid);
                    if (plugin.getProgression() != null) {
                        plugin.getProgression().wipe(uuid);
                    }
                }
                case TAGS -> plugin.getTags().wipe(uuid);
                case NICKNAME -> plugin.getDisplay().wipe(uuid);
                case SETTINGS -> plugin.getPlayerSettings().wipe(uuid);
                case LOCATIONS -> plugin.getLocations().wipe(uuid);
                case STAFF_STATE -> plugin.getStaff().wipe(uuid);
                case BACKUPS -> plugin.getBackups().wipe(uuid);
                case KARMA -> plugin.getKarma().wipe(uuid);
                case COLLECTIONS -> plugin.getCollections().wipe(uuid);
                case BOUNTY -> plugin.getBounties().wipe(uuid);
                case PACIFISM -> plugin.getPacifism().wipe(uuid);
                case COMMUNITY_GOALS -> plugin.getCommunityGoals().wipe(uuid);
                case ORDERS -> plugin.getOrders().wipe(uuid);
            }
        }
    }

    private final class WipeMenu extends Menu {
        private final OfflinePlayer target;
        private final Set<Part> selected = EnumSet.noneOf(Part.class);

        WipeMenu(Player staff, OfflinePlayer target) {
            super(staff, "#FF5555ᴡɪᴘᴇ » " + target.getName(), 5);
            this.target = target;
        }

        @Override
        protected void draw() {
            Part[] parts = Part.values();
            int[] slots = PagedMenu.innerSlots(5);
            for (int i = 0; i < parts.length && i < slots.length; i++) {
                Part part = parts[i];
                boolean on = selected.contains(part);
                set(slots[i], Items.of(on ? part.icon : Material.GRAY_DYE)
                        .name((on ? "#FF5555" : "#AAAAAA") + part.label)
                        .lore(on ? "#FF5555Will be wiped" : "#AAAAAAClick to select").build(),
                        Click.of(() -> {
                            if (!selected.remove(part)) {
                                selected.add(part);
                            }
                            refresh();
                        }));
            }
            set(40, Items.of(Material.TNT).name("#FF0000ᴡɪᴘᴇ ѕᴇʟᴇᴄᴛᴇᴅ")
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
