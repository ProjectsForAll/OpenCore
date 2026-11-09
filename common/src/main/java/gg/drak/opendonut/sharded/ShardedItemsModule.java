package gg.drak.opendonut.sharded;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.items.CustomItems;
import gg.drak.opendonut.util.Text;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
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
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

/**
 * Sharded items ({@link ShardedItem}): the veinmining and replanting books (dragged onto a
 * tool in the inventory to apply), the 3x3 bore pickaxe and shovel, and healplate armor.
 *
 * <p>Extra blocks are broken with {@link Player#breakBlock}, which fires a normal break
 * event for each, so protection plugins, crates, fortune, silk touch and durability all
 * apply. Those nested breaks are marked so they never start another vein or bore.
 */
public final class ShardedItemsModule implements Module, Listener {
    private static final List<EquipmentSlot> ARMOR_SLOTS =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private final OpenDonut plugin = OpenDonut.getInstance();
    /** Players whose extra blocks are being broken right now. */
    private final Set<UUID> breaking = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> healplateReady = new ConcurrentHashMap<>();

    @Override
    public void enable() {
        plugin.registerListener(this);
        plugin.registerListener(new ItemUpdater());
        new CustomEnchantCommand();
        new HealplateCommand();
        registerItems();
        dropStaleBoreSetting();
    }

    /**
     * config.yml files from earlier 3.0 builds hold {@code bore.max-uses} at its old 1000
     * default; the setting is {@code bore.uses}, so the stale key is removed rather than left
     * looking like it does something.
     */
    private void dropStaleBoreSetting() {
        if (plugin.getConf().yaml().contains("bore.max-uses", true)) {
            plugin.getConf().yaml().set("bore.max-uses", null);
            plugin.getConf().save();
        }
    }

