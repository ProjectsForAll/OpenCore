package gg.drak.opencore.util;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Bridges the server versions OpenCore runs on: Spigot 1.20.1 (and Forge hybrids built on
 * it) through current Paper. The code compiles against the 1.20.1 API; anything newer or
 * Paper-only is looked up once by reflection and used only when the server has it, with a
 * 1.20.1 equivalent otherwise.
 */
@UtilityClass
public class Compat {
    /** Whether the server is Paper (or a fork of it). */
    public static final boolean PAPER = hasClass("io.papermc.paper.event.player.AsyncChatEvent");

    private static final Method TELEPORT_ASYNC = method(Entity.class, "teleportAsync", Location.class,
            PlayerTeleportEvent.TeleportCause.class);
    private static final Method OFFLINE_IF_CACHED = method(Bukkit.getServer() == null ? null : Bukkit.getServer().getClass(),
            "getOfflinePlayerIfCached", String.class);
    private static final Method GLINT_OVERRIDE = method(ItemMeta.class, "setEnchantmentGlintOverride", Boolean.class);
    private static final Method HIDE_TOOLTIP = method(ItemMeta.class, "setHideTooltip", boolean.class);

    private static final Method LAST_LOGIN = method(OfflinePlayer.class, "getLastLogin");

    /** When an online player logged in, in epoch milliseconds, or 0 on servers that do not say (Spigot). */
    public static long loginTime(Player player) {
        return LAST_LOGIN != null && invoke(LAST_LOGIN, player) instanceof Long time ? time : 0L;
    }

