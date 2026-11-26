package gg.drak.opendonut.gameplay;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.settings.Setting;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Small gameplay rules driven by {@code /settings} and feature toggles: hiding other
 * players, stopping monster spawns near a player, the chainmail kit on respawn, and
 * bats dropping phantom membranes.
 */
public final class GameplayModule implements Module, Listener {
    private final OpenDonut plugin = OpenDonut.getInstance();

    @Override
    public void enable() {
        plugin.registerListener(this);
        plugin.getPlayerSettings().onChange((player, setting) -> {
            if (setting == Setting.PLAYER_VISIBILITY) {
                applyVisibility(player);
            }
        });
    }

    // ---- player visibility -------------------------------------------------------------

    private void applyVisibility(Player viewer) {
        boolean show = plugin.getPlayerSettings().is(viewer, Setting.PLAYER_VISIBILITY);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(viewer)) {
                continue;
            }
            if (show) {
                viewer.showPlayer((JavaPlugin) plugin, other);
            } else {
                viewer.hidePlayer((JavaPlugin) plugin, other);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player joined = event.getPlayer();
        applyVisibility(joined);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(joined) && !plugin.getPlayerSettings().is(viewer, Setting.PLAYER_VISIBILITY)) {
                viewer.hidePlayer((JavaPlugin) plugin, joined);
            }
        }
    }

    // ---- mob spawns --------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL
                || !(event.getEntity() instanceof org.bukkit.entity.Monster)) {
            return;
        }
        Location location = event.getLocation();
        double radius = plugin.getConf().decimal("mob-spawn-filter.radius", 64);
        double radiusSquared = radius * radius;
        for (Player player : location.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(location) <= radiusSquared
                    && plugin.getPlayerSettings().is(player, Setting.DISABLE_MOB_SPAWNS)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    // ---- respawn kit -------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getConf().feature("respawn-kit") || !plugin.getPlayerSettings().is(player, Setting.CHAINMAIL_ON_RESPAWN)
                || Integrations.inDungeon(player)) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        if (isEmpty(inventory.getHelmet())) {
            inventory.setHelmet(new ItemStack(Material.CHAINMAIL_HELMET));
        }
        if (isEmpty(inventory.getChestplate())) {
            inventory.setChestplate(new ItemStack(Material.CHAINMAIL_CHESTPLATE));
        }
        if (isEmpty(inventory.getLeggings())) {
            inventory.setLeggings(new ItemStack(Material.CHAINMAIL_LEGGINGS));
        }
        if (isEmpty(inventory.getBoots())) {
            inventory.setBoots(new ItemStack(Material.CHAINMAIL_BOOTS));
        }
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || Compat.isEmpty(item);
    }

    // ---- bat membranes -----------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onBatDeath(EntityDeathEvent event) {
        if (event.getEntityType() != EntityType.BAT
                || !plugin.getConf().bool("features.bat-phantom-membrane-drops", false)
                || event.getEntity().getKiller() == null) {
            return;
        }
        ItemStack weapon = event.getEntity().getKiller().getInventory().getItemInMainHand();
        int looting = weapon.getEnchantmentLevel(Compat.enchantment("looting"));
        int amount = 1 + (looting > 0 ? ThreadLocalRandom.current().nextInt(looting + 1) : 0);
        event.getDrops().add(new ItemStack(Material.PHANTOM_MEMBRANE, amount));
    }
}
