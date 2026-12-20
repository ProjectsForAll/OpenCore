package gg.drak.opencore.recipes;

import gg.drak.opencore.config.Lang;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.util.Text;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.gui.PagedMenu;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.SmokingRecipe;
import org.bukkit.inventory.StonecuttingRecipe;

/**
 * {@code /recipes (workstation)} — browse every recipe the server has loaded (including
 * other plugins' and datapacks'), grouped by workstation. {@code /recipes refresh}
 * ({@code opencore.recipes.refresh}) re-reads them.
 */
public final class RecipesModule implements Module {
    /** The crafting grid's slots in a recipe's menu. */
    private static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};

    @RequiredArgsConstructor
    enum Station {
        CRAFTING(Material.CRAFTING_TABLE, "&#FFED6Aᴄʀᴀꜰᴛɪɴɢ"),
        FURNACE(Material.FURNACE, "&#FF7F27ꜰᴜʀɴᴀᴄᴇ"),
        BLASTING(Material.BLAST_FURNACE, "&#AAAAAAʙʟᴀѕᴛ ꜰᴜʀɴᴀᴄᴇ"),
        SMOKING(Material.SMOKER, "&#8B5A2Bѕᴍᴏᴋᴇʀ"),
        CAMPFIRE(Material.CAMPFIRE, "&#FFAA00ᴄᴀᴍᴘꜰɪʀᴇ"),
        STONECUTTING(Material.STONECUTTER, "&#BBBBBBѕᴛᴏɴᴇᴄᴜᴛᴛᴇʀ"),
        SMITHING(Material.SMITHING_TABLE, "&#38C1FCѕᴍɪᴛʜɪɴɢ");

        private final Material icon;
        private final String title;

        /** The title in {@code messages.yml} under {@code menus.recipes.stations}, else the built-in one. */
        String title() {
            String configured = Lang.text("menus.recipes.stations." + name().toLowerCase(Locale.ROOT));
            return configured.isEmpty() ? title : configured;
        }

        static Station of(Recipe recipe) {
            if (recipe instanceof ShapedRecipe || recipe instanceof ShapelessRecipe) {
                return CRAFTING;
            }
            if (recipe instanceof BlastingRecipe) {
                return BLASTING;
            }
            if (recipe instanceof SmokingRecipe) {
                return SMOKING;
            }
            if (recipe instanceof CampfireRecipe) {
                return CAMPFIRE;
            }
            if (recipe instanceof FurnaceRecipe) {
                return FURNACE;
            }
            if (recipe instanceof StonecuttingRecipe) {
                return STONECUTTING;
            }
            if (recipe instanceof SmithingTransformRecipe) {
                return SMITHING;
            }
            return null;
        }
    }

    private Map<Station, List<Recipe>> cache;
    /** The cached recipes by what they make; built together with {@link #cache}. */
    private Map<Material, List<Recipe>> byResult = Map.of();

    @Override
    public void enable() {
        new RecipesCommand();
    }

    private synchronized Map<Station, List<Recipe>> recipes() {
        if (cache == null) {
            Map<Station, List<Recipe>> built = new EnumMap<>(Station.class);
            for (Station station : Station.values()) {
                built.put(station, new ArrayList<>());
            }
            Iterator<Recipe> iterator = Bukkit.recipeIterator();
            while (iterator.hasNext()) {
                Recipe recipe = iterator.next();
                Station station = Station.of(recipe);
                if (station != null && !Compat.isEmpty(recipe.getResult())) {
                built.get(station).add(recipe);
                }
            }
            built.values().forEach(list -> list.sort(Comparator.comparing(r -> r.getResult().getType().name())));
            Map<Material, List<Recipe>> results = new EnumMap<>(Material.class);
            built.values().forEach(list -> list.forEach(recipe ->
                results.computeIfAbsent(recipe.getResult().getType(), type -> new ArrayList<>()).add(recipe)));
            byResult = results;
            cache = built;
        }
        return cache;
    }

    /**
     * Every recipe that makes {@code item}, whatever the amount. Name, lore and other data must
     * match too, so a plugin's custom item is not mistaken for the plain one it is based on.
     */
    private synchronized List<Recipe> recipesFor(ItemStack item) {
        recipes();
        return byResult.getOrDefault(item.getType(), List.of()).stream()
            .filter(recipe -> recipe.getResult().isSimilar(item)).toList();
    }

    /** What {@code recipe} takes, as shown in its menu: the item by its slot there. */
    private static Map<Integer, ItemStack> ingredients(Recipe recipe) {
        Map<Integer, ItemStack> items = new LinkedHashMap<>();
        if (recipe instanceof ShapedRecipe shaped) {
            String[] shape = shaped.getShape();
            for (int row = 0; row < shape.length; row++) {
                for (int col = 0; col < shape[row].length(); col++) {
                    items.put(GRID[row * 3 + col], display(shaped.getChoiceMap().get(shape[row].charAt(col))));
                }
            }
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            List<RecipeChoice> choices = shapeless.getChoiceList();
            for (int i = 0; i < choices.size() && i < GRID.length; i++) {
                items.put(GRID[i], display(choices.get(i)));
            }
        } else if (recipe instanceof CookingRecipe<?> cooking) {
            items.put(20, display(cooking.getInputChoice()));
        } else if (recipe instanceof StonecuttingRecipe cutting) {
            items.put(20, display(cutting.getInputChoice()));
        } else if (recipe instanceof SmithingTransformRecipe smithing) {
            items.put(19, display(smithing.getTemplate()));
            items.put(20, display(smithing.getBase()));
            items.put(21, display(smithing.getAddition()));
        }
        items.values().removeIf(Compat::isEmpty);
        return items;
    }

    private static ItemStack display(RecipeChoice choice) {
        if (choice instanceof RecipeChoice.MaterialChoice materials && !materials.getChoices().isEmpty()) {
            return new ItemStack(materials.getChoices().get(0));
        }
        if (choice instanceof RecipeChoice.ExactChoice exact && !exact.getChoices().isEmpty()) {
            return exact.getChoices().get(0).clone();
        }
        return null;
    }

    private final class RecipesCommand extends OcCommand {
        RecipesCommand() {
            super("recipes", "recipes");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (arg(ctx, 0).equalsIgnoreCase("refresh")) {
                if (permitted(ctx, "opencore.commands.recipes.refresh")) {
                synchronized (RecipesModule.this) {
                    cache = null;
                }
                msg(ctx, "recipes.refreshed");
                }
                return;
            }
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            Station station = Arrays.stream(Station.values())
                .filter(s -> s.name().equalsIgnoreCase(arg(ctx, 0))).findFirst().orElse(null);
            if (station != null) {
                new StationMenu(player, station).open();
            } else {
                new Hub(player).open();
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) != 1) {
                return List.of();
            }
            List<String> options = new ArrayList<>(Arrays.stream(Station.values()).map(s -> s.name().toLowerCase(Locale.ROOT)).toList());
            options.add("refresh");
            return filter(options, arg(ctx, 0));
        }
    }

    private final class Hub extends Menu {
        Hub(Player player) {
            super(player, Lang.text("menus.recipes.title"), 3);
        }

        @Override
        protected void draw() {
            int slot = 10;
            for (Station station : Station.values()) {
                int count = recipes().get(station).size();
                set(slot++, Items.of(station.icon).name(station.title()).lore(Lang.lines("menus.recipes.station-lore", "count", count)).build(),
                    Click.of(() -> new StationMenu(getPlayer(), station).open()));
            }
            fillEmpty(Items.blackPane());
        }
    }

    private final class StationMenu extends PagedMenu<Recipe> {
        private final Station station;

        StationMenu(Player player, Station station) {
            super(player, station.title(), 6);
            this.station = station;
        }

        @Override
        protected List<Recipe> entries() {
            return recipes().get(station);
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.back(), Click.of(() -> new Hub(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(Recipe recipe) {
            return Items.of(recipe.getResult()).addLore(Lang.lines("menus.recipes.recipe-lore")).build();
        }

        @Override
        protected void onClick(Recipe recipe, InventoryClickEvent event) {
            new Detail(getPlayer(), recipe, this).open();
        }
    }

    /** One recipe. Clicking an item in it that has recipes of its own goes to them. */
    private final class Detail extends Menu {
        private final Recipe recipe;
        private final Menu back;

        Detail(Player player, Recipe recipe, Menu back) {
            super(player, Lang.text("menus.recipe-detail.title"), 5);
            this.recipe = recipe;
            this.back = back;
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            ingredients(recipe).forEach(this::setLinked);
            if (recipe instanceof CookingRecipe<?> cooking) {
                set(29, Items.of(Material.COAL).name(Lang.text("menus.recipe-detail.cooking.name", "seconds", cooking.getCookingTime() / 20.0))
                        .lore(Lang.lines("menus.recipe-detail.cooking.lore", "xp", cooking.getExperience())).build());
            }
            // Recipe kinds without known ingredients show only their result.
            set(23, Items.of(Material.ARROW).name(Lang.text("menus.recipe-detail.arrow")).build());
            setLinked(25, recipe.getResult().clone());
            set(40, Items.back(), Click.of(back::open));
        }

        /** Places {@code item}, linked to the other recipes that make it, if there are any. */
        private void setLinked(int slot, ItemStack item) {
            List<Recipe> others = recipesFor(item).stream().filter(other -> other != recipe).toList();
            if (others.isEmpty()) {
                set(slot, item);
                return;
            }
            set(slot, Items.of(item).addLore(Lang.lines("menus.recipes.recipe-lore")).build(), Click.of(() -> {
                if (others.size() == 1) {
                    new Detail(getPlayer(), others.get(0), this).open();
                } else {
                    new Picker(getPlayer(), others, this).open();
                }
            }));
        }
    }

    /** Lets the player choose between several recipes for the same item. */
    private final class Picker extends PagedMenu<Recipe> {
        private final List<Recipe> options;
        private final Menu back;

        Picker(Player player, List<Recipe> options, Menu back) {
            super(player, Lang.text("menus.recipe-picker.title"), 6);
            this.options = options;
            this.back = back;
        }

        @Override
        protected List<Recipe> entries() {
            return options;
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.back(), Click.of(back::open));
        }

        /** Every option makes the same item, so the lore tells them apart by station and ingredients. */
        @Override
        protected ItemStack render(Recipe recipe) {
            Map<String, Integer> amounts = new LinkedHashMap<>();
            ingredients(recipe).values().forEach(item ->
                amounts.merge(Text.strip(Compat.displayName(item)), item.getAmount(), Integer::sum));
            List<String> lore = new ArrayList<>(Lang.lines("menus.recipe-picker.station", "station", Station.of(recipe).title()));
            amounts.forEach((name, amount) ->
                lore.addAll(Lang.lines("menus.recipe-picker.ingredient", "amount", amount, "item", name)));
            lore.addAll(Lang.lines("menus.recipes.recipe-lore"));
            return Items.of(recipe.getResult()).addLore(lore).build();
        }

        @Override
        protected void onClick(Recipe recipe, InventoryClickEvent event) {
            new Detail(getPlayer(), recipe, this).open();
        }
    }
}
