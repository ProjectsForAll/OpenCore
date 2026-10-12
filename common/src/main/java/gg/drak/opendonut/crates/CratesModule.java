package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.util.Numbers;
import gg.drak.opendonut.util.StoredLocation;
import gg.drak.opendonut.util.Text;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Crates: blocks that open a shop of rewards bought with vote credits or crate tokens,
 * one fixed price per purchase ({@code crates.yml}). Playtime and sharded crate tokens are
 * per-player balances bought in {@code /crates} with gems or shards. Each player sees their own
 * rolled amount for every reward; the amounts are saved ({@code crate_rolls}) and only
 * rolled again, for the whole crate, after that player buys from it.
 *
 * <p>Crate blocks are kept in {@code data/crates.yml}. A crate can sit on any number of
 * blocks, which are protected from breaking, explosions and pistons.
 */
public final class CratesModule implements Module, Listener, PlayerLifecycle.PlayerData {
    static final String ADMIN = "opendonut.crates.admin";

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Map<String, Crate> crates = new LinkedHashMap<>();
    /** Block key ({@code world;x;y;z}) to crate id. */
    private final Map<String, String> positions = new ConcurrentHashMap<>();
    /** Per player: crate id to reward key to rolled amount. */
    private final Map<UUID, Map<String, Map<String, Integer>>> rolls = new ConcurrentHashMap<>();
    /** Players choosing a block for /setcrate (the crate id) or /delcrate (an empty string). */
    private final Map<UUID, String> pending = new ConcurrentHashMap<>();
    @Getter
    private BalanceStore gemTokens;
    @Getter
    private BalanceStore shardTokens;
    private YamlFile data;
    private CrateHolograms holograms;
    private String rollTable;

