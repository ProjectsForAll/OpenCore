package gg.drak.opendonut.bootstrap;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Injects the companion {@code *-libs.jar} into the plugin classloader during {@code onLoad}.
 */
public final class LibLoader {
   private LibLoader() {
   }

   public static void inject(JavaPlugin plugin, File pluginJar) {
      if (pluginJar == null || !pluginJar.isFile()) {
         return;
      }

      File libsJar = resolveLibsJar(pluginJar);
      if (!libsJar.isFile()) {
         plugin.getLogger().warning("[LibLoader] Missing libs jar: " + libsJar.getPath());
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

   private static File resolveLibsJar(File pluginJar) {
      String pluginName = pluginJar.getName();
      if (pluginName.endsWith(".jar")) {
         File versioned = new File(pluginJar.getParentFile(), pluginName.substring(0, pluginName.length() - 4) + "-libs.jar");
         if (versioned.isFile()) {
            return versioned;
         }
      }

      File sibling = new File(pluginJar.getParentFile(), "OpenDonut-Libs.jar");
      if (sibling.isFile()) {
         return sibling;
      }

      File nested = new File(pluginJar.getParentFile(), "OpenDonut/libs/OpenDonut-Libs.jar");
      if (nested.isFile()) {
         return nested;
      }

      if (pluginName.endsWith(".jar")) {
         return new File(pluginJar.getParentFile(), pluginName.substring(0, pluginName.length() - 4) + "-libs.jar");
      }

      return new File(pluginJar.getParentFile(), "OpenDonut-Libs.jar");
   }
}
