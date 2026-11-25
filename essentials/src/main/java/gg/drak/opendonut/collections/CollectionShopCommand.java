package gg.drak.opendonut.collections;

import gg.drak.opendonut.OpenDonutEssentials;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /collectionshop}: the collection shop, also opened from {@code /collections}. */
final class CollectionShopCommand extends OdCommand {
    static final String PERMISSION = "donutsmpcore.collections.shop";

    CollectionShopCommand() {
        super("collectionshop", "collections");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null || !permitted(ctx, PERMISSION)) {
            return;
        }
        OpenDonutEssentials.get().getCollections().getShop().open(player);
    }
}
