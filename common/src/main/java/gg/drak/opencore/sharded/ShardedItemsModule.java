package gg.drak.opencore.sharded;

import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.items.CustomItems;
import gg.drak.opencore.util.Text;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Sharded items ({@link ShardedItem}): the veinmining and replanting books (dragged onto a
 * tool in the inventory to apply), the 3x3x3 bore pickaxe and shovel, the tree-felling
 * woodchopper axe, and healplate armor.
 *
 * <p>Extra blocks are broken with {@link Player#breakBlock}, which fires a normal break
 * event for each, so protection plugins, crates, fortune and silk touch all apply. Those
 * nested breaks are marked so they never start another vein, bore or felling, and cost no
 * durability or hunger.
 */
public final class ShardedItemsModule implements Module, Listener {
    private static final List<EquipmentSlot> ARMOR_SLOTS =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    /** The netherite tools whose drops a bore gives for blocks it cannot harvest itself. */
    private static final List<Material> HARVEST_TOOLS =
            List.of(Material.NETHERITE_PICKAXE, Material.NETHERITE_SHOVEL, Material.NETHERITE_AXE, Material.NETHERITE_HOE);

    private final OpenCore plugin = OpenCore.getInstance();
    /** Players whose extra blocks are being broken right now. */
    private final Set<UUID> breaking = ConcurrentHashMap.newKeySet();
    /** Where the drops of a player's extra blocks land: the centre of the block the player broke. */
    private final Map<UUID, Location> dropAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> healplateReady = new ConcurrentHashMap<>();

    @Override
    public void enable() {
        plugin.registerListener(this);
        plugin.registerListener(new ItemUpdater());
        new CustomEnchantCommand();
        new HealplateCommand();
        new ChargesCommand();
        registerItems();
        dropStaleSettings();
    }

    /**
     * config.yml files from earlier 3.0 builds hold {@code bore.max-uses} at its old 1000
     * default, and {@code healplate.recharge-cost}, a flat price per refill. The settings are
     * {@code bore.uses} and {@code healplate.charges-per-shard}, so the stale keys are removed
     * rather than left looking like they do something.
     */
    private void dropStaleSettings() {
        boolean changed = false;
        for (String path : List.of("bore.max-uses", "healplate.recharge-cost")) {
            if (plugin.getConf().yaml().contains(path, true)) {
                plugin.getConf().yaml().set(path, null);
                changed = true;
            }
        }
        if (changed) {
            plugin.getConf().save();
        }
    }

    /**
     * Puts every sharded item in BOU's item factory as {@code opencore:<id>}, and each level
     * of a multi-level enchant book as {@code opencore:<book id>_<level>}.
     */
    private static void registerItems() {
        for (ShardedItem item : ShardedItem.values()) {
            CustomItems.register(item.id(), item::create);
        }
        for (CustomEnchant enchant : CustomEnchant.values()) {
            for (int level = 1; enchant.getMaxLevel() > 1 && level <= enchant.getMaxLevel(); level++) {
                int applied = level;
                CustomItems.register(enchant.getBook().id() + "_" + applied, () -> enchant.createBook(applied));
            }
        }
    }

    private boolean enabled() {
        return plugin.getConf().feature("sharded-items");
    }

    // ---- applying books ---------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onApplyBook(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !enabled()) {
            return;
        }
        CustomEnchant enchant = CustomEnchant.byBook(ShardedItem.of(event.getCursor()));
        ItemStack tool = event.getCurrentItem();
        if (enchant == null || tool == null || tool.getAmount() != 1 || !enchant.canApply(tool)) {
            // Anything else is an ordinary click, so vanilla swaps the book with it.
            return;
        }
        event.setCancelled(true);
        int level = Math.min(ShardedItem.level(event.getCursor()), enchant.getMaxLevel());
        String label = enchant.label(level);
        if (enchant.level(tool) > 0) {
            plugin.getMessages().send(player, "sharded.already-applied", "item", enchant.getLabel());
            return;
        }
        enchant.apply(tool, level);
        event.setCurrentItem(tool);
        ItemStack cursor = event.getCursor();
        cursor.setAmount(cursor.getAmount() - 1);
        event.setCursor(cursor.getAmount() <= 0 ? null : cursor);
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1F, 1F);
        plugin.getMessages().send(player, "sharded.applied", "item", label);
    }

    // ---- veinmining, bore and woodchopper ---------------------------------------------

    /** A block a veinmine starts from: its type before anything was broken, and how many blocks its vein may hold. */
    private record Seed(Block block, Material type, int cap) {
    }

    /**
     * A bore breaks the 3x3x3 around the block, and a woodchopper fells the tree. Veinmining
     * on the tool then runs from the broken block and from every block the bore took, so
     * veins that run through the bored area are still followed. A bore or woodchopper at 0
     * charges breaks only the one block, with any veinmining on it still working.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (breaking.contains(player.getUniqueId()) || !enabled()) {
            return;
        }
        ItemStack tool = player.getInventory().getItemInMainHand();
        ShardedItem sharded = ShardedItem.of(tool);
        Block origin = event.getBlock();
        boolean charged = LimitedTools.uses(tool) > 0;
        boolean veinmining = CustomEnchant.VEINMINING.uses(tool) > 0;
        List<Seed> seeds = new ArrayList<>();
        if (veinmining) {
            addSeed(seeds, tool.getType(), origin);
        }
        if (charged && sharded.isBore()) {
            List<Block> targets = boreTargets(origin);
            if (veinmining) {
                for (Block block : targets) {
                    addSeed(seeds, tool.getType(), block);
                }
            }
            origin.getWorld().playSound(origin.getLocation().clone().add(0.5, 0.5, 0.5), Sound.ENTITY_GENERIC_EXPLODE, 0.6F, 1F);
            breakAll(player, origin, targets, tool.getType());
            spendToolUse(player, sharded);
        } else if (charged && sharded == ShardedItem.WOODCHOPPER_AXE && Tag.LOGS.isTagged(origin.getType())) {
            if (fell(player, origin, tool.getType()) > 0) {
                spendToolUse(player, sharded);
            }
            // The felled tree is every connected log, so a log veinmine has nothing left to take.
            return;
        }
        if (!seeds.isEmpty()) {
            veinmine(player, origin, seeds);
        }
    }

    /**
     * Blocks that a bore, veinmine or woodchopper breaks beyond the first cost the tool no
     * durability.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToolDamage(PlayerItemDamageEvent event) {
        if (breaking.contains(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /** Blocks that a bore, veinmine or woodchopper breaks beyond the first cost no hunger or saturation. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExhaustion(EntityExhaustionEvent event) {
        if (event.getEntity() instanceof Player player && breaking.contains(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /**
     * A bore breaks any block, so a block its own tool cannot harvest (such as stone under a
     * bore shovel) drops what the netherite tool that harvests it would drop, with the bore's
     * enchants. This holds at 0 charges too, so an empty bore never destroys a block's drops.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBoreDrops(BlockBreakEvent event) {
        if (!enabled() || !event.isDropItems()) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        ShardedItem sharded = ShardedItem.of(tool);
        Block block = event.getBlock();
        if (sharded == null || !sharded.isBore() || !block.getDrops(tool, player).isEmpty()) {
            return;
        }
        for (Material type : HARVEST_TOOLS) {
            ItemStack proxy = new ItemStack(type);
            proxy.addUnsafeEnchantments(tool.getEnchantments());
            if (!block.isPreferredTool(proxy)) {
                continue;
            }
            Collection<ItemStack> drops = block.getDrops(proxy, player);
            if (drops.isEmpty()) {
                return;
            }
            event.setDropItems(false);
            Location origin = dropAt.get(player.getUniqueId());
            Location at = origin != null ? origin.clone() : block.getLocation().add(0.5, 0.5, 0.5);
            for (ItemStack drop : drops) {
                block.getWorld().dropItemNaturally(at, drop);
            }
            return;
        }
    }

    /** One use per bore break or felled tree; at 0 the tool stays in hand, empty until recharged. */
    private void spendToolUse(Player player, ShardedItem sharded) {
        ItemStack after = player.getInventory().getItemInMainHand();
        if (ShardedItem.of(after) != sharded) {
            return;
        }
        int left = LimitedTools.uses(after) - 1;
        LimitedTools.setUses(after, left);
        player.getInventory().setItemInMainHand(after);
        if (left <= 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1F, 1F);
            plugin.getMessages().send(player, "sharded.tool-empty", "item", Text.strip(sharded.getName()));
        }
    }

    /**
     * The 26 blocks of the 3x3x3 centred on {@code origin}, of any type. Air, liquids and
     * unbreakable blocks (bedrock, barriers, portal frames) are left out; protection plugins
     * still get to cancel each break.
     */
    private static List<Block> boreTargets(Block origin) {
        List<Block> targets = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    Block block = origin.getRelative(dx, dy, dz);
                    Material type = block.getType();
                    if (!type.isAir() && !block.isLiquid() && type.getHardness() >= 0) {
                        targets.add(block);
                    }
                }
            }
        }
        return targets;
    }

    /** Breaks every log of the same type connected to {@code origin}, up to {@code woodchopper.max-logs}; returns how many broke. */
    private int fell(Player player, Block origin, Material toolType) {
        int limit = Math.max(1, plugin.getConf().integer("woodchopper.max-logs", 256)) - 1;
        Material type = origin.getType();
        List<Block> tree = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        Deque<Block> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        while (!queue.isEmpty() && tree.size() < limit) {
            Block current = queue.poll();
            for (Block next : neighbours(current)) {
                if (tree.size() >= limit) {
                    break;
                }
                if (seen.add(next) && next.getType() == type) {
                    tree.add(next);
                    queue.add(next);
                }
            }
        }
        return tree.isEmpty() ? 0 : breakAll(player, origin, tree, toolType);
    }

    private static void addSeed(List<Seed> seeds, Material tool, Block block) {
        int cap = veinCap(tool, block);
        if (cap > 1) {
            seeds.add(new Seed(block, block.getType(), cap));
        }
    }

    /**
     * Mines the vein of each seed: connected blocks of the seed's type, up to its cap. The
     * whole veinmine, every seed included, spends one use however many blocks it takes.
     */
    private void veinmine(Player player, Block origin, List<Seed> seeds) {
        ItemStack tool = player.getInventory().getItemInMainHand();
        List<Block> vein = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        seen.add(origin);
        for (Seed seed : seeds) {
            seen.add(seed.block());
        }
        for (Seed seed : seeds) {
            int limit = vein.size() + seed.cap() - 1;
            Deque<Block> queue = new ArrayDeque<>();
            queue.add(seed.block());
            while (!queue.isEmpty() && vein.size() < limit) {
                Block current = queue.poll();
                for (Block next : neighbours(current)) {
                    if (vein.size() >= limit) {
                        break;
                    }
                    if (seen.add(next) && next.getType() == seed.type() && (!isCrop(seed.type()) || isMature(next.getBlockData()))) {
                        vein.add(next);
                        queue.add(next);
                    }
                }
            }
        }
        if (vein.isEmpty()) {
            return;
        }
        int broken = breakAll(player, origin, vein, tool.getType());
        ItemStack after = player.getInventory().getItemInMainHand();
        if (broken == 0 || after.getType() != tool.getType()) {
            return;
        }
        spendEnchantUses(player, after, CustomEnchant.VEINMINING, 1);
    }

    /** The 26 blocks touching {@code block}, edges and corners included. */
    private static List<Block> neighbours(Block block) {
        List<Block> around = new ArrayList<>(26);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        around.add(block.getRelative(dx, dy, dz));
                    }
                }
            }
        }
        return around;
    }

    /** Spends uses of {@code enchant} on the tool in hand, telling the player when it wears off. */
    private void spendEnchantUses(Player player, ItemStack tool, CustomEnchant enchant, int used) {
        int level = enchant.level(tool);
        if (level <= 0) {
            return;
        }
        if (enchant.use(tool, used) <= 0) {
            plugin.getMessages().send(player, "sharded.enchant-worn", "enchant", enchant.label(level),
                    "uses", enchant.maxUses(level));
        }
        player.getInventory().setItemInMainHand(tool);
    }

    /** How many blocks one veinmine may break with {@code tool} starting at {@code block}; 0 when it does not apply. */
    private static int veinCap(Material tool, Block block) {
        Material type = block.getType();
        if (Tag.ITEMS_AXES.isTagged(tool) && Tag.LOGS.isTagged(type)) {
            return 128;
        }
        if (Tag.ITEMS_PICKAXES.isTagged(tool) && (type.name().endsWith("_ORE") || type == Material.ANCIENT_DEBRIS)) {
            return 64;
        }
        if (tool == Material.SHEARS && Tag.LEAVES.isTagged(type)) {
            return 64;
        }
        if (Tag.ITEMS_SHOVELS.isTagged(tool) && (Tag.DIRT.isTagged(type) || type == Material.SAND || type == Material.RED_SAND
                || type == Material.GRAVEL || type == Material.CLAY)) {
            return 16;
        }
        if (Tag.ITEMS_HOES.isTagged(tool) && isCrop(type) && isMature(block.getBlockData())) {
            return 25;
        }
        return 0;
    }

    private static boolean isCrop(Material type) {
        return (Tag.CROPS.isTagged(type) && !type.name().endsWith("_STEM")) || type == Material.NETHER_WART;
    }

    private static boolean isMature(BlockData data) {
        return data instanceof Ageable ageable && ageable.getAge() >= ageable.getMaximumAge();
    }

    /**
     * Breaks each block as the player until the tool in hand breaks or changes; returns how
     * many broke. Their drops land at {@code origin}, the block the player broke.
     */
    private int breakAll(Player player, Block origin, List<Block> blocks, Material toolType) {
        int broken = 0;
        breaking.add(player.getUniqueId());
        dropAt.put(player.getUniqueId(), origin.getLocation().add(0.5, 0.5, 0.5));
        try {
            for (Block block : blocks) {
                if (player.getInventory().getItemInMainHand().getType() != toolType) {
                    break;
                }
                if (player.breakBlock(block)) {
                    broken++;
                }
            }
        } finally {
            breaking.remove(player.getUniqueId());
            dropAt.remove(player.getUniqueId());
        }
        return broken;
    }

    /**
     * Drops of the blocks a bore, veinmine or woodchopper breaks beyond the first land at the
     * block the player broke, so they come out in one pile. This runs after replanting has
     * taken its seed. The item entities in the event are not in the world yet, so the stacks
     * are taken out of the event and dropped again at that block.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExtraDrops(BlockDropItemEvent event) {
        Location at = dropAt.get(event.getPlayer().getUniqueId());
        if (at == null || event.getItems().isEmpty()) {
            return;
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (Item drop : event.getItems()) {
            stacks.add(drop.getItemStack());
        }
        event.getItems().clear();
        for (ItemStack stack : stacks) {
            at.getWorld().dropItemNaturally(at.clone(), stack);
        }
    }

    // ---- replanting ------------------------------------------------------------------

    /**
     * Each broken crop is replanted with one of its seeds. Crops a veinmine breaks fire their
     * drops while {@link #breaking} holds the player, before the crop the player broke; only
     * that one spends a use, so a whole veinmined field costs one.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrops(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        BlockState state = event.getBlockState();
        if (!enabled() || !isCrop(state.getType()) || CustomEnchant.REPLANTING.uses(player.getInventory().getItemInMainHand()) <= 0) {
            return;
        }
        Material seed = state.getBlockData().getPlacementMaterial();
        for (Item drop : event.getItems()) {
            ItemStack stack = drop.getItemStack();
            if (stack.getType() != seed) {
                continue;
            }
            if (stack.getAmount() <= 1) {
                event.getItems().remove(drop);
            } else {
                stack.setAmount(stack.getAmount() - 1);
                drop.setItemStack(stack);
            }
            Block block = event.getBlock();
            if (block.getType().isAir()) {
                block.setBlockData(Bukkit.createBlockData(state.getType()));
            }
            if (!breaking.contains(player.getUniqueId())) {
                spendEnchantUses(player, player.getInventory().getItemInMainHand(), CustomEnchant.REPLANTING, 1);
            }
            return;
        }
    }

    // ---- healplate ---------------------------------------------------------------------

    /**
     * Getting hit gives Regeneration by how many worn pieces still have charges, then every
     * one of those pieces spends a charge. The cooldown starts only when it triggers.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !enabled()) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        List<EquipmentSlot> charged = new ArrayList<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack worn = inventory.getItem(slot);
            if (Healplates.isHealplate(worn) && Healplates.charges(worn) > 0) {
                charged.add(slot);
            }
        }
        if (charged.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (healplateReady.getOrDefault(player.getUniqueId(), 0L) > now) {
            return;
        }
        healplateReady.put(player.getUniqueId(), now + Healplates.cooldownSeconds() * 1000L);
        int pieces = charged.size();
        int amplifier = pieces >= 4 ? 2 : pieces >= 3 ? 1 : 0;
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, Healplates.regenSeconds() * 20, amplifier, false, true));
        for (EquipmentSlot slot : charged) {
            ItemStack worn = inventory.getItem(slot);
            int left = Healplates.charges(worn) - 1;
            Healplates.setCharges(worn, left);
            inventory.setItem(slot, worn);
            if (left <= 0) {
                plugin.getMessages().send(player, "sharded.healplate-empty", "item", Text.strip(ShardedItem.of(worn).getName()));
            }
        }
    }

    /** Killed by another player: worn healplate pieces become plain netherite armor. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim) || !enabled()) {
            return;
        }
        PlayerInventory inventory = victim.getInventory();
        boolean stripped = false;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack worn = inventory.getItem(slot);
            if (!Healplates.isHealplate(worn)) {
                continue;
            }
            stripped = true;
            if (!replaceFirst(event.getDrops(), worn) && !replaceFirst(Compat.itemsToKeep(event), worn)) {
                // keepInventory: the worn piece itself stays with the player.
                inventory.setItem(slot, strip(worn));
            }
        }
        if (stripped) {
            victim.getWorld().playSound(victim.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1F, 1F);
        }
    }

    private static boolean replaceFirst(List<ItemStack> items, ItemStack worn) {
        for (int i = 0; i < items.size(); i++) {
            if (worn.isSimilar(items.get(i))) {
                items.set(i, strip(items.get(i)));
                return true;
            }
        }
        return false;
    }

    /**
     * A plain copy of a healplate piece: no sharded tag, label, charges or lore. Enchants, a
     * custom name and durability stay.
     */
    private static ItemStack strip(ItemStack item) {
        ItemStack copy = item.clone();
        Healplates.clear(copy);
        Compat.editMeta(copy, meta -> {
            meta.getPersistentDataContainer().remove(ShardedItem.KEY);
            Compat.itemName(meta, null);
            meta.setLore(null);
        });
        return copy;
    }
}