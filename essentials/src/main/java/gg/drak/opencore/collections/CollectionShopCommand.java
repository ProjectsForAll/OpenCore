package gg.drak.opencore.collections;

import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /collectionshop}: the collection shop, also opened from {@code /collections}. */
final class CollectionShopCommand extends OcCommand {
    static final String PERMISSION = "opencore.commands.collectionshop.default";

    CollectionShopCommand() {
        super("collectionshop", "collections");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null || !permitted(ctx, PERMISSION)) {
            return;
        }
        OpenCoreEssentials.get().getCollections().getShop().open(player);
    }
}
