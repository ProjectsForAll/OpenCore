package gg.drak.opencore.staff;

import host.plas.bou.commands.CommandContext;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.experimental.UtilityClass;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

/**
 * The self-or-other staff toggles and restores: {@code /heal}, {@code /feed},
 * {@code /extinguish}, {@code /air}, {@code /fly}, {@code /flyspeed}, {@code /god},
 * {@code /notarget} and the game mode shortcuts. Each works on offline players by queueing the change.
 */
@UtilityClass
class PlayerStateCommands {
    /**
     * Flips an offline player's god, fly or no-target state by queueing the opposite of what
     * they would join with, then reports the result back on the main thread.
     */
    private static void toggleOffline(StaffCommand command, CommandContext ctx, StaffCommand.Target target,
                                      StaffModule.Pending action, String key) {
        UUID uuid = target.offline().getUniqueId();
        command.staff.offlineFlag(uuid, action).thenAccept(current -> TaskManager.runTask(() -> {
            boolean enable = !current;
            command.staff.queue(uuid, action, String.valueOf(enable));
            command.report(ctx, target, key + (enable ? "-enabled" : "-disabled"));
        }));
    }

    /** {@code /heal|/feed|/extinguish|/air (player)} */
    static final class Restore extends StaffCommand {
        private final StaffModule.Pending action;
        private final String key;

        Restore(String name, StaffModule.Pending action) {
            super(name);
            this.action = action;
            this.key = name;
        }

        @Override
        protected void execute(CommandContext ctx) {
            Target target = target(ctx, 0, true);
            if (target == null) {
                return;
            }
            if (target.online() != null) {
                staff.apply(target.online(), action, null);
            } else {
                staff.queue(target.offline().getUniqueId(), action, null);
            }
            report(ctx, target, key);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return playerCompletion(ctx, 0);
        }
    }

    /**
     * {@code /fly ((true|false)|<player> (true|false))}. With no value it toggles from the
     * target's live {@code allowFlight} flag; see the /fly contract in {@link StaffModule}
     * and "/fly" in AGENTS.md.
     */
    static final class Fly extends StaffCommand {
        private static final List<String> VALUES = List.of("true", "false");

        Fly() {
            super("fly");
        }

        /** {@code true} / {@code false}, or null for anything else. */
        private static Boolean value(String arg) {
            return switch (arg.toLowerCase(Locale.ROOT)) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                default -> null;
            };
        }

        @Override
        protected void execute(CommandContext ctx) {
            Boolean value = argCount(ctx) >= 1 ? value(arg(ctx, 0)) : null;
            Target target;
            if (value != null) {
                target = target(ctx, 1, true);
            } else {
                target = target(ctx, 0, true);
                if (target != null && argCount(ctx) >= 2) {
                    value = value(arg(ctx, 1));
                    if (value == null) {
                        msg(ctx, "staff.fly-usage");
                        return;
                    }
                }
            }
            if (target == null) {
                return;
            }
            if (target.online() == null) {
                if (value == null) {
                    toggleOffline(this, ctx, target, StaffModule.Pending.FLY, "fly");
                } else {
                    staff.queue(target.offline().getUniqueId(), StaffModule.Pending.FLY, String.valueOf(value));
                    report(ctx, target, value ? "fly-enabled" : "fly-disabled");
                }
                return;
            }
            Player player = target.online();
            boolean wanted = value == null ? !StaffModule.hasFlying(player) : value;
            String who = target.isSelf(ctx.getCommandSender()) ? "-self" : "-other";
            switch (staff.setFlying(player, wanted)) {
                case ENABLED -> report(ctx, target, "fly-enabled");
                case DISABLED -> report(ctx, target, "fly-disabled");
                case ALREADY_SET -> msg(ctx, "staff.fly-already-" + (wanted ? "enabled" : "disabled") + who,
                        "player", target.name());
                case GAME_MODE -> msg(ctx, "staff.fly-game-mode" + who, "player", target.name());
                case IN_DUNGEON -> msg(ctx, "staff.fly-in-dungeon" + who, "player", target.name());
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                List<String> options = new ArrayList<>(filter(VALUES, arg(ctx, 0)));
                options.addAll(playerCompletion(ctx, 0));
                return options;
            }
            if (argCount(ctx) == 2 && value(arg(ctx, 0)) == null) {
                return filter(VALUES, arg(ctx, 1));
            }
            return List.of();
        }
    }

    /** {@code /flyspeed <1-10> (player)} */
    static final class FlySpeed extends StaffCommand {
        FlySpeed() {
            super("flyspeed");
        }

        @Override
        protected void execute(CommandContext ctx) {
            int speed = ctx.getIntArg(0).orElse(-1);
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.flyspeed-usage");
                return;
            }
            if (speed < 1 || speed > 10) {
                msg(ctx, "staff.flyspeed-range");
                return;
            }
            Target target = target(ctx, 1, true);
            if (target == null) {
                return;
            }
            String value = String.valueOf(speed / 10.0F);
            if (target.online() != null) {
                staff.apply(target.online(), StaffModule.Pending.FLYSPEED, value);
            } else {
                staff.queue(target.offline().getUniqueId(), StaffModule.Pending.FLYSPEED, value);
            }
            report(ctx, target, "flyspeed", "speed", speed);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                return filter(List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"), arg(ctx, 0));
            }
            return playerCompletion(ctx, 1);
        }
    }

    /** {@code /god (player)} */
    static final class God extends StaffCommand {
        God() {
            super("god");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Target target = target(ctx, 0, true);
            if (target == null) {
                return;
            }
            if (target.online() == null) {
                toggleOffline(this, ctx, target, StaffModule.Pending.GOD, "god");
                return;
            }
            boolean enable = !staff.isGod(target.online().getUniqueId());
            staff.setGod(target.online().getUniqueId(), enable);
            report(ctx, target, enable ? "god-enabled" : "god-disabled");
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return playerCompletion(ctx, 0);
        }
    }

    /** {@code /notarget (target)}: whether mobs may target the player. */
    static final class NoTarget extends StaffCommand {
        NoTarget() {
            super("notarget");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Target target = target(ctx, 0, true);
            if (target == null) {
                return;
            }
            if (target.online() == null) {
                toggleOffline(this, ctx, target, StaffModule.Pending.NOTARGET, "notarget");
                return;
            }
            boolean enable = !staff.isNoTarget(target.online().getUniqueId());
            staff.setNoTarget(target.online().getUniqueId(), enable);
            report(ctx, target, enable ? "notarget-enabled" : "notarget-disabled");
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return playerCompletion(ctx, 0);
        }
    }

    /** {@code /gmc|/gms|/gma|/gmsp (player)} */
    static final class Gamemode extends StaffCommand {
        private final GameMode mode;

        Gamemode(String name, GameMode mode) {
            super(name);
            this.mode = mode;
        }

        @Override
        protected void execute(CommandContext ctx) {
            Target target = target(ctx, 0, true);
            if (target == null) {
                return;
            }
            if (target.online() != null) {
                target.online().setGameMode(mode);
            } else {
                staff.queue(target.offline().getUniqueId(), StaffModule.Pending.GAMEMODE, mode.name());
            }
            report(ctx, target, "gamemode", "mode", mode.name().toLowerCase(Locale.ROOT));
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return playerCompletion(ctx, 0);
        }
    }
}
