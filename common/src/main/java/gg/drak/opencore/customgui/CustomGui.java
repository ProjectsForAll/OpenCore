package gg.drak.opencore.customgui;

import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.gui.Items;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;

/** One custom GUI as read from {@code custom-guis/<id>.yml}. */
record CustomGui(String id, ConfigurationSection layout, int rows, List<Button> buttons) {
    /** An item of the GUI and the slots it fills. */
    record Button(String key, ConfigurationSection item, Set<Integer> slots) {
    }

    /** Reads a layout, describing anything wrong with it in {@code problems}. */
    static CustomGui read(String id, ConfigurationSection layout, List<String> problems) {
        int rows = Layouts.number(layout, "rows", 3);
        if (rows < 1 || rows > 6) {
            problems.add("rows must be 1 to 6, not " + rows);
            rows = Math.max(1, Math.min(6, rows));
        }
        List<Button> buttons = new ArrayList<>();
        ConfigurationSection items = layout.getConfigurationSection("items");
        if (items == null) {
            problems.add("it has no items section");
            return new CustomGui(id, layout, rows, buttons);
        }
        for (String key : items.getKeys(false)) {
            ConfigurationSection item = items.getConfigurationSection(key);
            if (item == null) {
                problems.add("item " + key + ": it is not a section");
                continue;
            }
            List<String> found = new ArrayList<>();
            Set<Integer> slots = Slots.of(item, rows * 9, found);
            String material = item.getString("material", "");
            if (!item.contains("head") && Items.material(material, null) == null) {
                found.add("'" + material + "' is not an item material");
            }
            found.forEach(problem -> problems.add("item " + key + ": " + problem));
            buttons.add(new Button(key, item, slots));
        }
        return new CustomGui(id, layout, rows, buttons);
    }

    /** The commands that open the GUI, lower-cased and without a leading slash. */
    List<String> commands() {
        List<String> out = new ArrayList<>();
        for (String command : strings(layout, "commands")) {
            String name = command.trim().toLowerCase(Locale.ROOT);
            out.add(name.startsWith("/") ? name.substring(1) : name);
        }
        return out;
    }

    /** The permission needed to open the GUI, or an empty string when everyone may. */
    String permission() {
        String permission = layout.getString("permission", "").trim();
        return permission.equalsIgnoreCase("default") ? "opencore.custom-guis." + id : permission;
    }

    String title() {
        return layout.getString("title", id);
    }

    /** The list at {@code path}, where a single value counts as a list of one. */
    static List<String> strings(ConfigurationSection section, String path) {
        if (section.isList(path)) {
            return section.getStringList(path);
        }
        String single = section.getString(path, "");
        return single.isBlank() ? List.of() : List.of(single);
    }
}