package gg.drak.opendonut.credits;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /gift <player>} — buy a rank or chat tag from the credit shop for another online
 * player, with the same offers and prices as {@code /creditshop}. Every gift asks for
 * confirmation before the credits are taken, and is counted in {@link GiftStats}.
 */
final class GiftCommand extends OdCommand {
    private static final String GIFT = "donutcredits.gift";
    private final CreditsModule credits = OpenDonut.getInstance().getCredits();

    GiftCommand() {
        super("gift", "credits");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null || !permitted(ctx, GIFT)) {
            return;
        }
        if (argCount(ctx) < 1) {
            msg(ctx, "gift.usage");
            return;
        }
        Player target = online(ctx, arg(ctx, 0));
        if (target == null) {
            return;
        }
        if (target.equals(player)) {
            msg(ctx, "gift.self");
            return;
        }
        new Main(player, target).open();
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
    }

    private ItemStack balance(Player player) {
        return Items.of(Material.SUNFLOWER).name("#FFD700ʏᴏᴜʀ ᴄʀᴇᴅɪᴛѕ")
                .lore("#AAAAAABalance: #FFD700" + credits.format(credits.balance(player.getUniqueId()))).build();
    }

    private ItemStack recipient(Player target) {
        return Items.head(target).name("#FF77FF" + target.getName())
                .lore("#AAAAAAYou are choosing a gift", "#AAAAAAfor this player.").build();
    }

    /** The menu is closed and the sender told when the recipient left while it was open. */
    private boolean recipientLeft(Player player, Player target) {
        if (target.isOnline()) {
            return false;
        }
        player.closeInventory();
        msg(player, "gift.recipient-offline", "player", target.getName());
        return true;
    }

    private void give(Player player, Player target, GiftStats.Kind kind, String itemId, String item, long price) {
        CreditShop.Result result = kind == GiftStats.Kind.RANK
                ? credits.getShop().buyRank(player, target, credits.getShop().rank(itemId))
                : credits.getShop().buyTag(player, target, itemId);
        switch (result) {
            case SUCCESS -> {
                credits.getGifts().record(player, target, kind, itemId, price);
                String formatted = credits.format(price);
                msg(player, "gift.sent", "player", target.getName(), "item", item, "price", formatted);
                msg(target, "gift.received", "player", player.getName(), "item", item);
                if (plugin.getConf().bool("credits.broadcast-gifts", true)) {
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        if (!online.equals(player) && !online.equals(target)) {
                            msg(online, "gift.broadcast", "sender", player.getName(), "player", target.getName(), "item", item);
                        }
                    }
                }
            }
            case OWNED -> msg(player, "gift.owned", "player", target.getName());
            case INSUFFICIENT -> msg(player, "credits.insufficient");
            case UNAVAILABLE -> msg(player, "credits.purchase-unavailable");
        }
    }

    private final class Main extends Menu {
        private final Player target;

        Main(Player player, Player target) {
            super(player, "#FF77FFɢɪꜰᴛ » " + target.getName(), 3);
            this.target = target;
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            set(4, balance(getPlayer()));
            set(11, Items.of(Material.DIAMOND).name("#55FFFFʀᴀɴᴋѕ")
                    .lore("#AAAAAAGift a rank with credits.", "", "#00FC88Click to browse").build(),
                    Click.of(() -> {
                        if (!recipientLeft(getPlayer(), target)) {
                            new Ranks(getPlayer(), target).open();
                        }
                    }));
            set(13, recipient(target));
            set(15, Items.of(Material.NAME_TAG).name("#38C1FCᴛᴀɢѕ")
                    .lore("#AAAAAAGift a chat tag with credits.", "", "#00FC88Click to browse").build(),
                    Click.of(() -> {
                        if (!recipientLeft(getPlayer(), target)) {
                            new Tags(getPlayer(), target).open();
                        }
                    }));
            GiftStats.Counts counts = credits.getGifts().counts(getPlayer().getUniqueId());
            set(22, Items.of(Material.BOOK).name("#FF77FFʏᴏᴜʀ ɢɪꜰᴛѕ")
                    .lore("#AAAAAAGifts sent: #FFFFFF" + Numbers.grouped(counts.total()),
                            "#AAAAAARanks gifted: #FFFFFF" + Numbers.grouped(counts.of(GiftStats.Kind.RANK)),
                            "#AAAAAATags gifted: #FFFFFF" + Numbers.grouped(counts.of(GiftStats.Kind.TAG)))
                    .build());
        }
    }

    private final class Ranks extends PagedMenu<CreditShop.Rank> {
        private final Player target;

        Ranks(Player player, Player target) {
            super(player, "#55FFFFɢɪꜰᴛ » ʀᴀɴᴋѕ", 6);
            this.target = target;
        }

        @Override
        protected List<CreditShop.Rank> entries() {
            return credits.getShop().ranks(true);
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(4, recipient(target));
            set(49, Items.back(), Click.of(() -> new Main(getPlayer(), target).open()));
        }

        @Override
        protected ItemStack render(CreditShop.Rank rank) {
            boolean owned = target.isOnline() && credits.getShop().ownsRank(target, rank);
            return Items.of(owned ? Material.GRAY_DYE : rank.icon).name(rank.displayName)
                    .lore("#AAAAAAPrice: #FFD700" + credits.format(rank.price) + " credits",
                            "#AAAAAAGifted by you: #FFFFFF" + Numbers.grouped(
                                    credits.getGifts().counts(getPlayer().getUniqueId()).of(GiftStats.Kind.RANK, rank.id)),
                            "", owned ? "#FF5555" + target.getName() + " already has this rank" : "#00FC88Click to gift")
                    .build();
        }

        @Override
        protected void onClick(CreditShop.Rank rank, InventoryClickEvent event) {
            if (recipientLeft(getPlayer(), target)) {
                return;
            }
            if (credits.getShop().ownsRank(target, rank)) {
                msg(getPlayer(), "gift.owned", "player", target.getName());
                return;
            }
            new Confirm(getPlayer(), target, GiftStats.Kind.RANK, rank.id, rank.displayName, rank.icon, rank.price).open();
        }
    }

    private final class Tags extends PagedMenu<CreditShop.TagOffer> {
        private final Player target;

        Tags(Player player, Player target) {
            super(player, "#38C1FCɢɪꜰᴛ » ᴛᴀɢѕ", 6);
            this.target = target;
        }

        @Override
        protected List<CreditShop.TagOffer> entries() {
            return credits.getShop().tagsForSale();
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(4, recipient(target));
            set(49, Items.back(), Click.of(() -> new Main(getPlayer(), target).open()));
        }

        @Override
        protected ItemStack render(CreditShop.TagOffer offer) {
            boolean owned = target.isOnline() && credits.getTags().canUse(target, offer.tagId());
            return Items.of(owned ? Material.GRAY_DYE : Material.NAME_TAG)
                    .name(credits.getTags().display(offer.tagId()))
                    .lore("#AAAAAAPrice: #FFD700" + credits.format(offer.price()) + " credits",
                            "#AAAAAAGifted by you: #FFFFFF" + Numbers.grouped(
                                    credits.getGifts().counts(getPlayer().getUniqueId()).of(GiftStats.Kind.TAG, offer.tagId())),
                            "", owned ? "#FF5555" + target.getName() + " already has this tag" : "#00FC88Click to gift")
                    .build();
        }

        @Override
        protected void onClick(CreditShop.TagOffer offer, InventoryClickEvent event) {
            if (recipientLeft(getPlayer(), target)) {
                return;
            }
            if (credits.getTags().canUse(target, offer.tagId())) {
                msg(getPlayer(), "gift.owned", "player", target.getName());
                return;
            }
            new Confirm(getPlayer(), target, GiftStats.Kind.TAG, offer.tagId(),
                    credits.getTags().display(offer.tagId()), Material.NAME_TAG, offer.price()).open();
        }
    }

    private final class Confirm extends Menu {
        private final Player target;
        private final GiftStats.Kind kind;
        private final String itemId;
        private final String item;
        private final Material icon;
        private final long price;
        /** Set by the first confirm click, so a double click cannot pay twice before LuckPerms applies a rank. */
        private boolean done;

        Confirm(Player player, Player target, GiftStats.Kind kind, String itemId, String item, Material icon, long price) {
            super(player, "#FF77FFᴄᴏɴꜰɪʀᴍ ɢɪꜰᴛ", 3);
            this.target = target;
            this.kind = kind;
            this.itemId = itemId;
            this.item = item;
            this.icon = icon;
            this.price = price;
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            set(4, balance(getPlayer()));
            set(11, Items.of(Material.LIME_STAINED_GLASS_PANE).name("#00FC88ᴄᴏɴꜰɪʀᴍ")
                    .lore("#AAAAAAGift " + item + " #AAAAAAto #FF77FF" + target.getName(),
                            "#AAAAAAfor #FFD700" + credits.format(price) + " #AAAAAAcredits.").build(),
                    Click.of(this::confirm));
            set(13, Items.of(icon).name(item).lore("#AAAAAAPrice: #FFD700" + credits.format(price) + " credits",
                    "#AAAAAARecipient: #FF77FF" + target.getName()).build());
            set(15, Items.of(Material.RED_STAINED_GLASS_PANE).name("#FF5555ᴄᴀɴᴄᴇʟ").build(),
                    Click.of(() -> new Main(getPlayer(), target).open()));
        }

        private void confirm() {
            if (done) {
                return;
            }
            done = true;
            getPlayer().closeInventory();
            if (!recipientLeft(getPlayer(), target)) {
                give(getPlayer(), target, kind, itemId, item, price);
            }
        }
    }
}