    @Override
    public void enable() {
        rollTable = plugin.getDatabase().table("crate_rolls");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + rollTable + " ("
                + "uuid VARCHAR(36) NOT NULL, "
                + "crate VARCHAR(64) NOT NULL, "
                + "item VARCHAR(64) NOT NULL, "
                + "amount INT NOT NULL, "
                + "PRIMARY KEY (uuid, crate, item))");
        // Gem crate tokens were play crate tokens in config-version 3, under that table name.
        plugin.getDatabase().renameTable("play_crate_tokens", "gem_crate_tokens");
        gemTokens = new BalanceStore("gem_crate_tokens", 0, true);
        gemTokens.createTable();
        shardTokens = new BalanceStore("shard_crate_tokens", 0, true);
        shardTokens.createTable();
        plugin.getLifecycle().register(gemTokens);
        plugin.getLifecycle().register(shardTokens);
        data = new YamlFile("data/crates.yml", false);
        loadCrates();
        loadPositions();
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
        holograms = new CrateHolograms();
        holograms.start();
        new SetCrateCommand();
        new DelCrateCommand();
        new CratesCommand();
        new CrateTokenCommand();
    }

    @Override
    public void disable() {
        if (holograms != null) {
            holograms.stop();
        }
    }

    @Override
    public void reload() {
        holograms.stop();
        loadCrates();
        data.reload();
        loadPositions();
        holograms.start();
    }

    YamlConfiguration config() {
        return plugin.getFiles().get("crates.yml");
    }

    private void loadCrates() {
        crates.clear();
        ConfigurationSection section = config().getConfigurationSection("crates");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection crateSection = section.getConfigurationSection(id);
            Crate crate = crateSection == null ? null : Crate.parse(id, crateSection);
            if (crate == null) {
                plugin.logWarning("crates.yml: crate '" + id + "' has no valid type (VOTE, GEM or SHARD); skipped.");
                continue;
            }
            crates.put(id, crate);
        }
    }

    private void loadPositions() {
        positions.clear();
        ConfigurationSection section = data.getYaml().getConfigurationSection("positions");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            for (String key : section.getStringList(id)) {
                positions.put(key, id);
            }
        }
    }

    private void savePositions() {
        Map<String, List<String>> byCrate = new LinkedHashMap<>();
        positions.forEach((key, id) -> byCrate.computeIfAbsent(id, ignored -> new ArrayList<>()).add(key));
        data.getYaml().set("positions", null);
        byCrate.forEach((id, keys) -> data.getYaml().set("positions." + id, keys));
        data.save();
    }

    // ---- lookups -------------------------------------------------------------------------

    List<Crate> crates() {
        return new ArrayList<>(crates.values());
    }

    Crate crate(String id) {
        return id == null ? null : crates.get(id);
    }

    Map<String, String> positions() {
        return positions;
    }

    Crate at(Block block) {
        return crate(positions.get(key(block)));
    }

    boolean isCrate(Block block) {
        return positions.containsKey(key(block));
    }

    long price(CrateType type) {
        return Math.max(0, config().getLong("types." + type.name() + ".price", 1));
    }

    /** What one token of a gem or shard crate costs, in {@link #tokenCurrency}. */
    long tokenPrice(CrateType type) {
        return Math.max(0, config().getLong("tokens." + type.name() + ".price", 50));
    }

    /** The currency tokens are bought with: gems for gem crates, shards for shard crates. */
    BalanceStore tokenCurrency(CrateType type) {
        return type == CrateType.SHARD ? plugin.getShards().getStore() : plugin.getGems().getStore();
    }

    String currency(CrateType type) {
        return config().getString("types." + type.name() + ".currency", type.name());
    }

    String balance(Player player, CrateType type) {
        return Numbers.compact(type.store().get(player.getUniqueId()));
    }

    static String key(Block block) {
        return block.getWorld().getName() + ";" + block.getX() + ";" + block.getY() + ";" + block.getZ();
    }

    /** The block a key names, or null when its world is not loaded. */
    static Block block(String key) {
        String[] parts = key.split(";");
        if (parts.length != 4) {
            return null;
        }
        World world = Bukkit.getWorld(parts[0]);
        if (world == null) {
            return null;
        }
        try {
            return world.getBlockAt(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    // ---- rolls ---------------------------------------------------------------------------

    @Override
    public void load(UUID uuid, String name) {
        Map<String, Map<String, Integer>> mine = new ConcurrentHashMap<>();
        plugin.getDatabase().query("SELECT crate, item, amount FROM " + rollTable + " WHERE uuid = ?", row -> {
            mine.computeIfAbsent(row.getString(1), ignored -> new ConcurrentHashMap<>()).put(row.getString(2), row.getInt(3));
            return null;
        }, uuid);
        rolls.put(uuid, mine);
    }

    @Override
    public void unload(Player player) {
        rolls.remove(player.getUniqueId());
        pending.remove(player.getUniqueId());
        if (holograms != null) {
            holograms.forget(player);
        }
    }

    /** The player's amount for each reward in the crate, rolling any that are missing or out of range. */
    Map<String, Integer> rolls(Player player, Crate crate) {
        UUID uuid = player.getUniqueId();
        Map<String, Integer> mine = rolls.computeIfAbsent(uuid, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(crate.id(), ignored -> new ConcurrentHashMap<>());
        for (CrateItem item : crate.items()) {
            Integer amount = mine.get(item.key());
            if (amount == null || !item.inRange(amount)) {
                saveRoll(uuid, crate, item, mine);
            }
        }
        return mine;
    }

    private void reroll(Player player, Crate crate) {
        Map<String, Integer> mine = rolls.computeIfAbsent(player.getUniqueId(), ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(crate.id(), ignored -> new ConcurrentHashMap<>());
        for (CrateItem item : crate.items()) {
            saveRoll(player.getUniqueId(), crate, item, mine);
        }
    }

    private void saveRoll(UUID uuid, Crate crate, CrateItem item, Map<String, Integer> mine) {
        int amount = item.roll();
        mine.put(item.key(), amount);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(rollTable, new String[]{"uuid", "crate", "item"}, new String[]{"amount"}),
                uuid, crate.id(), item.key(), amount));
    }

    // ---- buying --------------------------------------------------------------------------

    void open(Player player, Crate crate) {
        if (!crate.enabled()) {
            plugin.getMessages().send(player, "crates.disabled");
            return;
        }
        new CrateMenu(player, crate).open();
    }

    /** Charges the crate's price and gives the reward at the player's rolled amount; false when they cannot pay. */
    boolean buy(Player player, Crate crate, CrateItem item) {
        int amount = rolls(player, crate).getOrDefault(item.key(), item.min());
        long price = price(crate.type());
        if (price > 0 && !crate.type().store().withdraw(player.getUniqueId(), price)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1F, 1F);
            return false;
        }
        ItemStack reward = item.create(crate);
        give(player, reward, amount);
        reroll(player, crate);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1F, 1F);
        plugin.getMessages().send(player, "crates.bought", "amount", amount, "item", Text.plain(reward.effectiveName()),
                "price", Numbers.compact(price), "currency", currency(crate.type()));
        return true;
    }

    /** Buys one gem or shard crate token; false (with a villager "no") when the player cannot pay. */
    boolean buyToken(Player player, CrateType type) {
        long price = tokenPrice(type);
        if (type == CrateType.VOTE || (price > 0 && !tokenCurrency(type).withdraw(player.getUniqueId(), price))) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1F, 1F);
            return false;
        }
        type.store().deposit(player.getUniqueId(), 1);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1F, 1F);
        plugin.getMessages().send(player, "crates.token-bought", "tokens", balance(player, type), "currency", currency(type));
        return true;
    }

    /** Gives {@code amount} of {@code item} in stack-sized pieces, dropping what does not fit. */
    private static void give(Player player, ItemStack item, int amount) {
        int left = amount;
        while (left > 0) {
            ItemStack stack = item.clone();
            int size = Math.min(left, stack.getMaxStackSize());
            stack.setAmount(size);
            left -= size;
            for (ItemStack overflow : player.getInventory().addItem(stack).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), overflow);
            }
        }
    }

    // ---- placing and removing crate blocks ----------------------------------------------------

    void select(Player player, String crateId) {
        pending.put(player.getUniqueId(), crateId == null ? "" : crateId);
    }

    /** Uses the block for the player's pending /setcrate or /delcrate; false when nothing was pending. */
    private boolean choose(Player player, Block block) {
        String crateId = pending.remove(player.getUniqueId());
        if (crateId == null) {
            return false;
        }
        String key = key(block);
        String existing = positions.get(key);
        String location = StoredLocation.describe(block.getLocation());
        if (crateId.isEmpty()) {
            if (existing == null) {
                plugin.getMessages().send(player, "crates.not-a-crate");
                return true;
            }
            positions.remove(key);
            savePositions();
            plugin.getMessages().send(player, "crates.deleted", "crate", existing, "location", location);
            return true;
        }
        if (existing != null) {
            plugin.getMessages().send(player, "crates.already-crate", "crate", existing);
            return true;
        }
        positions.put(key, crateId);
        savePositions();
        plugin.getMessages().send(player, "crates.set", "crate", crateId, "location", location);
        return true;
    }

    // ---- listeners -----------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null || event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.LEFT_CLICK_BLOCK && event.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        Player player = event.getPlayer();
        if (choose(player, block)) {
            event.setCancelled(true);
            return;
        }
        Crate crate = at(block);
        if (crate == null) {
            return;
        }
        event.setCancelled(true);
        if (plugin.getConf().feature("crates")) {
            open(player, crate);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent event) {
        if (choose(event.getPlayer(), event.getBlock()) || isCrate(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isCrate);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isCrate);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isCrate)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isCrate)) {
            event.setCancelled(true);
        }
    }

    /** Where a crate block's hologram sits: centred, {@code hologram.height} above the block's base. */
    Location hologramLocation(Block block) {
        return block.getLocation().add(0.5, config().getDouble("hologram.height", 1.3), 0.5);
    }
}
