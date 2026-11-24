package gg.drak.opendonut.recipes;

import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Iterator;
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
 * ({@code donutsmpcore.recipes.refresh}) re-reads them.
 */
public final class RecipesModule implements Module {
    @RequiredArgsConstructor
    enum Station {
        CRAFTING(Material.CRAFTING_TABLE, "#FFED6Aᴄʀᴀꜰᴛɪɴɢ"),
        FURNACE(Material.FURNACE, "#FF7F27ꜰᴜʀɴᴀᴄᴇ"),
        BLASTING(Material.BLAST_FURNACE, "#AAAAAAʙʟᴀѕᴛ ꜰᴜʀɴᴀᴄᴇ"),
        SMOKING(Material.SMOKER, "#8B5A2Bѕᴍᴏᴋᴇʀ"),
        CAMPFIRE(Material.CAMPFIRE, "#FFAA00ᴄᴀᴍᴘꜰɪʀᴇ"),
        STONECUTTING(Material.STONECUTTER, "#BBBBBBѕᴛᴏɴᴇᴄᴜᴛᴛᴇʀ"),
        SMITHING(Material.SMITHING_TABLE, "#38C1FCѕᴍɪᴛʜɪɴɢ");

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
            cache = built;
        }
        return cache;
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

    private final class RecipesCommand extends OdCommand {
        RecipesCommand() {
            super("recipes", "recipes");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (arg(ctx, 0).equalsIgnoreCase("refresh")) {
                if (permitted(ctx, "donutsmpcore.recipes.refresh")) {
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

    private final class Detail extends Menu {
        private static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};
        private final Recipe recipe;
        private final StationMenu back;

        Detail(Player player, Recipe recipe, StationMenu back) {
            super(player, Lang.text("menus.recipe-detail.title"), 5);
            this.recipe = recipe;
            this.back = back;
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            if (recipe instanceof ShapedRecipe shaped) {
                String[] shape = shaped.getShape();
                for (int row = 0; row < shape.length; row++) {
                    for (int col = 0; col < shape[row].length(); col++) {
                        ItemStack item = display(shaped.getChoiceMap().get(shape[row].charAt(col)));
                        if (item != null) {
                            set(GRID[row * 3 + col], item);
                        }
                    }
                }
            } else if (recipe instanceof ShapelessRecipe shapeless) {
                List<RecipeChoice> choices = shapeless.getChoiceList();
                for (int i = 0; i < choices.size() && i < GRID.length; i++) {
                    ItemStack item = display(choices.get(i));
                    if (item != null) {
                        set(GRID[i], item);
                    }
                }
            } else if (recipe instanceof CookingRecipe<?> cooking) {
                ItemStack item = display(cooking.getInputChoice());
                if (item != null) {
                    set(20, item);
                }
                set(29, Items.of(Material.COAL).name(Lang.text("menus.recipe-detail.cooking.name", "seconds", cooking.getCookingTime() / 20.0))
                        .lore(Lang.lines("menus.recipe-detail.cooking.lore", "xp", cooking.getExperience())).build());
            } else if (recipe instanceof StonecuttingRecipe cutting) {
                ItemStack item = display(cutting.getInputChoice());
                if (item != null) {
                    set(20, item);
                }
            } else if (recipe instanceof SmithingTransformRecipe smithing) {
                ItemStack template = display(smithing.getTemplate());
                ItemStack base = display(smithing.getBase());
                ItemStack addition = display(smithing.getAddition());
                if (template != null) {
                    set(19, template);
                }
                if (base != null) {
                    set(20, base);
                }
                if (addition != null) {
                    set(21, addition);
                }
            }
            // Other recipe kinds show only their result.
            set(23, Items.of(Material.ARROW).name(Lang.text("menus.recipe-detail.arrow")).build());
            set(25, recipe.getResult().clone());
            set(40, Items.back(), Click.of(back::open));
        }
    }
}
