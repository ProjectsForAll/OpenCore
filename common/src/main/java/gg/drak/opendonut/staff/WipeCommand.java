package gg.drak.opendonut.staff;

import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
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
    /** One choice in the menu: what it is called and how it resets a player. */
    record Part(Material icon, String label, Consumer<OfflinePlayer> wipe) {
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

    /**
     * The built-in choices for the features this edition runs, followed by those other
     * features added through the staff module.
     */
    private List<Part> parts() {
        List<Part> parts = new ArrayList<>();
        if (plugin.getEconomy() != null) {
            parts.add(new Part(Material.EMERALD, "ᴍᴏɴᴇʏ", target -> plugin.getEconomy().reset(target.getUniqueId())));
        }
        if (plugin.getShards() != null) {
            parts.add(new Part(Material.AMETHYST_SHARD, "ѕʜᴀʀᴅѕ", target -> plugin.getShards().getStore().reset(target.getUniqueId())));
        }
        if (plugin.getCredits() != null) {
            parts.add(new Part(Material.SUNFLOWER, "ᴄʀᴇᴅɪᴛѕ", target -> plugin.getCredits().getStore().set(target.getUniqueId(), 0)));
        }
        if (plugin.getHomes() != null) {
            parts.add(new Part(Material.RED_BED, "ʜᴏᴍᴇѕ", target -> plugin.getHomes().wipe(target.getUniqueId())));
        }
        if (plugin.getTeams() != null) {
            parts.add(new Part(Material.WHITE_BANNER, "ᴛᴇᴀᴍ", target -> plugin.getTeams().wipe(target.getUniqueId())));
        }
        parts.add(new Part(Material.CHEST, "ɪɴᴠᴇɴᴛᴏʀʏ", this::wipeInventory));
        if (plugin.getEnderChests() != null) {
            parts.add(new Part(Material.ENDER_CHEST, "ᴇxᴛʀᴀ ᴇɴᴅᴇʀ ᴄʜᴇѕᴛ", this::wipeEnderChest));
        }
        parts.add(new Part(Material.BOOK, "ѕᴛᴀᴛѕ", target -> plugin.getStats().wipe(target.getUniqueId())));
        if (plugin.getTags() != null) {
            parts.add(new Part(Material.NAME_TAG, "ᴛᴀɢѕ", target -> plugin.getTags().wipe(target.getUniqueId())));
        }
        parts.add(new Part(Material.OAK_SIGN, "ɴɪᴄᴋɴᴀᴍᴇ", target -> plugin.getDisplay().wipe(target.getUniqueId())));
        parts.add(new Part(Material.COMPARATOR, "ѕᴇᴛᴛɪɴɢѕ", target -> plugin.getPlayerSettings().wipe(target.getUniqueId())));
        parts.add(new Part(Material.COMPASS, "ʙᴀᴄᴋ ʟᴏᴄᴀᴛɪᴏɴѕ", target -> plugin.getLocations().wipe(target.getUniqueId())));
        parts.add(new Part(Material.GOLDEN_HELMET, "ɢᴏᴅ / ꜰʟʏ / ꜰʀᴇᴇᴢᴇ", target -> plugin.getStaff().wipe(target.getUniqueId())));
        if (plugin.getBackups() != null) {
            parts.add(new Part(Material.BARREL, "ɪɴᴠᴇɴᴛᴏʀʏ ʙᴀᴄᴋᴜᴘѕ", target -> plugin.getBackups().wipe(target.getUniqueId())));
        }
        parts.addAll(plugin.getStaff().getExtraWipeParts());
        return parts;
    }

    private void wipeInventory(OfflinePlayer target) {
        Player online = target.getPlayer();
        if (online != null) {
            online.getInventory().clear();
            online.setLevel(0);
            online.setExp(0);
        } else {
            plugin.getInventories().writePending(target.getUniqueId(), new ItemStack[InventoryStore.SIZE]);
        }
    }

    private void wipeEnderChest(OfflinePlayer target) {
        Player online = target.getPlayer();
        if (online != null) {
            online.getEnderChest().clear();
        }
        plugin.getEnderChests().wipe(target.getUniqueId());
    }

    private final class WipeMenu extends Menu {
        private final OfflinePlayer target;
        private final List<Part> parts = parts();
        private final Set<Part> selected = new LinkedHashSet<>();

        WipeMenu(Player staff, OfflinePlayer target) {
            super(staff, "#FF5555ᴡɪᴘᴇ » " + target.getName(), 5);
            this.target = target;
        }

        @Override
        protected void draw() {
            int[] slots = PagedMenu.innerSlots(5);
            for (int i = 0; i < parts.size() && i < slots.length; i++) {
                Part part = parts.get(i);
                boolean on = selected.contains(part);
                set(slots[i], Items.of(on ? part.icon() : Material.GRAY_DYE)
                        .name((on ? "#FF5555" : "#AAAAAA") + part.label())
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
                        for (Part part : selected) {
                            part.wipe().accept(target);
                        }
                        getPlayer().closeInventory();
                        msg(getPlayer(), "staff.wiped", "player", target.getName(), "count", selected.size());
                    });
            fillEmpty(Items.blackPane());
        }
    }
}
