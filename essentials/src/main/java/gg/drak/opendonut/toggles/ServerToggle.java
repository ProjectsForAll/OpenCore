package gg.drak.opendonut.toggles;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.util.Durations;
import lombok.Getter;

/**
 * A server-wide on/off switch that blocks something while on, either until turned off or
 * for a set time. State lives in the {@code server_toggles} table; a timed toggle switches
 * itself off the first time it is read after it runs out.
 */
public final class ServerToggle {
    private final OpenDonut plugin = OpenDonut.getInstance();
    @Getter
    private final String id;
    private final String table;
    private volatile boolean enabled;
    /** When a timed toggle runs out, or 0 for a toggle with no end. */
    private volatile long expiresAt;

    ServerToggle(String id, String table) {
        this.id = id;
        this.table = table;
    }

    void load() {
        plugin.getDatabase().queryOne("SELECT enabled, expires_at FROM " + table + " WHERE toggle_id = ?", row -> {
            enabled = row.getInt(1) != 0;
            expiresAt = row.getLong(2);
            return null;
        }, id);
    }

    public boolean isEnabled() {
        if (enabled && expiresAt > 0 && System.currentTimeMillis() >= expiresAt) {
            enabled = false;
            expiresAt = 0;
            save();
            plugin.logInfo("The temporary " + id + " ran out; it is off again.");
        }
        return enabled;
    }

    public void set(boolean on) {
        enabled = on;
        expiresAt = 0;
        save();
    }

    public void enableFor(long millis) {
        enabled = true;
        expiresAt = System.currentTimeMillis() + millis;
        save();
    }

    /** Milliseconds left on a timed toggle, or 0 when it is off or has no end. */
    public long remainingMillis() {
        return isEnabled() && expiresAt > 0 ? Math.max(0, expiresAt - System.currentTimeMillis()) : 0;
    }

    /** {@code on} or {@code off}, for placeholders. */
    public String statusLabel() {
        return isEnabled() ? "on" : "off";
    }

    /** {@code off}, {@code on}, or {@code on (<time> left)}. */
    public String describe() {
        long left = remainingMillis();
        if (!isEnabled()) {
            return "off";
        }
        return left > 0 ? "on (" + Durations.format(Math.max(1000, left)) + " left)" : "on";
    }

    private void save() {
        boolean on = enabled;
        long until = expiresAt;
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(table, new String[]{"toggle_id"}, new String[]{"enabled", "expires_at"}),
                id, on ? 1 : 0, until));
    }
}
