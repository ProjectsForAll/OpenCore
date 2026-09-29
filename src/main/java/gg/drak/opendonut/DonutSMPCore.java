package gg.drak.opendonut;

import gg.drak.opendonut.config.ConfigFiles;
import gg.drak.opendonut.config.CoreConfig;
import gg.drak.opendonut.config.Messages;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.credits.CreditsModule;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.economy.EconomyModule;
import gg.drak.opendonut.shards.ShardsModule;
import gg.drak.opendonut.tags.TagModule;
import gg.drak.opendonut.settings.PlayerSettings;
import gg.drak.opendonut.teleport.TeleportService;
import gg.drak.opendonut.util.ChatPrompt;
import host.plas.bou.BetterPlugin;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * OpenDonut: the DonutSMP-style survival core.
 *
 * <p>Core services (config, messages, database, player data lifecycle, teleports) are
 * created first; every feature is a {@link Module} enabled in order after them.
 */
public final class DonutSMPCore extends BetterPlugin {
    private static DonutSMPCore instance;

    private CoreConfig conf;
    private Messages messages;
    private ConfigFiles files;
    private Database database;
    private PlayerLifecycle lifecycle;
    private TeleportService teleports;
    private final List<Module> modules = new ArrayList<>();

    private PlayerSettings playerSettings;
    private EconomyModule economy;
    private ShardsModule shards;
    private TagModule tags;
    private CreditsModule credits;

    public static DonutSMPCore getInstance() {
        return instance;
    }

    @Override
    public void onBaseLoad() {
        instance = this;
    }

    @Override
    public void onBaseEnabled() {
        instance = this;
        conf = new CoreConfig(this);
        messages = new Messages(this);
        files = new ConfigFiles(this);
        database = new Database(this, conf.section("database"));
        if (!database.isUsable()) {
            getLogger().severe("The database is not reachable. Check the database section of config.yml; "
                    + "OpenDonut features will fail until it is fixed.");
        }
        lifecycle = new PlayerLifecycle(getLogger(), database);
        teleports = new TeleportService(this);
        registerListener(lifecycle);
        registerListener(teleports);
        registerListener(new ChatPrompt());

        playerSettings = add(new PlayerSettings(this));
        economy = add(new EconomyModule(this));
        shards = add(new ShardsModule(this));
        tags = add(new TagModule(this));
        credits = add(new CreditsModule(this, tags));

        for (Module module : modules) {
            try {
                module.enable();
            } catch (Throwable throwable) {
                getLogger().log(Level.SEVERE, "Failed to enable " + module.getClass().getSimpleName(), throwable);
            }
        }
        lifecycle.loadOnline();
        getLogger().info("OpenDonut " + getPluginMeta().getVersion() + " enabled with " + modules.size() + " modules.");
    }

    @Override
    public void onBaseDisable() {
        if (lifecycle != null) {
            lifecycle.unloadOnline();
        }
        for (int i = modules.size() - 1; i >= 0; i--) {
            try {
                modules.get(i).disable();
            } catch (Throwable throwable) {
                getLogger().log(Level.SEVERE, "Failed to disable " + modules.get(i).getClass().getSimpleName(), throwable);
            }
        }
        modules.clear();
        if (database != null) {
            database.shutdown();
        }
        instance = null;
    }

    /** Re-reads every config file and lets each module pick up its changes. */
    public void reloadAll() {
        conf.reload();
        messages.reload();
        files.reload();
        for (Module module : modules) {
            try {
                module.reload();
            } catch (Throwable throwable) {
                getLogger().log(Level.SEVERE, "Failed to reload " + module.getClass().getSimpleName(), throwable);
            }
        }
    }

    private <M extends Module> M add(M module) {
        modules.add(module);
        return module;
    }

    public CoreConfig conf() {
        return conf;
    }

    public Messages messages() {
        return messages;
    }

    public ConfigFiles files() {
        return files;
    }

    public Database database() {
        return database;
    }

    public PlayerLifecycle lifecycle() {
        return lifecycle;
    }

    public TeleportService teleports() {
        return teleports;
    }

    public PlayerSettings playerSettings() {
        return playerSettings;
    }

    public EconomyModule economy() {
        return economy;
    }

    public ShardsModule shards() {
        return shards;
    }

    public TagModule tags() {
        return tags;
    }

    public CreditsModule credits() {
        return credits;
    }
}
