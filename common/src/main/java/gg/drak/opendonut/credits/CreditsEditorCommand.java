package gg.drak.opendonut.credits;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.util.ChatPrompt;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /creditseditor} — put tags on sale, set prices, add ranks (LuckPerms groups),
 * and build command packages.
 * Prices, names and commands are typed in chat.
 */
final class CreditsEditorCommand extends OdCommand {
    private final CreditsModule credits = OpenDonut.getInstance().getCredits();

    CreditsEditorCommand() {
        super("creditseditor", "credits");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null && permitted(ctx, "donutcredits.admin")) {
            new Main(player).open();
        }
    }

    private static long parsePrice(String text) {
        try {
            return Math.max(0, Long.parseLong(text.trim()));
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private final class Main extends Menu {
        Main(Player player) {
            super(player, "#FFED6Aᴄʀᴇᴅɪᴛѕ ᴇᴅɪᴛᴏʀ", 3);
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            set(11, Items.of(Material.NAME_TAG).name("#38C1FCᴛᴀɢ ᴏꜰꜰᴇʀѕ")
                    .lore("#AAAAAAPut tags on sale and set prices.", "", "#00FC88Click to open").build(),
                    Click.of(() -> new TagEditor(getPlayer()).open()));
            set(13, Items.of(Material.DIAMOND).name("#55FFFFʀᴀɴᴋѕ")
                    .lore("#AAAAAASell LuckPerms groups as ranks.", "", "#00FC88Click to open").build(),
                    Click.of(() -> new RankList(getPlayer()).open()));
            set(15, Items.of(Material.CHEST).name("#FFED6Aᴘᴀᴄᴋᴀɢᴇѕ")
                    .lore("#AAAAAABuild command packages.", "", "#00FC88Click to open").build(),
                    Click.of(() -> new PackageList(getPlayer()).open()));
        }
    }

    private final class TagEditor extends PagedMenu<String> {
        TagEditor(Player player) {
            super(player, "#38C1FCᴇᴅɪᴛᴏʀ » ᴛᴀɢѕ", 6);
        }

        @Override
        protected List<String> entries() {
            return credits.getTags().ids();
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.back(), Click.of(() -> new Main(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(String tagId) {
            CreditShop.TagOffer offer = credits.getShop().tagOffer(tagId);
            return Items.of(offer.enabled() ? Material.LIME_DYE : Material.NAME_TAG)
                    .name(credits.getTags().display(tagId))
                    .lore("#AAAAAAId: &f" + tagId,
                            offer.enabled() ? "#00FC88For sale" : "#FF5555Not for sale",
                            "#AAAAAAPrice: #FFD700" + credits.format(offer.price()),
                            "", "#00FC88Left-click: set price", "#FFED6ARight-click: toggle for sale")
                    .build();
        }

        @Override
        protected void onClick(String tagId, InventoryClickEvent event) {
            CreditShop.TagOffer offer = credits.getShop().tagOffer(tagId);
            if (event.isRightClick()) {
                credits.getShop().saveTagOffer(new CreditShop.TagOffer(tagId, !offer.enabled(), offer.price()));
                msg(getPlayer(), offer.enabled() ? "credits.editor-tag-disabled" : "credits.editor-tag-enabled");
                refresh();
                return;
            }
            ChatPrompt.ask(getPlayer(), "#FFED6AType the price in credits for &f" + tagId, text -> {
                long price = parsePrice(text);
                if (price < 0) {
                    msg(getPlayer(), "credits.invalid-amount");
                } else {
                    credits.getShop().saveTagOffer(new CreditShop.TagOffer(tagId, offer.enabled(), price));
                }
                new TagEditor(getPlayer()).open();
            });
        }
    }

    private final class RankList extends PagedMenu<CreditShop.Rank> {
        RankList(Player player) {
            super(player, "#55FFFFᴇᴅɪᴛᴏʀ » ʀᴀɴᴋѕ", 6);
        }

        @Override
        protected List<CreditShop.Rank> entries() {
            return credits.getShop().ranks(false);
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.back(), Click.of(() -> new Main(getPlayer()).open()));
            set(51, Items.of(Material.LIME_STAINED_GLASS_PANE).name("#00FC88ᴀᴅᴅ ʀᴀɴᴋ")
                    .lore("#AAAAAAClick, then type the LuckPerms", "#AAAAAAgroup name in chat").build(), Click.of(this::create));
        }

        private void create() {
            ChatPrompt.ask(getPlayer(), "#FFED6AType the LuckPerms group this rank grants", text -> {
                String id = text.trim().toLowerCase(Locale.ROOT);
                if (!id.matches("[a-z0-9_.-]+") || !credits.getShop().createRank(id, "&f" + id)) {
                    msg(getPlayer(), "credits.editor-invalid-rank");
                    new RankList(getPlayer()).open();
                    return;
                }
                new RankEditor(getPlayer(), credits.getShop().rank(id)).open();
            });
        }

        @Override
        protected ItemStack render(CreditShop.Rank rank) {
            return Items.of(rank.icon).name(rank.displayName)
                    .lore("#AAAAAAGroup: &f" + rank.id,
                            "#AAAAAATier: &f" + rank.tier,
                            rank.enabled ? "#00FC88For sale" : "#FF5555Not for sale",
                            "#AAAAAAPrice: #FFD700" + credits.format(rank.price), "", "#00FC88Click to edit")
                    .build();
        }

        @Override
        protected void onClick(CreditShop.Rank rank, InventoryClickEvent event) {
            new RankEditor(getPlayer(), rank).open();
        }
    }

    private final class RankEditor extends Menu {
        private final CreditShop.Rank rank;

        RankEditor(Player player, CreditShop.Rank rank) {
            super(player, "#55FFFFʀᴀɴᴋ » " + rank.id, 3);
            this.rank = rank;
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            set(10, Items.of(rank.icon).name(rank.displayName).lore("#AAAAAAHold an item and click", "#AAAAAAto use it as the icon").build(),
                    Click.of(() -> {
                        ItemStack hand = getPlayer().getInventory().getItemInMainHand();
                        if (!hand.getType().isAir()) {
                            rank.icon = hand.getType();
                            credits.getShop().saveRank(rank);
                            refresh();
                        }
                    }));
            set(11, Items.of(Material.OAK_SIGN).name("#FFED6Aʀᴇɴᴀᴍᴇ").lore("#AAAAAACurrent: " + rank.displayName).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), "#FFED6AType the rank display name (colours allowed)", text -> {
                        rank.displayName = text;
                        credits.getShop().saveRank(rank);
                        new RankEditor(getPlayer(), rank).open();
                    })));
            set(12, Items.of(Material.GOLD_INGOT).name("#FFD700ᴘʀɪᴄᴇ: " + credits.format(rank.price))
                    .lore("#AAAAAAClick to change").build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), "#FFED6AType the price in credits", text -> {
                        long price = parsePrice(text);
                        if (price < 0) {
                            msg(getPlayer(), "credits.invalid-amount");
                        } else {
                            rank.price = price;
                            credits.getShop().saveRank(rank);
                        }
                        new RankEditor(getPlayer(), rank).open();
                    })));
            set(13, Items.of(Material.LADDER).name("#55FFFFᴛɪᴇʀ: " + rank.tier)
                    .lore("#AAAAAAHigher tiers outrank lower ones:", "#AAAAAAa player with a higher rank", "#AAAAAAcannot be sold a lower one.",
                            "", "#AAAAAAClick to change").build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), "#FFED6AType the tier (a whole number, higher outranks lower)", text -> {
                        long tier = parsePrice(text);
                        if (tier < 0 || tier > Integer.MAX_VALUE) {
                            msg(getPlayer(), "credits.invalid-amount");
                        } else {
                            rank.tier = (int) tier;
                            credits.getShop().saveRank(rank);
                        }
                        new RankEditor(getPlayer(), rank).open();
                    })));
            set(14, Items.of(rank.enabled ? Material.LIME_DYE : Material.GRAY_DYE)
                    .name(rank.enabled ? "#00FC88ꜰᴏʀ ѕᴀʟᴇ" : "#FF5555ɴᴏᴛ ꜰᴏʀ ѕᴀʟᴇ").lore("#AAAAAAClick to toggle").build(),
                    Click.of(() -> {
                        rank.enabled = !rank.enabled;
                        credits.getShop().saveRank(rank);
                        refresh();
                    }));
            set(16, Items.of(Material.BARRIER).name("#FF5555ᴅᴇʟᴇᴛᴇ ʀᴀɴᴋ").lore("#AAAAAAShift-right-click to delete").build(),
                    event -> {
                        if (event.getClick() == ClickType.SHIFT_RIGHT) {
                            credits.getShop().deleteRank(rank);
                            new RankList(getPlayer()).open();
                        }
                    });
            set(22, Items.back(), Click.of(() -> new RankList(getPlayer()).open()));
        }
    }

    private final class PackageList extends PagedMenu<CreditShop.Package> {
        PackageList(Player player) {
            super(player, "#FFED6Aᴇᴅɪᴛᴏʀ » ᴘᴀᴄᴋᴀɢᴇѕ", 6);
        }

        @Override
        protected List<CreditShop.Package> entries() {
            return credits.getShop().packages(false);
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.back(), Click.of(() -> new Main(getPlayer()).open()));
            set(51, Items.of(Material.LIME_STAINED_GLASS_PANE).name("#00FC88ᴄʀᴇᴀᴛᴇ ᴘᴀᴄᴋᴀɢᴇ")
                    .lore("#AAAAAAClick, then type an id in chat").build(), Click.of(this::create));
        }

        private void create() {
            ChatPrompt.ask(getPlayer(), "#FFED6AType the new package id (letters, numbers, - and _)", text -> {
                String id = text.toLowerCase(Locale.ROOT).replace(' ', '-');
                if (!id.matches("[a-z0-9_-]+") || !credits.getShop().createPackage(id, "&f" + id)) {
                    msg(getPlayer(), "credits.editor-invalid-package");
                    new PackageList(getPlayer()).open();
                    return;
                }
                new PackageEditor(getPlayer(), credits.getShop().pack(id)).open();
            });
        }

        @Override
        protected ItemStack render(CreditShop.Package pack) {
            return Items.of(pack.icon).name(pack.displayName)
                    .lore("#AAAAAAId: &f" + pack.id,
                            pack.enabled ? "#00FC88For sale" : "#FF5555Not for sale",
                            "#AAAAAAPrice: #FFD700" + credits.format(pack.price),
                            "#AAAAAACommands: &f" + pack.commands.size(), "", "#00FC88Click to edit")
                    .build();
        }

        @Override
        protected void onClick(CreditShop.Package pack, InventoryClickEvent event) {
            new PackageEditor(getPlayer(), pack).open();
        }
    }

    private final class PackageEditor extends PagedMenu<CreditShop.PackageCommand> {
        private final CreditShop.Package pack;

        PackageEditor(Player player, CreditShop.Package pack) {
            super(player, "#FFED6Aᴘᴀᴄᴋᴀɢᴇ » " + pack.id, 6);
            this.pack = pack;
        }

        @Override
        protected List<CreditShop.PackageCommand> entries() {
            return List.copyOf(pack.commands);
        }

        @Override
        protected int[] contentSlots() {
            return new int[]{19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
        }

        @Override
        protected void drawChrome() {
            set(10, Items.of(pack.icon).name(pack.displayName).lore("#AAAAAAHold an item and click", "#AAAAAAto use it as the icon").build(),
                    Click.of(() -> {
                        ItemStack hand = getPlayer().getInventory().getItemInMainHand();
                        if (!hand.getType().isAir()) {
                            pack.icon = hand.getType();
                            credits.getShop().savePackage(pack);
                            refresh();
                        }
                    }));
            set(12, Items.of(Material.OAK_SIGN).name("#FFED6Aʀᴇɴᴀᴍᴇ").lore("#AAAAAACurrent: " + pack.displayName).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), "#FFED6AType the package display name (colours allowed)", text -> {
                        pack.displayName = text;
                        credits.getShop().savePackage(pack);
                        new PackageEditor(getPlayer(), pack).open();
                    })));
            set(13, Items.of(Material.GOLD_INGOT).name("#FFD700ᴘʀɪᴄᴇ: " + credits.format(pack.price))
                    .lore("#AAAAAAClick to change").build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), "#FFED6AType the price in credits", text -> {
                        long price = parsePrice(text);
                        if (price < 0) {
                            msg(getPlayer(), "credits.invalid-amount");
                        } else {
                            pack.price = price;
                            credits.getShop().savePackage(pack);
                        }
                        new PackageEditor(getPlayer(), pack).open();
                    })));
            set(14, Items.of(pack.enabled ? Material.LIME_DYE : Material.GRAY_DYE)
                    .name(pack.enabled ? "#00FC88ꜰᴏʀ ѕᴀʟᴇ" : "#FF5555ɴᴏᴛ ꜰᴏʀ ѕᴀʟᴇ").lore("#AAAAAAClick to toggle").build(),
                    Click.of(() -> {
                        pack.enabled = !pack.enabled;
                        credits.getShop().savePackage(pack);
                        refresh();
                    }));
            set(16, Items.of(Material.LIME_STAINED_GLASS_PANE).name("#00FC88ᴀᴅᴅ ᴄᴏᴍᴍᴀɴᴅ")
                    .lore("#AAAAAAClick, then type a console command", "#AAAAAAUse %player% for the buyer").build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), "#FFED6AType the command to run (without a leading /)", text -> {
                        credits.getShop().addCommand(pack, text).thenRun(() -> new PackageEditor(getPlayer(), pack).open());
                    })));
            set(46, Items.of(Material.BARRIER).name("#FF5555ᴅᴇʟᴇᴛᴇ ᴘᴀᴄᴋᴀɢᴇ").lore("#AAAAAAShift-right-click to delete").build(),
                    event -> {
                        if (event.getClick() == ClickType.SHIFT_RIGHT) {
                            credits.getShop().deletePackage(pack);
                            new PackageList(getPlayer()).open();
                        }
                    });
            set(49, Items.back(), Click.of(() -> new PackageList(getPlayer()).open()));
        }

        @Override
        protected int previousSlot() {
            return 48;
        }

        @Override
        protected int nextSlot() {
            return 50;
        }

        @Override
        protected ItemStack render(CreditShop.PackageCommand command) {
            return Items.of(Material.PAPER).name("#FFED6A/" + command.command())
                    .lore("#AAAAAAShift-left: move up", "#AAAAAAShift-right: move down", "#FF5555Right-click: delete")
                    .build();
        }

        @Override
        protected void onClick(CreditShop.PackageCommand command, InventoryClickEvent event) {
            switch (event.getClick()) {
                case SHIFT_LEFT -> credits.getShop().moveCommand(pack, command, true);
                case SHIFT_RIGHT -> credits.getShop().moveCommand(pack, command, false);
                case RIGHT -> {
                    credits.getShop().removeCommand(pack, command);
                    msg(getPlayer(), "credits.editor-command-deleted");
                }
                default -> {
                    return;
                }
            }
            refresh();
        }
    }
}
