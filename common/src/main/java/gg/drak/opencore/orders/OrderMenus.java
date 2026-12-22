package gg.drak.opencore.orders;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.ChatPrompt;
import gg.drak.opencore.util.Durations;
import gg.drak.opencore.util.Numbers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * The order menus, laid out by {@code guis/orders.yml}: every open order (sortable,
 * filterable and searchable), the player's own orders, and the item picker used when
 * posting an order.
 */
@UtilityClass
public class OrderMenus {
    private static final int PICKER_LIMIT = 28 * 20;

    public static void openBrowse(Player player) {
        new Browse(player).open();
    }

    public static void openMine(Player player) {
        new Mine(player).open();
    }

    private static YamlConfiguration layout() {
        return OpenCore.getInstance().getFiles().get("guis/orders.yml");
    }

    private static OrdersModule orders() {
        return OpenCore.getInstance().getOrders();
    }

    private static int slot(String key, int fallback) {
        return Layouts.number(layout(), "slots." + key, fallback);
    }

    /** An item from {@code section} drawn over the order's own item, so it looks like what is wanted. */
    private static ItemStack orderIcon(Order order, ConfigurationSection section, Object... extra) {
        long now = System.currentTimeMillis();
        List<Object> placeholders = new ArrayList<>(List.of(
                "owner", order.getOwnerName(),
                "item_name", OrdersModule.itemName(order.getTemplate()),
                "price_each", Numbers.money(order.getPriceEach()),
                "delivered", Numbers.grouped(order.getDelivered()),
                "total", Numbers.grouped(order.getAmount()),
                "paid", Numbers.money(order.paid()),
                "total_paid", Numbers.money(order.getPriceEach() * order.getAmount()),
                "uncollected", Numbers.grouped(order.uncollected()),
                "expiry", Durations.formatShort(Math.max(0L, order.getExpiresAt() - now)),
                "status", Layouts.text(layout(), "status-names." + order.getStatus().name().toLowerCase(Locale.ROOT),
                        order.getStatus().name())));
        placeholders.addAll(Arrays.asList(extra));
        Object[] values = placeholders.toArray();
        List<String> lore = section == null ? List.of() : Items.apply(section.getStringList("lore"), values);
        return Items.of(order.getTemplate())
                .name(Messages.apply(section == null ? "%item_name%" : Layouts.text(section, "name", "%item_name%"), values))
                .lore(lore)
                .hideAttributes()
                .build();
    }

    /** A sort or filter button listing every option, with the current one highlighted. */
    private static ItemStack optionButton(String key, List<String> optionKeys, String optionsPath, String current) {
        ConfigurationSection section = layout().getConfigurationSection(key);
        List<String> lore = new ArrayList<>();
        for (String option : optionKeys) {
            String label = Layouts.text(layout(), optionsPath + "." + option, option);
            String line = section == null ? "%option%"
                    : Layouts.text(section, option.equals(current) ? "lore-selected" : "lore-unselected", "%option%");
            lore.add(line.replace("%option%", label));
        }
        return Items.from(section).lore(lore).build();
    }

    // ---- all open orders ---------------------------------------------------------------------

    static final class Browse extends PagedMenu<Order> {
        private OrderSort sort = OrderSort.MOST_PAID;
        private OrderCategory category = OrderCategory.ALL;
        private String query = "";

        Browse(Player player) {
            super(player, Layouts.text(layout(), "title", "ᴏʀᴅᴇʀѕ"), 6);
        }

        @Override
        protected List<Order> entries() {
            String needle = query.toLowerCase(Locale.ROOT);
            return orders().open().stream()
                    .filter(order -> category.contains(order.getCategory()))
                    .filter(order -> needle.isEmpty()
                            || OrdersModule.itemName(order.getTemplate()).toLowerCase(Locale.ROOT).contains(needle)
                            || order.getTemplate().getType().name().toLowerCase(Locale.ROOT).replace('_', ' ').contains(needle))
                    .sorted(sort.comparator())
                    .toList();
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected int previousSlot() {
            return slot("previous-page", 46);
        }

        @Override
        protected int nextSlot() {
            return slot("next-page", 52);
        }

        @Override
        protected void drawChrome() {
            set(slot("sort", 47), optionButton("sort-button",
                    Arrays.stream(OrderSort.values()).map(OrderSort::getKey).toList(), "sort-options", sort.getKey()),
                    Click.of(() -> {
                        sort = sort.next();
                        refresh();
                    }));
            set(slot("filter", 48), optionButton("filter-button",
                    Arrays.stream(OrderCategory.values()).map(OrderCategory::getKey).toList(), "filter-options", category.getKey()),
                    Click.of(() -> {
                        category = category.next();
                        refresh();
                    }));
            set(slot("refresh", 49), Items.from(layout().getConfigurationSection("refresh-button")).build(), Click.of(this::refresh));
            set(slot("search", 50), Items.from(layout().getConfigurationSection("search-button"),
                    "query", query.isEmpty() ? Layouts.text(layout(), "no-query", "none") : query).build(),
                    Click.split(() -> ChatPrompt.ask(getPlayer(), Layouts.text(layout(), "search-prompt", "&#00FC88Type what to search for."),
                            text -> {
                                query = text;
                                open();
                            }), () -> {
                        query = "";
                        refresh();
                    }));
            set(slot("your-orders", 51), Items.from(layout().getConfigurationSection("your-orders-button")).build(),
                    Click.of(() -> new Mine(getPlayer()).open()));
            if (entries().isEmpty()) {
                set(22, Items.from(layout().getConfigurationSection("empty")).build());
            }
        }

        @Override
        protected ItemStack render(Order order) {
            ItemStack icon = orderIcon(order, layout().getConfigurationSection("order-item"));
            if (PermissionHelper.has(getPlayer(), OrdersModule.ADMIN_PERMISSION)) {
                icon = Items.of(icon).addLore(layout().getStringList("admin-lore")).build();
            }
            return icon;
        }

        @Override
        protected void onClick(Order order, InventoryClickEvent event) {
            Player player = getPlayer();
            if (event.getClick() == ClickType.SHIFT_RIGHT && PermissionHelper.has(player, OrdersModule.ADMIN_PERMISSION)) {
                orders().cancel(player, order, this::refresh);
                return;
            }
            if (order.getOwner().equals(player.getUniqueId())) {
                new Mine(player).open();
                return;
            }
            orders().openDelivery(player, order);
        }
    }

