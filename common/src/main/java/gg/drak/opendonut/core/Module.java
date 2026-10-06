package gg.drak.opendonut.core;

/**
 * One OpenDonut feature area. Modules are all constructed and enabled once per plugin
 * enable, whether or not their feature toggle is on; commands and listeners check the
 * toggle when they run, so {@code /serversettings} can switch features live.
 */
public interface Module {
    /** Creates tables, registers commands and listeners, and starts tasks. */
    void enable();

    /** Flushes pending data and stops tasks. */
    default void disable() {
    }

    /** Re-reads this module's config files after {@code /opendonut reload}. */
    default void reload() {
    }

    /**
     * Re-reads data this module caches from the database or its data files at enable, for
     * when rows were written behind its back (the 2.x data import runs after enable).
     */
    default void reloadStoredData() {
    }
}
