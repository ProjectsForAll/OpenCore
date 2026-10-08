package gg.drak.opendonut.credits;

import gg.drak.opendonut.OpenDonut;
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

/** {@code /creditshop} — spend credits on chat tags, ranks and command packages. */
final class CreditShopCommand extends OdCommand {
    private final CreditsModule credits = OpenDonut.getInstance().getCredits();

    CreditShopCommand() {
        super("creditshop", "credits");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null && permitted(ctx, "donutcredits.use")) {
            new Main(player).open();
        }
    }

    private ItemStack balance(Player player) {
        return Items.of(Material.SUNFLOWER).name("#FFD700ʏᴏᴜʀ ᴄʀᴇᴅɪᴛѕ")
                .lore("#AAAAAABalance: #FFD700" + credits.format(credits.balance(player.getUniqueId()))).build();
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
            super(player, "#FFD700ᴄʀᴇᴅɪᴛ ѕʜᴏᴘ", 3);
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            set(4, balance(getPlayer()));
            set(11, Items.of(Material.NAME_TAG).name("#38C1FCᴛᴀɢѕ")
                    .lore("#AAAAAABuy chat tags with credits.", "", "#00FC88Click to browse").build(),
                    Click.of(() -> new Tags(getPlayer()).open()));
            set(13, Items.of(Material.DIAMOND).name("#55FFFFʀᴀɴᴋѕ")
                    .lore("#AAAAAABuy ranks with credits.", "", "#00FC88Click to browse").build(),
                    Click.of(() -> new Ranks(getPlayer()).open()));
            set(15, Items.of(Material.CHEST).name("#FFED6Aᴘᴀᴄᴋᴀɢᴇѕ")
                    .lore("#AAAAAABuy packages with credits.", "", "#00FC88Click to browse").build(),
                    Click.of(() -> new Packages(getPlayer()).open()));
        }
    }

    private final class Tags extends PagedMenu<CreditShop.TagOffer> {
        Tags(Player player) {
            super(player, "#38C1FCᴄʀᴇᴅɪᴛ ѕʜᴏᴘ » ᴛᴀɢѕ", 6);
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
                    .lore("#AAAAAAPrice: #FFD700" + credits.format(offer.price()) + " credits", "",
                            owned ? "#00FC88Owned" : "#00FC88Click to buy")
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
            super(player, "#55FFFFᴄʀᴇᴅɪᴛ ѕʜᴏᴘ » ʀᴀɴᴋѕ", 6);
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
                    .lore("#AAAAAAPrice: #FFD700" + credits.format(rank.price) + " credits", "",
                            owned ? "#00FC88Owned" : "#00FC88Click to buy")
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
            super(player, "#FFED6Aᴄʀᴇᴅɪᴛ ѕʜᴏᴘ » ᴘᴀᴄᴋᴀɢᴇѕ", 6);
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
            return Items.of(pack.icon).name(pack.displayName)
                    .lore("#AAAAAAPrice: #FFD700" + credits.format(pack.price) + " credits", "", "#00FC88Click to buy")
                    .build();
        }

        @Override
        protected void onClick(CreditShop.Package pack, InventoryClickEvent event) {
            report(getPlayer(), credits.getShop().buyPackage(getPlayer(), pack), pack.displayName, pack.price);
            refresh();
        }
    }
}
