package gg.drak.opendonut.collections;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.OpenDonutEssentials;
import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.util.Numbers;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * The {@code /collections} menus: categories, then a category's collections, then one
 * collection's levels. Completed levels are claimed by clicking them in the last menu,
 * which only the owner of the collections can do.
 */
@UtilityClass
public class CollectionMenus {
    static final int[] CATEGORY_SLOTS = {19, 20, 21, 23, 24, 25};
    private static final int[] TIER_SLOTS = {28, 29, 30, 31, 32, 33, 34, 37, 38, 39};
    private static final String[] ROMAN = {"0", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    public static void openMain(Player viewer, CollectionsModule.Progress progress) {
        new Main(viewer, progress).open();
    }

    /** Loads the owner's progress and the collection's top ten, then opens its levels. */
    public static void openDetail(Player viewer, CollectionsModule.Progress progress, CollectionDefinition definition) {
        OpenDonutEssentials.get().getCollections().top(definition)
                .thenAccept(top -> new Detail(viewer, progress, definition, top).open());
    }

    static String roman(int level) {
        return level >= 0 && level < ROMAN.length ? ROMAN[level] : String.valueOf(level);
    }

    static String percent(int part, int total) {
        return total <= 0 ? "0" : String.valueOf(Math.round(part * 100.0 / total));
    }

    private static boolean own(Player viewer, CollectionsModule.Progress progress) {
        return viewer.getUniqueId().equals(progress.getUuid());
    }

    private static final class Main extends Menu {
        private final CollectionsModule module = OpenDonutEssentials.get().getCollections();
        private final CollectionsModule.Progress progress;

        Main(Player viewer, CollectionsModule.Progress progress) {
            super(viewer, Lang.text("menus.collections.title"), 5);
            this.progress = progress;
        }

        @Override
        protected void draw() {
            Totals overall = Totals.of(progress, CollectionCatalog.getDefinitions().values());
            List<String> lore = new ArrayList<>();
            if (!own(getPlayer(), progress)) {
                lore.addAll(Lang.lines("menus.collections.progress.viewing-lore", "player", progress.getName()));
            }
            lore.addAll(Lang.lines("menus.collections.progress.lore",
                    "percent", percent(overall.tiers(), overall.levels()), "tiers", overall.tiers(),
                    "levels", overall.levels(), "maxed", overall.maxed(), "count", overall.count()));
            int waiting = own(getPlayer(), progress) ? module.unclaimed(progress) : 0;
            if (waiting > 0) {
                lore.add(Lang.either(waiting == 1, "menus.collections.progress.waiting-one", "menus.collections.progress.waiting-many", "count", waiting));
            }
            lore.addAll(Lang.lines("menus.collections.progress.footer-lore"));
            set(4, Items.of(Material.BOOK).name(Lang.text("menus.collections.progress.name")).lore(lore).build());

            CollectionCategory[] categories = CollectionCategory.values();
            for (int i = 0; i < categories.length && i < CATEGORY_SLOTS.length; i++) {
                CollectionCategory category = categories[i];
                Totals totals = Totals.of(progress, CollectionCatalog.in(category));
                List<String> categoryLore = new ArrayList<>();
                categoryLore.addAll(Lang.lines("menus.collections.category.lore",
                        "tiers", totals.tiers(), "levels", totals.levels(), "percent", percent(totals.tiers(), totals.levels()),
                        "maxed", totals.maxed(), "count", totals.count()));
                if (own(getPlayer(), progress) && redeemable(category)) {
                    categoryLore.addAll(Lang.lines("menus.collections.category.redeemable-lore"));
                }
                categoryLore.addAll(Lang.lines("menus.collections.category.footer-lore", "category", category.getDisplayName()));
                Items icon = Items.of(category.getIcon())
                        .name(Lang.text("menus.collections.category.name", "accent", category.getAccent(), "category", category.getDisplayName()))
                        .lore(categoryLore).hideAttributes();
                set(CATEGORY_SLOTS[i], icon.build(), Click.of(() -> new Category(getPlayer(), progress, category).open()));
            }
            set(40, Items.close(), Click.of(() -> getPlayer().closeInventory()));
        }

        private boolean redeemable(CollectionCategory category) {
            for (CollectionDefinition definition : CollectionCatalog.in(category)) {
                if (module.unclaimed(progress, definition) > 0) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final class Category extends PagedMenu<CollectionDefinition> {
        private final CollectionsModule module = OpenDonutEssentials.get().getCollections();
        private final CollectionsModule.Progress progress;
        private final CollectionCategory category;

        Category(Player viewer, CollectionsModule.Progress progress, CollectionCategory category) {
            super(viewer, Lang.text("menus.collections.category.title", "accent", category.getAccent(), "category", category.getDisplayName()), 6);
            this.progress = progress;
            this.category = category;
        }

        @Override
        protected List<CollectionDefinition> entries() {
            return CollectionCatalog.in(category);
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.back(), Click.of(() -> new Main(getPlayer(), progress).open()));
        }

        @Override
        protected org.bukkit.inventory.ItemStack render(CollectionDefinition definition) {
            long amount = progress.amount(definition.id());
            int tier = definition.tier(amount);
            List<String> lore = new ArrayList<>();
            lore.addAll(Lang.lines("menus.collections.entry.lore", "amount", Numbers.grouped(amount), "tier", tier,
                    "levels", definition.levels(), "percent", percent(tier, definition.levels()),
                    "next", definition.maxed(amount) ? Lang.text("menus.collections.entry.maxed")
                            : Lang.text("menus.collections.entry.next", "next", Numbers.grouped(definition.next(amount)))));
            int waiting = own(getPlayer(), progress) ? module.unclaimed(progress, definition) : 0;
            if (waiting > 0) {
                lore.add(Lang.either(waiting == 1, "menus.collections.entry.ready-one", "menus.collections.entry.ready-many", "count", waiting));
            }
            lore.addAll(Lang.lines("menus.collections.entry.footer-lore"));
            return Items.of(definition.icon())
                    .name(Lang.text("menus.collections.entry.name", "name", definition.displayName(), "tier", tier > 0 ? " " + roman(tier) : ""))
                    .lore(lore).hideAttributes().build();
        }

        @Override
        protected void onClick(CollectionDefinition definition, org.bukkit.event.inventory.InventoryClickEvent event) {
            openDetail(getPlayer(), progress, definition);
        }
    }

    private static final class Detail extends Menu {
        private final OpenDonut plugin = OpenDonut.getInstance();
        private final CollectionsModule module = OpenDonutEssentials.get().getCollections();
        private final CollectionsModule.Progress progress;
        private final CollectionDefinition definition;
        private final List<CollectionsModule.Ranked> top;

        Detail(Player viewer, CollectionsModule.Progress progress, CollectionDefinition definition,
               List<CollectionsModule.Ranked> top) {
            super(viewer, Lang.text("menus.collections.detail.title", "name", definition.displayName()), 6);
            this.progress = progress;
            this.definition = definition;
            this.top = top;
        }

        @Override
        protected void draw() {
            boolean own = own(getPlayer(), progress);
            boolean rewards = module.rewardsEnabled();
            long amount = progress.amount(definition.id());
            int tier = definition.tier(amount);

            List<String> lore = new ArrayList<>();
            if (!own) {
                lore.addAll(Lang.lines("menus.collections.detail.player-lore", "player", progress.getName()));
            }
            lore.addAll(Lang.lines("menus.collections.detail.lore", "amount", Numbers.grouped(amount), "tier", tier,
                    "levels", definition.levels(), "percent", percent(tier, definition.levels())));
            int waiting = own ? module.unclaimed(progress, definition) : 0;
            if (waiting > 0) {
                lore.add(Lang.either(waiting == 1, "menus.collections.detail.ready-one", "menus.collections.detail.ready-many", "count", waiting));
            }
            lore.add(definition.maxed(amount) ? Lang.text("menus.collections.detail.maxed")
                    : Lang.text("menus.collections.detail.next", "next", Numbers.grouped(definition.next(amount))));
            set(13, Items.of(definition.icon()).name(Lang.text("menus.collections.detail.name", "name", definition.displayName())).lore(lore).hideAttributes().build());

            List<String> board = new ArrayList<>(Lang.lines("menus.collections.top.header-lore", "name", definition.displayName()));
            if (top.isEmpty()) {
                board.addAll(Lang.lines("menus.collections.top.empty-lore"));
            }
            for (int i = 0; i < top.size() && i < 10; i++) {
                CollectionsModule.Ranked entry = top.get(i);
                board.add(Lang.text("menus.collections.top.entry", "position", i + 1, "player", entry.name() == null ? "?" : entry.name(),
                        "amount", Numbers.grouped(entry.amount())));
            }
            set(15, Items.of(Material.GOLDEN_HELMET).name(Lang.text("menus.collections.top.name")).lore(board).hideAttributes().build());

            for (int level = 1; level <= definition.levels() && level <= TIER_SLOTS.length; level++) {
                drawLevel(level, amount, tier, own, rewards);
            }
            set(49, Items.back(), Click.of(() -> new Category(getPlayer(), progress, definition.category()).open()));
        }

        private void drawLevel(int level, long amount, int tier, boolean own, boolean rewards) {
            long threshold = definition.threshold(level);
            boolean completed = amount >= threshold;
            boolean claimed = completed && progress.isClaimed(definition.id(), level);
            boolean claimable = completed && !claimed && own && rewards;
            long karma = module.karmaFor(level);
            Material pane;
            String status;
            String hint;
            if (claimable) {
                pane = Material.LIME_STAINED_GLASS_PANE;
                status = Lang.text("menus.collections.level.status-claimable", "karma", karma);
                hint = Lang.text("menus.collections.level.hint-claimable");
            } else if (completed) {
                pane = Material.GREEN_STAINED_GLASS_PANE;
                status = Lang.either(claimed, "menus.collections.level.status-claimed", "menus.collections.level.status-completed");
                hint = own && rewards ? Lang.text("menus.collections.level.hint-claimed") : "";
            } else if (level == tier + 1) {
                pane = Material.YELLOW_STAINED_GLASS_PANE;
                status = Lang.text("menus.collections.level.status-current");
                hint = "";
            } else {
                pane = Material.RED_STAINED_GLASS_PANE;
                status = Lang.text("menus.collections.level.status-locked");
                hint = "";
            }
            List<String> lore = new ArrayList<>();
            lore.add(Lang.text("menus.collections.level.requirement", "amount", Numbers.grouped(threshold)));
            lore.add(status);
            if (rewards) {
                lore.add(Lang.text("menus.collections.level.reward", "karma", karma));
            }
            if (!hint.isEmpty()) {
                lore.add("");
                lore.add(hint);
            }
            Items item = Items.of(pane).name(Lang.either(claimable, "menus.collections.level.name-claimable", "menus.collections.level.name",
                            "level", level, "roman", roman(level)))
                    .lore(lore);
            if (claimable) {
                item.glow();
            }
            set(TIER_SLOTS[level - 1], item.build(), claimable ? Click.of(() -> claim(level)) : null);
        }

        private void claim(int level) {
            switch (module.claim(getPlayer(), definition, level)) {
                case CLAIMED -> refresh();
                case ALREADY_CLAIMED -> {
                    plugin.getMessages().send(getPlayer(), "collections.already-claimed");
                    refresh();
                }
                case DISABLED -> plugin.getMessages().send(getPlayer(), "collections.rewards-disabled");
                case KARMA_OFF -> plugin.getMessages().send(getPlayer(), "collections.karma-unavailable");
                case LOCKED -> plugin.getMessages().send(getPlayer(), "collections.locked");
            }
        }
    }

    /** Level and completion counts across a set of collections. */
    private record Totals(int count, int maxed, int tiers, int levels) {
        static Totals of(CollectionsModule.Progress progress, Iterable<CollectionDefinition> definitions) {
            int count = 0;
            int maxed = 0;
            int tiers = 0;
            int levels = 0;
            for (CollectionDefinition definition : definitions) {
                long amount = progress.amount(definition.id());
                count++;
                tiers += definition.tier(amount);
                levels += definition.levels();
                if (definition.maxed(amount)) {
                    maxed++;
                }
            }
            return new Totals(count, maxed, tiers, levels);
        }
    }
}
