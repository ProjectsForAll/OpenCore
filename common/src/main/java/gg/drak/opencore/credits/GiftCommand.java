package gg.drak.opencore.credits;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /gift <player>} — buy a rank, chat tag or package from the credit shop for another online
 * player, with the same offers and prices as {@code /creditshop}. Every gift asks for
 * confirmation before the credits are taken, and is counted in {@link GiftStats}.
 */
final class GiftCommand extends OcCommand {
    private static final String GIFT = "opencore.commands.gift.default";
    private final CreditsModule credits = OpenCore.getInstance().getCredits();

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
        return Items.of(Material.SUNFLOWER).name(Lang.text("menus.credit-shop.balance.name"))
                .lore(Lang.lines("menus.credit-shop.balance.lore", "balance", credits.format(credits.balance(player.getUniqueId())))).build();
    }

    private ItemStack recipient(Player target) {
        return Items.head(target).name(Lang.text("menus.gift.recipient.name", "player", target.getName()))
                .lore(Lang.lines("menus.gift.recipient.lore", "player", target.getName())).build();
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
        CreditShop.Result result = switch (kind) {
            case RANK -> credits.getShop().buyRank(player, target, credits.getShop().rank(itemId));
            case TAG -> credits.getShop().buyTag(player, target, itemId);
            case PACKAGE -> credits.getShop().buyPackage(player, target, credits.getShop().pack(itemId));
        };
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
            super(player, Lang.text("menus.gift.title", "player", target.getName()), 3);
            this.target = target;
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            set(3, balance(getPlayer()));
            set(5, recipient(target));
            set(11, Items.of(Material.DIAMOND).name(Lang.text("menus.gift.ranks.name"))
                    .lore(Lang.lines("menus.gift.ranks.lore")).build(),
                    Click.of(() -> {
                        if (!recipientLeft(getPlayer(), target)) {
                            new Ranks(getPlayer(), target).open();
                        }
                    }));
            set(13, Items.of(Material.NAME_TAG).name(Lang.text("menus.gift.tags.name"))
                    .lore(Lang.lines("menus.gift.tags.lore")).build(),
                    Click.of(() -> {
                        if (!recipientLeft(getPlayer(), target)) {
                            new Tags(getPlayer(), target).open();
                        }
                    }));
            set(15, Items.of(Material.CHEST).name(Lang.text("menus.gift.packages.name"))
                    .lore(Lang.lines("menus.gift.packages.lore")).build(),
                    Click.of(() -> {
                        if (!recipientLeft(getPlayer(), target)) {
                            new Packages(getPlayer(), target).open();
                        }
                    }));
            GiftStats.Counts counts = credits.getGifts().counts(getPlayer().getUniqueId());
            set(22, Items.of(Material.BOOK).name(Lang.text("menus.gift.stats.name"))
                    .lore(Lang.lines("menus.gift.stats.lore", "total", Numbers.grouped(counts.total()),
                            "ranks", Numbers.grouped(counts.of(GiftStats.Kind.RANK)),
                            "tags", Numbers.grouped(counts.of(GiftStats.Kind.TAG)),
                            "packages", Numbers.grouped(counts.of(GiftStats.Kind.PACKAGE))))
                    .build());
        }
    }

    private final class Ranks extends PagedMenu<CreditShop.Rank> {
        private final Player target;

        Ranks(Player player, Player target) {
            super(player, Lang.text("menus.gift.ranks-title"), 6);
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
                    .lore(Lang.lines("menus.gift.rank-offer-lore", "price", credits.format(rank.price),
                            "duration", rank.durationText(),
                            "gifted", Numbers.grouped(credits.getGifts().counts(getPlayer().getUniqueId()).of(GiftStats.Kind.RANK, rank.id)),
                            "action", Lang.either(owned, "menus.gift.already-has-rank", "menus.gift.click-to-gift", "player", target.getName())))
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
            super(player, Lang.text("menus.gift.tags-title"), 6);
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
                    .lore(Lang.lines("menus.gift.offer-lore", "price", credits.format(offer.price()),
                            "gifted", Numbers.grouped(credits.getGifts().counts(getPlayer().getUniqueId()).of(GiftStats.Kind.TAG, offer.tagId())),
                            "action", Lang.either(owned, "menus.gift.already-has-tag", "menus.gift.click-to-gift", "player", target.getName())))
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

    private final class Packages extends PagedMenu<CreditShop.Package> {
        private final Player target;

        Packages(Player player, Player target) {
            super(player, Lang.text("menus.gift.packages-title"), 6);
            this.target = target;
        }

        @Override
        protected List<CreditShop.Package> entries() {
            return credits.getShop().packages(true);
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
        protected ItemStack render(CreditShop.Package pack) {
            boolean owned = target.isOnline() && credits.getShop().ownsPackage(target, pack);
            return Items.of(owned ? Material.GRAY_DYE : pack.icon).name(pack.displayName)
                    .lore(Lang.lines("menus.gift.offer-lore", "price", credits.format(pack.price),
                            "gifted", Numbers.grouped(credits.getGifts().counts(getPlayer().getUniqueId()).of(GiftStats.Kind.PACKAGE, pack.id)),
                            "action", Lang.either(owned, "menus.gift.already-has-package", "menus.gift.click-to-gift", "player", target.getName())))
                    .build();
        }

        @Override
        protected void onClick(CreditShop.Package pack, InventoryClickEvent event) {
            if (recipientLeft(getPlayer(), target)) {
                return;
            }
            if (credits.getShop().ownsPackage(target, pack)) {
                msg(getPlayer(), "gift.owned", "player", target.getName());
                return;
            }
            new Confirm(getPlayer(), target, GiftStats.Kind.PACKAGE, pack.id, pack.displayName, pack.icon, pack.price).open();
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
            super(player, Lang.text("menus.gift.confirm-title"), 3);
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
            set(11, Items.of(Material.LIME_STAINED_GLASS_PANE).name(Lang.text("menus.gift.confirm.name"))
                    .lore(Lang.lines("menus.gift.confirm.lore", "item", item, "player", target.getName(),
                            "price", credits.format(price))).build(),
                    Click.of(this::confirm));
            set(13, Items.of(icon).name(item).lore(Lang.lines("menus.gift.summary-lore", "price", credits.format(price),
                    "player", target.getName())).build());
            set(15, Items.of(Material.RED_STAINED_GLASS_PANE).name(Lang.text("menus.gift.cancel")).build(),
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
