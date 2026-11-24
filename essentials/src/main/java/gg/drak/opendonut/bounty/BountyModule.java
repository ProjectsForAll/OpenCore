package gg.drak.opendonut.bounty;

import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.placeholders.PlayerValues;
import gg.drak.opendonut.util.Numbers;
import org.bukkit.Material;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.settings.Setting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Money bounties. Placing one takes the money from the placer at once and adds it to the
 * target's pot, so bounties from several players stack. The player who kills the target
 * collects the whole pot; dying to yourself or to a teammate leaves it in place. Pots are
 * kept for offline targets and held in memory for every player, as there are few of them.
 */
public final class BountyModule implements Module, Listener {
    public static final String ADMIN = "donutsmpcore.bounty.admin";

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Map<UUID, Bounty> bounties = new ConcurrentHashMap<>();
    private String table;

    public record Bounty(UUID target, String name, double amount) {
    }

    public enum PlaceResult { PLACED, SELF, NO_ECONOMY, INSUFFICIENT }

    @Override
    public void enable() {
        table = plugin.getDatabase().table("bounties");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table + " (target_uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "target_name VARCHAR(16), amount DOUBLE NOT NULL DEFAULT 0, updated_at BIGINT NOT NULL DEFAULT 0)");
        load();
        plugin.registerListener(this);
        new BountyCommand();
        plugin.getValues().addResolver(() -> List.of("bounty", "bounty_raw"), (player, key) -> switch (key) {
            case "bounty" -> player == null ? "0" : Numbers.compact(amount(player.getUniqueId()));
            case "bounty_raw" -> player == null ? "0" : PlayerValues.raw(amount(player.getUniqueId()));
            default -> null;
        });
        plugin.getStaff().addWipePart(Material.GOLD_INGOT, "bounty", player -> wipe(player.getUniqueId()));
    }

    @Override
    public void reloadStoredData() {
        load();
    }

    private void load() {
        bounties.clear();
        plugin.getDatabase().query("SELECT target_uuid, target_name, amount FROM " + table + " WHERE amount > 0", row -> {
            UUID uuid = UUID.fromString(row.getString(1));
            return bounties.put(uuid, new Bounty(uuid, row.getString(2), row.getDouble(3)));
        });
    }

    public double amount(UUID target) {
        Bounty bounty = bounties.get(target);
        return bounty == null ? 0 : bounty.amount();
    }

    /** Every open bounty, largest first. */
    public List<Bounty> top() {
        List<Bounty> out = new ArrayList<>(bounties.values());
        out.sort(Comparator.comparingDouble(Bounty::amount).reversed());
        return out;
    }

    /** Takes {@code amount} from {@code placer} and adds it to {@code target}'s pot. */
    public PlaceResult place(Player placer, OfflinePlayer target, double amount) {
        if (placer.getUniqueId().equals(target.getUniqueId())) {
            return PlaceResult.SELF;
        }
        if (!plugin.getEconomy().available()) {
            return PlaceResult.NO_ECONOMY;
        }
        if (!plugin.getEconomy().withdraw(placer, amount)) {
            return PlaceResult.INSUFFICIENT;
        }
        String name = target.getName() == null ? target.getUniqueId().toString().substring(0, 8) : target.getName();
        Bounty total = bounties.merge(target.getUniqueId(), new Bounty(target.getUniqueId(), name, amount),
                (old, added) -> new Bounty(old.target(), added.name(), old.amount() + added.amount()));
        save(total);
        broadcast("bounty.placed-broadcast", "player", placer.getName(), "target", name,
                "amount", plugin.getEconomy().format(amount), "total", plugin.getEconomy().format(total.amount()));
        return PlaceResult.PLACED;
    }

    /** Removes a pot without paying anyone; the money is not returned. */
    public Bounty remove(UUID target) {
        Bounty removed = bounties.remove(target);
        if (removed != null) {
            plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE target_uuid = ?", target));
        }
        return removed;
    }

    /** Clears a player's pot (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        remove(uuid);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        // A duel would otherwise let a friend claim the bounty on demand.
        if (killer == null || killer.equals(victim) || !plugin.getConf().feature("bounty") || Integrations.inDuelMatch(victim)) {
            return;
        }
        if (plugin.getTeams() != null && plugin.getTeams().sameTeam(killer.getUniqueId(), victim.getUniqueId())) {
            return;
        }
        Bounty bounty = remove(victim.getUniqueId());
        if (bounty == null) {
            return;
        }
        if (!plugin.getEconomy().deposit(killer, bounty.amount())) {
            // The pot goes back on the target rather than vanishing when the payout fails.
            bounties.merge(bounty.target(), bounty,
                    (current, restored) -> new Bounty(current.target(), current.name(), current.amount() + restored.amount()));
            save(bounties.get(bounty.target()));
            plugin.logSevere("Could not pay the " + bounty.amount() + " bounty on " + victim.getName() + " to " + killer.getName()
                    + "; it was put back on the target.");
            return;
        }
        String amount = plugin.getEconomy().format(bounty.amount());
        plugin.getMessages().send(killer, "bounty.claimed", "target", victim.getName(), "amount", amount);
        broadcast("bounty.claimed-broadcast", "player", killer.getName(), "target", victim.getName(), "amount", amount);
    }

    private void save(Bounty bounty) {
        if (bounty == null) {
            return;
        }
        long now = System.currentTimeMillis();
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(table, new String[]{"target_uuid"}, new String[]{"target_name", "amount", "updated_at"}),
                bounty.target(), bounty.name(), bounty.amount(), now));
    }

    private void broadcast(String path, Object... placeholders) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (plugin.getPlayerSettings().is(player, Setting.BOUNTY_ALERTS)) {
                plugin.getMessages().send(player, path, placeholders);
            }
        }
    }
}
