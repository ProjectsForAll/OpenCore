package gg.drak.opencore.slayer;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.Numbers;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * The {@code /slayer} menus: categories, then a category's mobs, then one mob's levels.
 * Completed levels are claimed by clicking them in the last menu, which only the owner of
 * the kills can do.
 */
@UtilityClass
public class SlayerMenus {
    /** Six categories leave the middle of the row free; a seventh fills it. */
    private static final int[] CATEGORY_SLOTS = {19, 20, 21, 23, 24, 25};
    private static final int[] CATEGORY_SLOTS_FULL = {19, 20, 21, 22, 23, 24, 25};

    /** The slots for {@code count} category buttons in the row of a menu's third line. */
    static int[] categorySlots(int count) {
        return count > CATEGORY_SLOTS.length ? CATEGORY_SLOTS_FULL : CATEGORY_SLOTS;
    }
    private static final int[] TIER_SLOTS = {28, 29, 30, 31, 32, 33, 34, 37, 38, 39};
    private static final String[] ROMAN = {"0", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    public static void openMain(Player viewer, SlayerModule.Progress progress) {
        new Main(viewer, progress).open();
    }

    /** Loads the mob's top ten, then opens its levels. */
    public static void openDetail(Player viewer, SlayerModule.Progress progress, SlayerDefinition definition) {
        OpenCoreEssentials.get().getSlayer().top(definition)
                .thenAccept(top -> new Detail(viewer, progress, definition, top).open());
    }

    static String roman(int level) {
        return level >= 0 && level < ROMAN.length ? ROMAN[level] : String.valueOf(level);
    }

    static String percent(int part, int total) {
        return total <= 0 ? "0" : String.valueOf(Math.round(part * 100.0 / total));
    }

    private static boolean own(Player viewer, SlayerModule.Progress progress) {
        return viewer.getUniqueId().equals(progress.getUuid());
    }

    private static final class Main extends Menu {
        private final SlayerModule module = OpenCoreEssentials.get().getSlayer();
        private final SlayerModule.Progress progress;

        Main(Player viewer, SlayerModule.Progress progress) {
            super(viewer, Lang.text("menus.slayer.title"), 5);
            this.progress = progress;
        }

        @Override
        protected void draw() {
            Totals overall = Totals.of(progress, SlayerCatalog.getDefinitions().values());
            List<String> lore = new ArrayList<>();
            if (!own(getPlayer(), progress)) {
                lore.addAll(Lang.lines("menus.slayer.progress.viewing-lore", "player", progress.getName()));
            }
            lore.addAll(Lang.lines("menus.slayer.progress.lore", "kills", Numbers.grouped(overall.kills()),
                    "percent", percent(overall.tiers(), overall.levels()), "tiers", overall.tiers(),
                    "levels", overall.levels(), "maxed", overall.maxed(), "count", overall.count()));
            int waiting = own(getPlayer(), progress) ? module.unclaimed(progress) : 0;
            if (waiting > 0) {
                lore.add(Lang.either(waiting == 1, "menus.slayer.progress.waiting-one", "menus.slayer.progress.waiting-many", "count", waiting));
            }
            lore.addAll(Lang.lines("menus.slayer.progress.footer-lore"));
            set(4, Items.of(Material.IRON_SWORD).name(Lang.text("menus.slayer.progress.name")).lore(lore).hideAttributes().build());

            List<SlayerCategory> categories = SlayerCatalog.categories();
            int[] slots = categorySlots(categories.size());
            for (int i = 0; i < categories.size() && i < slots.length; i++) {
                SlayerCategory category = categories.get(i);
                Totals totals = Totals.of(progress, SlayerCatalog.in(category));
                List<String> categoryLore = new ArrayList<>();
                categoryLore.addAll(Lang.lines("menus.slayer.category.lore", "kills", Numbers.grouped(totals.kills()),
                        "tiers", totals.tiers(), "levels", totals.levels(), "percent", percent(totals.tiers(), totals.levels()),
                        "maxed", totals.maxed(), "count", totals.count()));
                if (own(getPlayer(), progress) && redeemable(category)) {
                    categoryLore.addAll(Lang.lines("menus.slayer.category.redeemable-lore"));
                }
                categoryLore.addAll(Lang.lines("menus.slayer.category.footer-lore", "category", category.getDisplayName()));
                Items icon = Items.of(category.getIcon())
                        .name(Lang.text("menus.slayer.category.name", "accent", category.getAccent(), "category", category.getDisplayName()))
                        .lore(categoryLore).hideAttributes();
                set(slots[i], icon.build(), Click.of(() -> new Category(getPlayer(), progress, category).open()));
            }
            set(40, Items.close(), Click.of(() -> getPlayer().closeInventory()));
        }

        private boolean redeemable(SlayerCategory category) {
            for (SlayerDefinition definition : SlayerCatalog.in(category)) {
                if (module.unclaimed(progress, definition) > 0) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final class Category extends PagedMenu<SlayerDefinition> {
        private final SlayerModule module = OpenCoreEssentials.get().getSlayer();
        private final SlayerModule.Progress progress;
        private final SlayerCategory category;

        Category(Player viewer, SlayerModule.Progress progress, SlayerCategory category) {
            super(viewer, Lang.text("menus.slayer.category.title", "accent", category.getAccent(), "category", category.getDisplayName()), 6);
            this.progress = progress;
            this.category = category;
        }

        @Override
        protected List<SlayerDefinition> entries() {
            return SlayerCatalog.in(category);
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
        protected ItemStack render(SlayerDefinition definition) {
            long kills = progress.kills(definition.id());
            int tier = definition.tier(kills);
            List<String> lore = new ArrayList<>();
            lore.addAll(Lang.lines("menus.slayer.entry.lore", "kills", Numbers.grouped(kills), "tier", tier,
                    "levels", definition.levels(), "percent", percent(tier, definition.levels()),
                    "next", definition.maxed(kills) ? Lang.text("menus.slayer.entry.maxed")
                            : Lang.text("menus.slayer.entry.next", "next", Numbers.grouped(definition.next(kills)))));
            int waiting = own(getPlayer(), progress) ? module.unclaimed(progress, definition) : 0;
            if (waiting > 0) {
                lore.add(Lang.either(waiting == 1, "menus.slayer.entry.ready-one", "menus.slayer.entry.ready-many", "count", waiting));
            }
            lore.addAll(Lang.lines("menus.slayer.entry.footer-lore"));
            return Items.of(definition.icon())
                    .name(Lang.text("menus.slayer.entry.name", "name", definition.displayName(), "tier", tier > 0 ? " " + roman(tier) : ""))
                    .lore(lore).hideAttributes().build();
        }

        @Override
        protected void onClick(SlayerDefinition definition, InventoryClickEvent event) {
            openDetail(getPlayer(), progress, definition);
        }
    }

    private static final class Detail extends Menu {
        private final OpenCore plugin = OpenCore.getInstance();
        private final SlayerModule module = OpenCoreEssentials.get().getSlayer();
        private final SlayerModule.Progress progress;
        private final SlayerDefinition definition;
        private final List<SlayerModule.Ranked> top;

        Detail(Player viewer, SlayerModule.Progress progress, SlayerDefinition definition, List<SlayerModule.Ranked> top) {
            super(viewer, Lang.text("menus.slayer.detail.title", "name", definition.displayName()), 6);
            this.progress = progress;
            this.definition = definition;
            this.top = top;
        }

        @Override
        protected void draw() {
            boolean own = own(getPlayer(), progress);
            boolean rewards = module.rewardsEnabled();
            long kills = progress.kills(definition.id());
            int tier = definition.tier(kills);

            List<String> lore = new ArrayList<>();
            if (!own) {
                lore.addAll(Lang.lines("menus.slayer.detail.player-lore", "player", progress.getName()));
            }
            lore.addAll(Lang.lines("menus.slayer.detail.lore", "kills", Numbers.grouped(kills), "tier", tier,
                    "levels", definition.levels(), "percent", percent(tier, definition.levels())));
            int waiting = own ? module.unclaimed(progress, definition) : 0;
            if (waiting > 0) {
                lore.add(Lang.either(waiting == 1, "menus.slayer.detail.ready-one", "menus.slayer.detail.ready-many", "count", waiting));
            }
            lore.add(definition.maxed(kills) ? Lang.text("menus.slayer.detail.maxed")
                    : Lang.text("menus.slayer.detail.next", "next", Numbers.grouped(definition.next(kills))));
            set(13, Items.of(definition.icon()).name(Lang.text("menus.slayer.detail.name", "name", definition.displayName())).lore(lore).hideAttributes().build());

            List<String> board = new ArrayList<>(Lang.lines("menus.slayer.top.header-lore", "name", definition.displayName()));
            if (top.isEmpty()) {
                board.addAll(Lang.lines("menus.slayer.top.empty-lore"));
            }
            for (int i = 0; i < top.size() && i < 10; i++) {
                SlayerModule.Ranked entry = top.get(i);
                board.add(Lang.text("menus.slayer.top.entry", "position", i + 1, "player", entry.name() == null ? "?" : entry.name(),
                        "kills", Numbers.grouped(entry.kills())));
            }
            set(15, Items.of(Material.GOLDEN_SWORD).name(Lang.text("menus.slayer.top.name")).lore(board).hideAttributes().build());

            for (int level = 1; level <= definition.levels() && level <= TIER_SLOTS.length; level++) {
                drawLevel(level, kills, tier, own, rewards);
            }
            set(49, Items.back(), Click.of(() -> new Category(getPlayer(), progress, definition.category()).open()));
        }

        private void drawLevel(int level, long kills, int tier, boolean own, boolean rewards) {
            long threshold = definition.threshold(level);
            boolean completed = kills >= threshold;
            boolean claimed = completed && progress.isClaimed(definition.id(), level);
            boolean claimable = completed && !claimed && own && rewards;
            long karma = module.karmaFor(level);
            Material pane;
            String status;
            String hint;
            if (claimable) {
                pane = Material.LIME_STAINED_GLASS_PANE;
                status = Lang.text("menus.slayer.level.status-claimable", "karma", karma);
                hint = Lang.text("menus.slayer.level.hint-claimable");
            } else if (completed) {
                pane = Material.GREEN_STAINED_GLASS_PANE;
                status = Lang.either(claimed, "menus.slayer.level.status-claimed", "menus.slayer.level.status-completed");
                hint = own && rewards ? Lang.text("menus.slayer.level.hint-claimed") : "";
            } else if (level == tier + 1) {
                pane = Material.YELLOW_STAINED_GLASS_PANE;
                status = Lang.text("menus.slayer.level.status-current");
                hint = "";
            } else {
                pane = Material.RED_STAINED_GLASS_PANE;
                status = Lang.text("menus.slayer.level.status-locked");
                hint = "";
            }
            List<String> lore = new ArrayList<>();
            lore.add(Lang.text("menus.slayer.level.requirement", "amount", Numbers.grouped(threshold)));
            lore.add(status);
            if (rewards) {
                lore.add(Lang.text("menus.slayer.level.reward", "karma", karma));
            }
            if (!hint.isEmpty()) {
                lore.add("");
                lore.add(hint);
            }
            Items item = Items.of(pane).name(Lang.either(claimable, "menus.slayer.level.name-claimable", "menus.slayer.level.name",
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
                    plugin.getMessages().send(getPlayer(), "slayer.already-claimed");
                    refresh();
                }
                case DISABLED -> plugin.getMessages().send(getPlayer(), "slayer.rewards-disabled");
                case KARMA_OFF -> plugin.getMessages().send(getPlayer(), "slayer.karma-unavailable");
                case LOCKED -> plugin.getMessages().send(getPlayer(), "slayer.locked");
            }
        }
    }

    /** Kill, level and completion counts across a set of mobs. */
    private record Totals(int count, int maxed, int tiers, int levels, long kills) {
        static Totals of(SlayerModule.Progress progress, Iterable<SlayerDefinition> definitions) {
            int count = 0;
            int maxed = 0;
            int tiers = 0;
            int levels = 0;
            long kills = 0;
            for (SlayerDefinition definition : definitions) {
                long amount = progress.kills(definition.id());
                count++;
                kills += amount;
                tiers += definition.tier(amount);
                levels += definition.levels();
                if (definition.maxed(amount)) {
                    maxed++;
                }
            }
            return new Totals(count, maxed, tiers, levels, kills);
        }
    }
}
