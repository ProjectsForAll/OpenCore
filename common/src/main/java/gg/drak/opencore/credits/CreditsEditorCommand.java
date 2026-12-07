package gg.drak.opencore.credits;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.ChatPrompt;
import gg.drak.opencore.util.Durations;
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
final class CreditsEditorCommand extends OcCommand {
    private final CreditsModule credits = OpenCore.getInstance().getCredits();

    CreditsEditorCommand() {
        super("creditseditor", "credits");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null && permitted(ctx, "opencore.commands.creditseditor.default")) {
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
            super(player, Lang.text("menus.credits-editor.title"), 3);
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            set(11, Items.of(Material.NAME_TAG).name(Lang.text("menus.credits-editor.tags.name"))
                    .lore(Lang.lines("menus.credits-editor.tags.lore")).build(),
                    Click.of(() -> new TagEditor(getPlayer()).open()));
            set(13, Items.of(Material.DIAMOND).name(Lang.text("menus.credits-editor.ranks.name"))
                    .lore(Lang.lines("menus.credits-editor.ranks.lore")).build(),
                    Click.of(() -> new RankList(getPlayer()).open()));
            set(15, Items.of(Material.CHEST).name(Lang.text("menus.credits-editor.packages.name"))
                    .lore(Lang.lines("menus.credits-editor.packages.lore")).build(),
                    Click.of(() -> new PackageList(getPlayer()).open()));
        }
    }

    private final class TagEditor extends PagedMenu<String> {
        TagEditor(Player player) {
            super(player, Lang.text("menus.credits-editor.tag-list-title"), 6);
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
                    .lore(Lang.lines("menus.credits-editor.tag.lore", "id", tagId,
                            "sale", Lang.either(offer.enabled(), "menus.credits-editor.for-sale", "menus.credits-editor.not-for-sale"),
                            "price", credits.format(offer.price())))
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
            ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-tag-price", "tag", tagId), text -> {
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
            super(player, Lang.text("menus.credits-editor.rank-list-title"), 6);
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
            set(51, Items.of(Material.LIME_STAINED_GLASS_PANE).name(Lang.text("menus.credits-editor.add-rank.name"))
                    .lore(Lang.lines("menus.credits-editor.add-rank.lore")).build(), Click.of(this::create));
        }

        private void create() {
            ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-rank-group"), text -> {
                String id = text.trim().toLowerCase(Locale.ROOT);
                // LuckPerms accepts any group name of up to 36 characters without whitespace (e.g. "vip+").
                if (!id.matches("\\S{1,36}") || !credits.getShop().createRank(id, "&f" + id)) {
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
                    .lore(Lang.lines("menus.credits-editor.rank.lore", "group", rank.id, "tier", rank.tier, "duration", rank.durationText(),
                            "sale", Lang.either(rank.enabled, "menus.credits-editor.for-sale", "menus.credits-editor.not-for-sale"),
                            "price", credits.format(rank.price)))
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
            super(player, Lang.text("menus.credits-editor.rank-title", "rank", rank.id), 3);
            this.rank = rank;
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            set(10, Items.of(rank.icon).name(rank.displayName).lore(Lang.lines("menus.credits-editor.icon-lore")).build(),
                    Click.of(() -> {
                        ItemStack hand = getPlayer().getInventory().getItemInMainHand();
                        if (!hand.getType().isAir()) {
                            rank.icon = hand.getType();
                            credits.getShop().saveRank(rank);
                            refresh();
                        }
                    }));
            set(11, Items.of(Material.OAK_SIGN).name(Lang.text("menus.credits-editor.rename.name"))
                    .lore(Lang.lines("menus.credits-editor.rename.lore", "current", rank.displayName)).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-rank-name"), text -> {
                        rank.displayName = text;
                        credits.getShop().saveRank(rank);
                        new RankEditor(getPlayer(), rank).open();
                    })));
            set(12, Items.of(Material.GOLD_INGOT).name(Lang.text("menus.credits-editor.price.name", "price", credits.format(rank.price)))
                    .lore(Lang.lines("menus.credits-editor.price.lore")).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-price"), text -> {
                        long price = parsePrice(text);
                        if (price < 0) {
                            msg(getPlayer(), "credits.invalid-amount");
                        } else {
                            rank.price = price;
                            credits.getShop().saveRank(rank);
                        }
                        new RankEditor(getPlayer(), rank).open();
                    })));
            set(13, Items.of(Material.LADDER).name(Lang.text("menus.credits-editor.tier.name", "tier", rank.tier))
                    .lore(Lang.lines("menus.credits-editor.tier.lore")).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-tier"), text -> {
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
                    .name(Lang.either(rank.enabled, "menus.credits-editor.sale-toggle.name-on", "menus.credits-editor.sale-toggle.name-off"))
                    .lore(Lang.lines("menus.credits-editor.sale-toggle.lore")).build(),
                    Click.of(() -> {
                        rank.enabled = !rank.enabled;
                        credits.getShop().saveRank(rank);
                        refresh();
                    }));
            set(15, Items.of(Material.CLOCK).name(Lang.text("menus.credits-editor.duration.name", "duration", rank.durationText()))
                    .lore(Lang.lines("menus.credits-editor.duration.lore")).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-duration"), text -> {
                        long millis = Durations.tryParseLongMillis(text);
                        if (millis < 0) {
                            msg(getPlayer(), "credits.editor-invalid-duration");
                        } else {
                            rank.durationMillis = millis;
                            credits.getShop().saveRank(rank);
                        }
                        new RankEditor(getPlayer(), rank).open();
                    })));
            set(16, Items.of(Material.BARRIER).name(Lang.text("menus.credits-editor.delete-rank.name")).lore(Lang.lines("menus.credits-editor.delete-rank.lore")).build(),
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
            super(player, Lang.text("menus.credits-editor.package-list-title"), 6);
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
            set(51, Items.of(Material.LIME_STAINED_GLASS_PANE).name(Lang.text("menus.credits-editor.create-package.name"))
                    .lore(Lang.lines("menus.credits-editor.create-package.lore")).build(), Click.of(this::create));
        }

        private void create() {
            ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-package-id"), text -> {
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
                    .lore(Lang.lines("menus.credits-editor.package.lore", "id", pack.id,
                            "sale", Lang.either(pack.enabled, "menus.credits-editor.for-sale", "menus.credits-editor.not-for-sale"),
                            "price", credits.format(pack.price), "commands", pack.commands.size()))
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
            super(player, Lang.text("menus.credits-editor.package-title", "package", pack.id), 6);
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
            set(10, Items.of(pack.icon).name(pack.displayName).lore(Lang.lines("menus.credits-editor.icon-lore")).build(),
                    Click.of(() -> {
                        ItemStack hand = getPlayer().getInventory().getItemInMainHand();
                        if (!hand.getType().isAir()) {
                            pack.icon = hand.getType();
                            credits.getShop().savePackage(pack);
                            refresh();
                        }
                    }));
            set(12, Items.of(Material.OAK_SIGN).name(Lang.text("menus.credits-editor.rename.name"))
                    .lore(Lang.lines("menus.credits-editor.rename.lore", "current", pack.displayName)).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-package-name"), text -> {
                        pack.displayName = text;
                        credits.getShop().savePackage(pack);
                        new PackageEditor(getPlayer(), pack).open();
                    })));
            set(13, Items.of(Material.GOLD_INGOT).name(Lang.text("menus.credits-editor.price.name", "price", credits.format(pack.price)))
                    .lore(Lang.lines("menus.credits-editor.price.lore")).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-price"), text -> {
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
                    .name(Lang.either(pack.enabled, "menus.credits-editor.sale-toggle.name-on", "menus.credits-editor.sale-toggle.name-off"))
                    .lore(Lang.lines("menus.credits-editor.sale-toggle.lore")).build(),
                    Click.of(() -> {
                        pack.enabled = !pack.enabled;
                        credits.getShop().savePackage(pack);
                        refresh();
                    }));
            String owned = pack.ownedPermission.isEmpty() ? Lang.text("menus.credits-editor.owned-permission.none") : pack.ownedPermission;
            set(15, Items.of(Material.TRIPWIRE_HOOK).name(Lang.text("menus.credits-editor.owned-permission.name"))
                    .lore(Lang.lines("menus.credits-editor.owned-permission.lore", "permission", owned)).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-owned-permission"), text -> {
                        String node = text.trim();
                        pack.ownedPermission = node.equalsIgnoreCase("none") ? "" : node;
                        credits.getShop().savePackage(pack);
                        new PackageEditor(getPlayer(), pack).open();
                    })));
            set(16, Items.of(Material.LIME_STAINED_GLASS_PANE).name(Lang.text("menus.credits-editor.add-command.name"))
                    .lore(Lang.lines("menus.credits-editor.add-command.lore")).build(),
                    Click.of(() -> ChatPrompt.ask(getPlayer(), Lang.text("menus.credits-editor.prompt-command"), text -> {
                        credits.getShop().addCommand(pack, text).thenRun(() -> new PackageEditor(getPlayer(), pack).open());
                    })));
            set(46, Items.of(Material.BARRIER).name(Lang.text("menus.credits-editor.delete-package.name")).lore(Lang.lines("menus.credits-editor.delete-package.lore")).build(),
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
            return Items.of(Material.PAPER).name(Lang.text("menus.credits-editor.command.name", "command", command.command()))
                    .lore(Lang.lines("menus.credits-editor.command.lore"))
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
