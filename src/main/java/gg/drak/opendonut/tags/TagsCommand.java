package gg.drak.opendonut.tags;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** {@code /tags} — pick the active chat tag. */
final class TagsCommand extends OdCommand {
    private final TagModule tags;

    TagsCommand(DonutSMPCore plugin, TagModule tags) {
        super(plugin, "tags", "tags");
        this.tags = tags;
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null) {
            new TagsMenu(player).open();
        }
    }

    private final class TagsMenu extends PagedMenu<String> {
        TagsMenu(Player player) {
            super(player, "#38C1FCᴄʜᴀᴛ ᴛᴀɢѕ", 6);
        }

        @Override
        protected List<String> entries() {
            return tags.usable(getPlayer());
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            border(Items.blackPane());
            if (entries().isEmpty()) {
                set(22, Items.of(Material.BARRIER).name("#FF5555No tags available")
                        .lore("#AAAAAAEarn or buy tags in #FFD700/creditshop#AAAAAA.").build());
            }
            set(49, Items.of(Material.GRAY_DYE).name("#FF5555ᴄʟᴇᴀʀ ᴛᴀɢ").lore("#AAAAAAClick to remove your active tag").build(),
                    Menu.Click.of(() -> {
                        tags.clear(getPlayer().getUniqueId());
                        msg(getPlayer(), "tags.cleared");
                        refresh();
                    }));
        }

        @Override
        protected ItemStack render(String tagId) {
            boolean selected = tagId.equals(tags.activeId(getPlayer().getUniqueId()));
            return Items.of(selected ? Material.LIME_DYE : Material.NAME_TAG)
                    .name(tags.display(tagId))
                    .lore("#AAAAAAId: &f" + tagId, "", selected ? "#00FC88Currently active" : "#38C1FCClick to activate")
                    .build();
        }

        @Override
        protected void onClick(String tagId, InventoryClickEvent event) {
            if (tags.select(getPlayer(), tagId)) {
                msg(getPlayer(), "tags.selected", "tag", tags.display(tagId));
            } else {
                msg(getPlayer(), "tags.no-access");
            }
            refresh();
        }
    }
}
