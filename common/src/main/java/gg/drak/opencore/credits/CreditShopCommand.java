package gg.drak.opencore.credits;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.gui.PagedMenu;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** {@code /creditshop} — spend credits on chat tags, ranks and command packages. */
final class CreditShopCommand extends OcCommand {
    private final CreditsModule credits = OpenCore.getInstance().getCredits();

    CreditShopCommand() {
        super("creditshop", "credits");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null && permitted(ctx, "opencore.commands.creditshop.default")) {
            new Main(player).open();
        }
    }

    private ItemStack balance(Player player) {
        return Items.of(Material.SUNFLOWER).name(Lang.text("menus.credit-shop.balance.name"))
                .lore(Lang.lines("menus.credit-shop.balance.lore", "balance", credits.format(credits.balance(player.getUniqueId())))).build();
    }

    private void report(Player player, CreditShop.Result result, String item, long price) {
        switch (result) {
            case SUCCESS -> msg(player, "credits.purchase-success", "item", item, "price", credits.format(price));
            case OWNED -> msg(player, "credits.purchase-owned");
            case INSUFFICIENT -> msg(player, "credits.insufficient");
            case UNAVAILABLE -> msg(player, "credits.purchase-unavailable");
        }
    }

    private final class Main extends Menu {
        Main(Player player) {
            super(player, Lang.text("menus.credit-shop.title"), 3);
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            set(4, balance(getPlayer()));
            set(11, Items.of(Material.NAME_TAG).name(Lang.text("menus.credit-shop.tags.name"))
                    .lore(Lang.lines("menus.credit-shop.tags.lore")).build(),
                    Click.of(() -> new Tags(getPlayer()).open()));
            set(13, Items.of(Material.DIAMOND).name(Lang.text("menus.credit-shop.ranks.name"))
                    .lore(Lang.lines("menus.credit-shop.ranks.lore")).build(),
                    Click.of(() -> new Ranks(getPlayer()).open()));
            set(15, Items.of(Material.CHEST).name(Lang.text("menus.credit-shop.packages.name"))
                    .lore(Lang.lines("menus.credit-shop.packages.lore")).build(),
                    Click.of(() -> new Packages(getPlayer()).open()));
        }
    }

    private final class Tags extends PagedMenu<CreditShop.TagOffer> {
        Tags(Player player) {
            super(player, Lang.text("menus.credit-shop.tags-title"), 6);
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
            set(4, balance(getPlayer()));
            set(49, Items.back(), Click.of(() -> new Main(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(CreditShop.TagOffer offer) {
            boolean owned = credits.getTags().canUse(getPlayer(), offer.tagId());
            return Items.of(owned ? Material.LIME_DYE : Material.NAME_TAG)
                    .name(credits.getTags().display(offer.tagId()))
                    .lore(Lang.lines("menus.credit-shop.offer-lore", "price", credits.format(offer.price()),
                            "action", Lang.either(owned, "menus.credit-shop.owned", "menus.credit-shop.click-to-buy")))
                    .build();
        }

        @Override
        protected void onClick(CreditShop.TagOffer offer, InventoryClickEvent event) {
            report(getPlayer(), credits.getShop().buyTag(getPlayer(), getPlayer(), offer.tagId()),
                    credits.getTags().display(offer.tagId()), offer.price());
            refresh();
        }
    }

    private final class Ranks extends PagedMenu<CreditShop.Rank> {
        Ranks(Player player) {
            super(player, Lang.text("menus.credit-shop.ranks-title"), 6);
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
            set(4, balance(getPlayer()));
            set(49, Items.back(), Click.of(() -> new Main(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(CreditShop.Rank rank) {
            boolean owned = credits.getShop().ownsRank(getPlayer(), rank);
            return Items.of(owned ? Material.LIME_DYE : rank.icon).name(rank.displayName)
                    .lore(Lang.lines("menus.credit-shop.rank-offer-lore", "price", credits.format(rank.price),
                            "duration", rank.durationText(),
                            "action", Lang.either(owned, "menus.credit-shop.owned", "menus.credit-shop.click-to-buy")))
                    .build();
        }

        @Override
        protected void onClick(CreditShop.Rank rank, InventoryClickEvent event) {
            report(getPlayer(), credits.getShop().buyRank(getPlayer(), getPlayer(), rank), rank.displayName, rank.price);
            refresh();
        }
    }

    private final class Packages extends PagedMenu<CreditShop.Package> {
        Packages(Player player) {
            super(player, Lang.text("menus.credit-shop.packages-title"), 6);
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
            set(4, balance(getPlayer()));
            set(49, Items.back(), Click.of(() -> new Main(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(CreditShop.Package pack) {
            boolean owned = credits.getShop().ownsPackage(getPlayer(), pack);
            return Items.of(owned ? Material.LIME_DYE : pack.icon).name(pack.displayName)
                    .lore(Lang.lines("menus.credit-shop.offer-lore", "price", credits.format(pack.price),
                            "action", Lang.either(owned, "menus.credit-shop.owned", "menus.credit-shop.click-to-buy")))
                    .build();
        }

        @Override
        protected void onClick(CreditShop.Package pack, InventoryClickEvent event) {
            report(getPlayer(), credits.getShop().buyPackage(getPlayer(), getPlayer(), pack), pack.displayName, pack.price);
            refresh();
        }
    }
}