    // ---- the player's own orders ---------------------------------------------------------------

    static final class Mine extends PagedMenu<Order> {
        Mine(Player player) {
            super(player, Layouts.text(layout(), "your-orders-title", "ʏᴏᴜʀ ᴏʀᴅᴇʀѕ"), 6);
        }

        @Override
        protected List<Order> entries() {
            return orders().ownedBy(getPlayer().getUniqueId());
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            int active = orders().usedSlots(getPlayer().getUniqueId());
            set(slot("create", 4), Items.from(layout().getConfigurationSection("create-button"),
                    "active", active, "limit", orders().limit(getPlayer())).build(),
                    Click.of(() -> startCreate(getPlayer())));
            set(slot("back", 49), Items.back(), Click.of(() -> new Browse(getPlayer()).open()));
            if (entries().isEmpty()) {
                set(22, Items.from(layout().getConfigurationSection("no-orders")).build());
            }
        }

        @Override
        protected ItemStack render(Order order) {
            return orderIcon(order, layout().getConfigurationSection(order.getStatus() == OrderStatus.ACTIVE
                    ? "your-order-item" : "your-closed-order-item"));
        }

        @Override
        protected void onClick(Order order, InventoryClickEvent event) {
            if (event.isRightClick()) {
                orders().cancel(getPlayer(), order, this::refresh);
            } else {
                orders().collect(getPlayer(), order, this::refresh);
            }
        }
    }

    // ---- posting an order -----------------------------------------------------------------------

    /** Asks for the item, then the amount, then the price each, and posts the order. */
    public static void startCreate(Player player) {
        OpenCore plugin = OpenCore.getInstance();
        ChatPrompt.ask(player, plugin.getMessages().raw("orders.prompt-item"), text -> {
            Material exact = Material.matchMaterial(text.trim().replace(' ', '_'));
            if (exact != null && exact.isItem() && !exact.isAir()) {
                askAmount(player, new ItemStack(exact));
                return;
            }
            String needle = text.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
            List<Material> matches = Arrays.stream(Material.values())
                    .filter(material -> material.isItem() && !material.isAir())
                    .filter(material -> material.name().toLowerCase(Locale.ROOT).contains(needle))
                    .limit(PICKER_LIMIT)
                    .toList();
            if (matches.isEmpty()) {
                plugin.getMessages().send(player, "orders.no-match", "query", text);
                return;
            }
            new Picker(player, matches, material -> askAmount(player, new ItemStack(material))).open();
        });
    }

    /** Asks for the amount and price each for {@code item}, then posts the order. */
    public static void askAmount(Player player, ItemStack item) {
        OpenCore plugin = OpenCore.getInstance();
        String name = OrdersModule.itemName(item);
        ChatPrompt.ask(player, plugin.getMessages().raw("orders.prompt-amount", "item", name), amountText -> {
            double amount = Numbers.parse(amountText);
            if (Double.isNaN(amount) || amount < 1 || amount != Math.floor(amount) || amount > Integer.MAX_VALUE) {
                plugin.getMessages().send(player, "orders.bad-amount",
                        "max", Numbers.grouped(plugin.getConf().integer("orders.max-amount", 100_000)));
                return;
            }
            ChatPrompt.ask(player, plugin.getMessages().raw("orders.prompt-price", "item", name), priceText -> {
                double price = Numbers.parse(priceText);
                if (Double.isNaN(price)) {
                    plugin.getMessages().send(player, "orders.bad-price",
                            "min", Numbers.money(plugin.getConf().decimal("orders.min-price-each", 1.0D)));
                    return;
                }
                OpenCore.getInstance().getOrders().create(player, item, (int) amount, price);
            });
        });
    }

    /** Pick one item from search results. */
    static final class Picker extends PagedMenu<Material> {
        private final List<Material> materials;
        private final Consumer<Material> chosen;

        Picker(Player player, List<Material> materials, Consumer<Material> chosen) {
            super(player, Layouts.text(layout(), "picker-title", "ᴄʜᴏᴏѕᴇ ᴀɴ ɪᴛᴇᴍ"), 6);
            this.materials = materials;
            this.chosen = chosen;
        }

        @Override
        protected List<Material> entries() {
            return materials;
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected ItemStack render(Material material) {
            return Items.of(material).lore(layout().getStringList("picker-lore")).hideAttributes().build();
        }

        @Override
        protected void onClick(Material material, InventoryClickEvent event) {
            getPlayer().closeInventory();
            chosen.accept(material);
        }
    }
}
