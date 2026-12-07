package gg.drak.opencore.admin;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * {@code /donutguis (list|reload|reset <all|<gui-id>>)}: re-reads menu layouts from disk,
 * or puts them back to the copies bundled in the jar.
 *
 * <p>Menu files never have new keys merged into them (a removed item has to stay removed),
 * so a server keeps an old layout until it's reset. A GUI id is the file's path under
 * {@code guis/} without {@code .yml}, such as {@code statsgui} or {@code tpa/tpagui}. The
 * replaced file is copied into {@code gui-backups/<time>/} first, and the reset layout
 * applies the next time the menu opens. {@code reload} picks up hand edits the same way:
 * menus read their layout when they open, so open menus keep the old one until reopened.
 */
final class GuiFilesCommand extends OcCommand {
    private static final String PERMISSION = "opencore.commands.donutguis.default";
    private static final String FOLDER = "guis/";

    GuiFilesCommand() {
        super("donutguis");
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (!permitted(ctx, PERMISSION)) {
            return;
        }
        String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (action.equals("list")) {
            msg(ctx, "guis.list", "guis", String.join(", ", bundled()));
            return;
        }
        if (action.equals("reload")) {
            msg(ctx, "guis.reloaded", "count", plugin.getFiles().reload(FOLDER));
            return;
        }
        if (!action.equals("reset") || argCount(ctx) < 2) {
            msg(ctx, "guis.usage");
            return;
        }
        String target = arg(ctx, 1).toLowerCase(Locale.ROOT);
        List<String> ids = target.equals("all") ? bundled() : List.of(target);
        if (!bundled().containsAll(ids)) {
            msg(ctx, "guis.unknown", "gui", target);
            return;
        }
        File backup = new File(plugin.getDataFolder(), "gui-backups/" + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()));
        List<String> reset = new ArrayList<>();
        for (String id : ids) {
            try {
                reset(id, backup);
                reset.add(id);
            } catch (IOException exception) {
                plugin.logSevere("Could not reset " + FOLDER + id + ".yml", exception);
                msg(ctx, "guis.failed", "gui", id);
            }
        }
        if (!reset.isEmpty()) {
            msg(ctx, "guis.reset", "guis", String.join(", ", reset), "count", reset.size(),
                    "backup", plugin.getDataFolder().toPath().relativize(backup.toPath()).toString().replace('\\', '/'));
        }
    }

    private void reset(String id, File backup) throws IOException {
        String resource = FOLDER + id + ".yml";
        File current = new File(plugin.getDataFolder(), resource);
        if (current.isFile()) {
            Path copy = backup.toPath().resolve(resource);
            Files.createDirectories(copy.getParent());
            Files.copy(current.toPath(), copy, StandardCopyOption.REPLACE_EXISTING);
        }
        plugin.saveResource(resource, true);
        plugin.getFiles().file(resource).reload();
    }

    /** Every GUI id bundled in the jar, sorted. */
    private List<String> bundled() {
        List<String> ids = new ArrayList<>();
        try (JarFile jar = new JarFile(new File(plugin.getClass().getProtectionDomain().getCodeSource().getLocation().toURI()))) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (name.startsWith(FOLDER) && name.endsWith(".yml")) {
                    ids.add(name.substring(FOLDER.length(), name.length() - ".yml".length()));
                }
            }
        } catch (IOException | URISyntaxException | SecurityException exception) {
            plugin.logWarning("Could not list the menu layouts bundled in the jar: " + exception.getMessage());
        }
        Collections.sort(ids);
        return ids;
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (!PermissionHelper.has(ctx.getCommandSender(), PERMISSION)) {
            return List.of();
        }
        if (argCount(ctx) == 1) {
            return filter(List.of("list", "reload", "reset"), arg(ctx, 0));
        }
        if (argCount(ctx) == 2 && arg(ctx, 0).equalsIgnoreCase("reset")) {
            List<String> options = new ArrayList<>(bundled());
            options.add(0, "all");
            return filter(options, arg(ctx, 1));
        }
        return List.of();
    }
}
