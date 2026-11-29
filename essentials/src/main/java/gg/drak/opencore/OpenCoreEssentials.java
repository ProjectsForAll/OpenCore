package gg.drak.opencore;

import gg.drak.opencore.bounty.BountyModule;
import gg.drak.opencore.collections.CollectionsConfig;
import gg.drak.opencore.collections.CollectionsModule;
import gg.drak.opencore.community.CommunityGoalsModule;
import gg.drak.opencore.karma.KarmaModule;
import gg.drak.opencore.migration.EssentialsMigration;
import gg.drak.opencore.migration.LegacyMigration;
import gg.drak.opencore.pacifism.PacifismModule;
import gg.drak.opencore.progression.ProgressionModule;
import gg.drak.opencore.slayer.SlayerModule;
import gg.drak.opencore.toggles.ServerTogglesModule;
import lombok.Getter;

/**
 * OpenCore's essentials edition: the shared survival core plus the systems recoded from
 * 2.x — progression and stars, karma, collections, bounties, pacifism, server toggles and
 * community goals — plus slayer (kills per mob).
 *
 * <p>Each of those modules plugs into the shared features (placeholders, chat, {@code /stats},
 * leaderboards, {@code /wipe}) through their registries when it enables.
 */
public final class OpenCoreEssentials extends OpenCore {
    @Getter
    private ProgressionModule progression;
    @Getter
    private KarmaModule karma;
    @Getter
    private CollectionsModule collections;
    @Getter
    private SlayerModule slayer;
    @Getter
    private BountyModule bounties;
    @Getter
    private PacifismModule pacifism;
    @Getter
    private ServerTogglesModule toggles;
    @Getter
    private CommunityGoalsModule communityGoals;

    /** The running plugin as the essentials edition. */
    public static OpenCoreEssentials get() {
        return (OpenCoreEssentials) getInstance();
    }

    @Override
    protected void addEditionModules() {
        progression = add(new ProgressionModule());
        karma = add(new KarmaModule());
        collections = add(new CollectionsModule());
        slayer = add(new SlayerModule());
        bounties = add(new BountyModule());
        pacifism = add(new PacifismModule());
        toggles = add(new ServerTogglesModule());
        communityGoals = add(new CommunityGoalsModule());
    }

    @Override
    protected void moveEditionConfigs() {
        CollectionsConfig.migrate();
    }

    @Override
    protected LegacyMigration legacyMigration() {
        return new EssentialsMigration();
    }
}
