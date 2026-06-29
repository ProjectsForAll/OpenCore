package gg.drak.opendonut.bootstrap;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Injects the companion libs jar into the plugin classloader during {@code onLoad}.
 * <p>
 * The libs jar must live under {@code plugins/OpenDonut/lib/} so Paper/Leaf does not
 * attempt to load it as a separate plugin from the {@code plugins/} root.
 */
public final class LibLoader {
   private static final String LIBS_FILE_NAME = "OpenDonut-Libs.jar";

   private LibLoader() {
   }

   public static void inject(JavaPlugin plugin) {
      File libsJar = resolveLibsJar(plugin);
      if (!libsJar.isFile()) {
         plugin.getLogger().warning(
            "[LibLoader] Missing libs jar at " + libsJar.getPath()
               + " — place " + LIBS_FILE_NAME + " in plugins/OpenDonut/lib/"
         );
         return;
      }

      try {
         ClassLoader loader = plugin.getClass().getClassLoader();
         Method addUrl = URLClassLoader.class.getDeclaredMethod("addURL", URL.class);
         addUrl.setAccessible(true);
         URL libsUrl = libsJar.toURI().toURL();
         addUrl.invoke(loader, libsUrl);
         plugin.getLogger().info("[LibLoader] Loaded " + libsJar.getName());
      } catch (ReflectiveOperationException | java.net.MalformedURLException exception) {
         plugin.getLogger().log(Level.SEVERE, "[LibLoader] Failed to inject libs jar", exception);
      }
   }

   private static File resolveLibsJar(JavaPlugin plugin) {
      File libDir = new File(plugin.getDataFolder(), "lib");
      File primary = new File(libDir, LIBS_FILE_NAME);
      if (primary.isFile()) {
         return primary;
      }

      String version = plugin.getDescription().getVersion();
      if (version != null && !version.isBlank()) {
         File versioned = new File(libDir, "OpenDonut-" + version + "-libs.jar");
         if (versioned.isFile()) {
            return versioned;
         }
      }

      return primary;
   }
}