    public static boolean hasClass(String name) {
        try {
            Class.forName(name, false, Compat.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError missing) {
            return false;
        }
    }

    public static Method method(Class<?> owner, String name, Class<?>... parameters) {
        if (owner == null) {
            return null;
        }
        try {
            return owner.getMethod(name, parameters);
        } catch (NoSuchMethodException | LinkageError missing) {
            return null;
        }
    }

    /**
     * Calls the public method {@code name} on {@code target}, declared by a public class or
     * interface it implements (server implementation classes are often not public). Returns
     * {@link #MISSING} when no such method takes these arguments.
     */
    public static Object call(Object target, String name, Object... args) {
        Method method = publicMethod(target.getClass(), name, args);
        return method == null ? MISSING : invoke(method, target, args);
    }

    /** What {@link #call} returns when the method does not exist. */
    public static final Object MISSING = new Object();

    private static Method publicMethod(Class<?> type, String name, Object[] args) {
        if (type == null) {
            return null;
        }
        if (java.lang.reflect.Modifier.isPublic(type.getModifiers())) {
            for (Method method : type.getMethods()) {
                if (method.getName().equals(name) && accepts(method.getParameterTypes(), args)) {
                    return method;
                }
            }
        }
        for (Class<?> parent : type.getInterfaces()) {
            Method method = publicMethod(parent, name, args);
            if (method != null) {
                return method;
            }
        }
        return publicMethod(type.getSuperclass(), name, args);
    }

    private static boolean accepts(Class<?>[] parameters, Object[] args) {
        if (parameters.length != args.length) {
            return false;
        }
        for (int i = 0; i < parameters.length; i++) {
            Class<?> parameter = parameters[i].isPrimitive() ? boxed(parameters[i]) : parameters[i];
            if (args[i] != null && !parameter.isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> boxed(Class<?> primitive) {
        if (primitive == boolean.class) {
            return Boolean.class;
        }
        if (primitive == int.class) {
            return Integer.class;
        }
        if (primitive == double.class) {
            return Double.class;
        }
        if (primitive == float.class) {
            return Float.class;
        }
        if (primitive == long.class) {
            return Long.class;
        }
        return primitive;
    }

    private static Object invoke(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not call " + method, exception.getCause() != null ? exception.getCause() : exception);
        }
    }

    /** Edits an item's meta in place, like Paper's {@code ItemStack#editMeta}. */
    public static boolean editMeta(ItemStack item, Consumer<? super ItemMeta> editor) {
        return editMeta(item, ItemMeta.class, editor);
    }

    /** Edits an item's meta in place when it is a {@code type}; false when it is not. */
    public static <M extends ItemMeta> boolean editMeta(ItemStack item, Class<M> type, Consumer<? super M> editor) {
        if (item == null) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (!type.isInstance(meta)) {
            return false;
        }
        editor.accept(type.cast(meta));
        item.setItemMeta(meta);
        return true;
    }

    /**
     * Gives an item the enchantment glint. Servers from 1.20.5 have a glint override; older
     * ones get a hidden enchantment, which also shows the glint.
     */
    public static void glint(ItemMeta meta) {
        if (GLINT_OVERRIDE != null) {
            invoke(GLINT_OVERRIDE, meta, Boolean.TRUE);
            return;
        }
        meta.addEnchant(enchantment("luck_of_the_sea"), 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
    }

    /**
     * Hides an item's tooltip. Servers before 1.20.5 cannot, so the item gets a blank name
     * and every tooltip section hidden, which leaves only an empty box on hover.
     */
    public static void hideTooltip(ItemMeta meta) {
        if (HIDE_TOOLTIP != null) {
            invoke(HIDE_TOOLTIP, meta, true);
            return;
        }
        meta.setDisplayName(" ");
        meta.addItemFlags(ItemFlag.values());
    }

    /**
     * Kills a player with out-of-world damage, which gets past armour, invulnerability and
     * totems and reads as a void death. Servers from 1.20.4 take a damage source; older
     * ones get the void as the last damage cause and their health set to zero.
     */
    public static void voidKill(Player player) {
        try {
            Class<?> sourceType = Class.forName("org.bukkit.damage.DamageSource");
            Class<?> damageType = Class.forName("org.bukkit.damage.DamageType");
            Object outOfWorld = damageType.getField("OUT_OF_WORLD").get(null);
            Object builder = sourceType.getMethod("builder", damageType).invoke(null, outOfWorld);
            Object source = Class.forName("org.bukkit.damage.DamageSource$Builder").getMethod("build").invoke(builder);
            player.getClass().getMethod("damage", double.class, sourceType).invoke(player, Float.MAX_VALUE, source);
            return;
        } catch (ReflectiveOperationException | LinkageError older) {
            // No damage sources on this server.
        }
        player.setLastDamageCause(new EntityDamageEvent(player, EntityDamageEvent.DamageCause.VOID, Float.MAX_VALUE));
        player.setHealth(0);
    }

    private static final Method SET_ITEM_NAME = method(ItemMeta.class, "setItemName", String.class);
    private static final Method GET_ITEM_NAME = method(ItemMeta.class, "getItemName");
    private static final Method HAS_ITEM_NAME = method(ItemMeta.class, "hasItemName");

    /**
     * Sets an item's base name (legacy-coloured), which unlike a custom name is not italic and
     * survives renaming. Servers before 1.20.5 have no base name, so the custom name is used;
     * null clears it.
     */
    public static void itemName(ItemMeta meta, String legacy) {
        if (SET_ITEM_NAME != null) {
            invoke(SET_ITEM_NAME, meta, legacy);
        } else {
            meta.setDisplayName(legacy == null ? null : "§r" + legacy);
        }
    }

    /** The base name {@link #itemName(ItemMeta, String)} set, or null. */
    public static String itemName(ItemMeta meta) {
        if (GET_ITEM_NAME != null && HAS_ITEM_NAME != null) {
            return Boolean.TRUE.equals(invoke(HAS_ITEM_NAME, meta)) ? (String) invoke(GET_ITEM_NAME, meta) : null;
        }
        return meta.hasDisplayName() ? meta.getDisplayName() : null;
    }

    /** The inventory's holder, without Paper taking a block snapshot for it. */
    public static org.bukkit.inventory.InventoryHolder holder(org.bukkit.inventory.Inventory inventory) {
        Object holder = call(inventory, "getHolder", false);
        return holder == MISSING ? inventory.getHolder() : (org.bukkit.inventory.InventoryHolder) holder;
    }

    /** Paper's items that stay with a dying player under keepInventory; empty elsewhere. */
    @SuppressWarnings("unchecked")
    public static java.util.List<ItemStack> itemsToKeep(org.bukkit.event.entity.PlayerDeathEvent event) {
        Object kept = call(event, "getItemsToKeep");
        return kept instanceof java.util.List<?> list ? (java.util.List<ItemStack>) list : new java.util.ArrayList<>();
    }

    /** The name an item shows: its custom name, else its base name, else its material's name. */
    public static String displayName(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            return meta.getDisplayName();
        }
        String base = meta == null ? null : itemName(meta);
        if (base != null) {
            return base;
        }
        String[] words = item.getType().name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder out = new StringBuilder();
        for (String word : words) {
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    private static final java.util.Set<String> HARMFUL_EFFECTS = java.util.Set.of("slowness", "mining_fatigue",
            "instant_damage", "nausea", "blindness", "hunger", "weakness", "poison", "wither", "levitation", "unluck",
            "bad_omen", "darkness", "infested", "oozing", "weaving", "wind_charged", "raid_omen", "trial_omen");

    /** Whether an effect is harmful. Paper says so itself; elsewhere the vanilla list decides. */
    public static boolean harmful(org.bukkit.potion.PotionEffectType type) {
        Object category = call(type, "getEffectCategory");
        if (category == MISSING) {
            category = call(type, "getCategory");
        }
        if (category != MISSING && category != null) {
            return category.toString().equals("HARMFUL");
        }
        return HARMFUL_EFFECTS.contains(type.getKey().getKey());
    }

    /** Whether a move crossed into another block. */
    public static boolean changedBlock(org.bukkit.event.player.PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        return to != null && (from.getBlockX() != to.getBlockX() || from.getBlockY() != to.getBlockY()
                || from.getBlockZ() != to.getBlockZ() || from.getWorld() != to.getWorld());
    }

    /**
     * Loads (generating if needed) a chunk. Paper does it off the main thread; elsewhere it
     * is loaded on the main thread, and the future completes there.
     */
    @SuppressWarnings("unchecked")
    public static CompletableFuture<org.bukkit.Chunk> chunkAtAsync(org.bukkit.World world, int x, int z) {
        Object future = call(world, "getChunkAtAsync", x, z, true);
        if (future != MISSING) {
            return (CompletableFuture<org.bukkit.Chunk>) future;
        }
        if (Bukkit.isPrimaryThread()) {
            return CompletableFuture.completedFuture(world.getChunkAt(x, z));
        }
        CompletableFuture<org.bukkit.Chunk> result = new CompletableFuture<>();
        Bukkit.getScheduler().runTask(gg.drak.opencore.OpenCore.getInstance(), () -> {
            try {
                result.complete(world.getChunkAt(x, z));
            } catch (Throwable throwable) {
                result.completeExceptionally(throwable);
            }
        });
        return result;
    }

    /** Sets a player's experience to {@code points} in total, as levels plus progress. */
    public static void setTotalExperience(Player player, int points) {
        player.setLevel(0);
        player.setExp(0);
        player.setTotalExperience(0);
        if (points > 0) {
            player.giveExp(points);
        }
    }

    /**
     * Registers {@code handler} for the event class named {@code eventClass} when this server
     * has it (Paper-only and newer events). Returns false, registering nothing, when it does not.
     */
    public static boolean registerOptional(String eventClass, org.bukkit.event.Listener listener,
                                           org.bukkit.event.EventPriority priority, boolean ignoreCancelled,
                                           Consumer<org.bukkit.event.Event> handler) {
        Class<? extends org.bukkit.event.Event> type;
        try {
            type = Class.forName(eventClass).asSubclass(org.bukkit.event.Event.class);
        } catch (ClassNotFoundException | ClassCastException | LinkageError missing) {
            return false;
        }
        Bukkit.getPluginManager().registerEvent(type, listener, priority, (ignored, event) -> {
            if (type.isInstance(event)) {
                handler.accept(event);
            }
        }, gg.drak.opencore.OpenCore.getInstance(), ignoreCancelled);
        return true;
    }

    private static final Method TOP_INVENTORY = method(org.bukkit.inventory.InventoryView.class, "getTopInventory");

    /**
     * The top inventory of what {@code player} has open. {@code InventoryView} is a class up to
     * 1.20.6 and an interface from 1.21, so a direct call compiled against one breaks on the
     * other; reflection works on both.
     */
    public static org.bukkit.inventory.Inventory topInventory(org.bukkit.entity.HumanEntity player) {
        return (org.bukkit.inventory.Inventory) invoke(TOP_INVENTORY, player.getOpenInventory());
    }

    /**
     * The player's own profile. Paper's {@code getPlayerProfile} returns its own profile type,
     * a different method signature from Spigot's, so it is called by name.
     */
    public static org.bukkit.profile.PlayerProfile playerProfile(Player player) {
        return (org.bukkit.profile.PlayerProfile) call(player, "getPlayerProfile");
    }

    /**
     * Spawns an entity, running {@code setup} before it is added to the world. Newer servers
     * take a {@code java.util.function.Consumer}, older ones Bukkit's own {@code Consumer}.
     */
    @SuppressWarnings("unchecked")
    public static <T extends Entity> T spawn(Location location, Class<T> type, Consumer<? super T> setup) {
        org.bukkit.World world = location.getWorld();
        Method modern = method(org.bukkit.RegionAccessor.class, "spawn", Location.class, Class.class, Consumer.class);
        if (modern != null) {
            return (T) invoke(modern, world, location, type, setup);
        }
        return LegacySpawn.spawn(world, location, type, setup);
    }

    /** Kept apart so servers without Bukkit's {@code Consumer} never link it. */
    private static final class LegacySpawn {
        @SuppressWarnings("deprecation")
        static <T extends Entity> T spawn(org.bukkit.World world, Location location, Class<T> type, Consumer<? super T> setup) {
            org.bukkit.util.Consumer<T> legacy = setup::accept;
            return world.spawn(location, type, legacy);
        }
    }

    /** The first of {@code names} this server's {@link ItemFlag} has; Bukkit renamed several. */
    public static ItemFlag itemFlag(String... names) {
        for (String name : names) {
            try {
                return ItemFlag.valueOf(name);
            } catch (IllegalArgumentException missing) {
                // Try the next name.
            }
        }
        return null;
    }

    /** Paper teleports asynchronously (loading chunks off the main thread); elsewhere it is immediate. */
    public static CompletableFuture<Boolean> teleportAsync(Entity entity, Location location) {
        return teleportAsync(entity, location, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    @SuppressWarnings("unchecked")
    public static CompletableFuture<Boolean> teleportAsync(Entity entity, Location location, PlayerTeleportEvent.TeleportCause cause) {
        if (TELEPORT_ASYNC != null) {
            return (CompletableFuture<Boolean>) invoke(TELEPORT_ASYNC, entity, location, cause);
        }
        return CompletableFuture.completedFuture(entity.teleport(location, cause));
    }

    /** Whether {@code item} is nothing: null, air or an amount of zero. */
    public static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir() || item.getAmount() <= 0;
    }

    /** One of {@code item}. */
    public static ItemStack asOne(ItemStack item) {
        return asQuantity(item, 1);
    }

    public static ItemStack asQuantity(ItemStack item, int amount) {
        ItemStack copy = item.clone();
        copy.setAmount(amount);
        return copy;
    }

    /** The location of the block {@code location} is in: whole coordinates, no rotation. */
    public static Location blockLocation(Location location) {
        return new Location(location.getWorld(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    /** Whether the chunk {@code location} is in is loaded, without loading it. */
    public static boolean isChunkLoaded(Location location) {
        return location.getWorld() != null && location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    public static int clamp(long value, int min, int max) {
        return (int) Math.min(max, Math.max(min, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.min(max, Math.max(min, value));
    }

    /**
     * The player who has joined under {@code name}, without a blocking profile lookup. Paper
     * answers from its user cache; elsewhere the known offline players are searched.
     */
    public static OfflinePlayer offlinePlayerIfCached(String name) {
        if (name == null) {
            return null;
        }
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        if (OFFLINE_IF_CACHED != null) {
            return (OfflinePlayer) invoke(OFFLINE_IF_CACHED, Bukkit.getServer(), name);
        }
        for (OfflinePlayer player : Bukkit.getOfflinePlayers()) {
            if (name.equalsIgnoreCase(player.getName())) {
                return player;
            }
        }
        return null;
    }

    /** The first of {@code keys} (vanilla ids) the attribute registry has; 1.21.3 dropped the {@code generic.} prefixes. */
    public static Attribute attribute(String... keys) {
        for (String key : keys) {
            Attribute attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(key));
            if (attribute != null) {
                return attribute;
            }
        }
        return null;
    }

    public static Attribute maxHealth() {
        return attribute("max_health", "generic.max_health");
    }

    /** The enchantment with vanilla id {@code key}, such as {@code looting}. */
    public static Enchantment enchantment(String key) {
        return Registry.ENCHANTMENT.get(NamespacedKey.minecraft(key));
    }

    /** The material named {@code name}, or null on servers that predate it. */
    public static Material material(String name) {
        return Material.getMaterial(name.toUpperCase(Locale.ROOT));
    }

    /** The server's command map; Bukkit only exposes it on the server implementation. */
    public static CommandMap commandMap() {
        Object map = call(Bukkit.getServer(), "getCommandMap");
        if (map instanceof CommandMap commandMap) {
            return commandMap;
        }
        throw new IllegalStateException("This server does not expose its command map");
    }

    /** The command map's label → command table, which only Paper exposes through the API. */
    @SuppressWarnings("unchecked")
    public static Map<String, Command> knownCommands(CommandMap map) {
        Object known = call(map, "getKnownCommands");
        if (known instanceof Map<?, ?> table) {
            return (Map<String, Command>) table;
        }
        try {
            Field field = SimpleCommandMap.class.getDeclaredField("knownCommands");
            field.setAccessible(true);
            return (Map<String, Command>) field.get(map);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            throw new IllegalStateException("Could not read the command map", exception);
        }
    }

    /** All the experience points a player holds: their levels' worth plus progress into the next. */
    public static int totalExperience(Player player) {
        int level = player.getLevel();
        int points;
        if (level <= 16) {
            points = level * level + 6 * level;
        } else if (level <= 31) {
            points = (int) (2.5 * level * level - 40.5 * level + 360);
        } else {
            points = (int) (4.5 * level * level - 162.5 * level + 2220);
        }
        return points + Math.round(player.getExp() * player.getExpToLevel());
    }
}