    /**
     * Puts every sharded item in BOU's item factory as {@code opendonut:<id>}, and each level
     * of a multi-level enchant book as {@code opendonut:<book id>_<level>}.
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

    // ---- veinmining and bore ------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (breaking.contains(player.getUniqueId()) || !enabled()) {
            return;
        }
        ItemStack tool = player.getInventory().getItemInMainHand();
        ShardedItem sharded = ShardedItem.of(tool);
        if (sharded == ShardedItem.BORE_PICKAXE) {
            bore(player, event.getBlock(), tool, Tag.MINEABLE_PICKAXE);
            spendBoreUse(player, sharded);
        } else if (sharded == ShardedItem.BORE_SHOVEL) {
            bore(player, event.getBlock(), tool, Tag.MINEABLE_SHOVEL);
            spendBoreUse(player, sharded);
        }
        if (CustomEnchant.VEINMINING.uses(player.getInventory().getItemInMainHand()) > 0) {
            veinmine(player, event.getBlock());
        }
    }

    /** One use per bore break; at 0 the tool in hand becomes a plain netherite tool. */
    private void spendBoreUse(Player player, ShardedItem sharded) {
        ItemStack after = player.getInventory().getItemInMainHand();
        if (ShardedItem.of(after) != sharded) {
            return;
        }
        int left = Bores.uses(after) - 1;
        if (left > 0) {
            Bores.setUses(after, left);
            player.getInventory().setItemInMainHand(after);
            return;
        }
        player.getInventory().setItemInMainHand(strip(after));
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1F, 1F);
        plugin.getMessages().send(player, "sharded.bore-worn", "item", Text.strip(sharded.getName()), "uses", Bores.maxUses());
    }

    /**
     * Breaks the 3x3 around {@code origin} facing the player. Only blocks in
     * {@code mineable} are taken: {@code isPreferredTool} alone also accepts anything that
     * needs no tool, such as chests, beds and torches.
     */
    private void bore(Player player, Block origin, ItemStack tool, Tag<Material> mineable) {
        BlockFace face = facing(player, origin);
        List<Block> targets = new ArrayList<>();
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) {
                    continue;
                }
                Block block = switch (face) {
                    case UP, DOWN -> origin.getRelative(a, 0, b);
                    case EAST, WEST -> origin.getRelative(0, a, b);
                    default -> origin.getRelative(a, b, 0);
                };
                Material type = block.getType();
                if (mineable.isTagged(type) && type.getHardness() >= 0 && block.isPreferredTool(tool)) {
                    targets.add(block);
                }
            }
        }
        origin.getWorld().playSound(origin.getLocation().clone().add(0.5, 0.5, 0.5), Sound.ENTITY_GENERIC_EXPLODE, 0.6F, 1F);
        breakAll(player, targets, tool.getType());
    }

    /** The face of {@code block} the player is looking at, or the nearest face to their view. */
    private static BlockFace facing(Player player, Block block) {
        RayTraceResult hit = player.rayTraceBlocks(8);
        if (hit != null && block.equals(hit.getHitBlock()) && hit.getHitBlockFace() != null) {
            return hit.getHitBlockFace();
        }
        float pitch = player.getLocation().getPitch();
        if (pitch > 45) {
            return BlockFace.UP;
        }
        if (pitch < -45) {
            return BlockFace.DOWN;
        }
        return player.getFacing().getOppositeFace();
    }

    private void veinmine(Player player, Block origin) {
        ItemStack tool = player.getInventory().getItemInMainHand();
        // One use per extra block, so the last use still breaks a two-block vein.
        int uses = CustomEnchant.VEINMINING.uses(tool);
        int cap = Math.min(veinCap(tool.getType(), origin), uses + 1);
        if (cap <= 1) {
            return;
        }
        Material type = origin.getType();
        List<Block> vein = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        Deque<Block> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        while (!queue.isEmpty() && vein.size() < cap - 1) {
            Block current = queue.poll();
            for (int dx = -1; dx <= 1 && vein.size() < cap - 1; dx++) {
                for (int dy = -1; dy <= 1 && vein.size() < cap - 1; dy++) {
                    for (int dz = -1; dz <= 1 && vein.size() < cap - 1; dz++) {
                        Block next = current.getRelative(dx, dy, dz);
                        if (seen.add(next) && next.getType() == type && (!isCrop(type) || isMature(next.getBlockData()))) {
                            vein.add(next);
                            queue.add(next);
                        }
                    }
                }
            }
        }
        if (vein.isEmpty()) {
            return;
        }
        int broken = breakAll(player, vein, tool.getType());
        ItemStack after = player.getInventory().getItemInMainHand();
        if (broken == 0 || after.getType() != tool.getType()) {
            return;
        }
        spendEnchantUses(player, after, CustomEnchant.VEINMINING, broken);
    }

    /** Spends uses of {@code enchant} on the tool in hand, telling the player when it wears off. */
    private void spendEnchantUses(Player player, ItemStack tool, CustomEnchant enchant, int used) {
        int level = enchant.level(tool);
        if (level <= 0) {
            return;
        }
        if (enchant.use(tool, used) <= 0) {
            plugin.getMessages().send(player, "sharded.enchant-worn", "enchant", enchant.label(level),
                    "uses", level * ToolEnchants.USES_PER_LEVEL);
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

    /** Breaks each block as the player until the tool in hand breaks or changes; returns how many broke. */
    private int breakAll(Player player, List<Block> blocks, Material toolType) {
        int broken = 0;
        breaking.add(player.getUniqueId());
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
        }
        return broken;
    }

    // ---- replanting ------------------------------------------------------------------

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
            spendEnchantUses(player, player.getInventory().getItemInMainHand(), CustomEnchant.REPLANTING, 1);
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
     * A plain copy of a healplate or bore tool: no sharded tag, label, charges or uses, and
     * none of its own lore. Enchants, custom enchants, a custom name and durability stay.
     */
    static ItemStack strip(ItemStack item) {
        ShardedItem sharded = ShardedItem.of(item);
        ItemStack copy = item.clone();
        if (sharded == null) {
            return copy;
        }
        if (sharded.isBore()) {
            Bores.clear(copy, sharded);
        } else if (sharded.isHealplate()) {
            Healplates.clear(copy);
        }
        Compat.editMeta(copy, meta -> {
            meta.getPersistentDataContainer().remove(ShardedItem.KEY);
            Compat.itemName(meta, null);
            if (sharded.isHealplate()) {
                meta.setLore(null);
            }
        });
        return copy;
    }
}