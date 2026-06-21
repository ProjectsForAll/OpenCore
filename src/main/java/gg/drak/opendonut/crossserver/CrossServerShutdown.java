package gg.drak.opendonut.crossserver;

import gg.drak.opendonut.DonutSMPCore;
import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Safely shuts down cross-server skido components without triggering class loading
 * during plugin disable (which can fail with {@link NoClassDefFoundError}).
 */
public final class CrossServerShutdown {
   private static final String[] PRELOAD_CLASSES = {
      "skido.oOo0oOoOK",
      "skido.oOoOo0oOoOK",
      "skido.oOo0oOo0K",
      "skido.oOKoOo0o0K",
      "skido.o0o0o0K",
      "skido.oOoOoOo0oOK",
      "skido.oOKo0K",
      "skido.KoOo0oOK",
      "skido.KKKo0KoOK",
      "skido.oOKKo0K"
   };

   private static final String[][] INVOKE_TARGETS = {
      {"skido.oOoOo0oOoOK", "disconnect"},
      {"skido.oOo0oOo0K", "shutdown"},
      {"skido.oOKoOo0o0K", "clearAllCache"},
      {"skido.oOo0oOoOK", "disconnect"},
      {"skido.o0o0o0K", "disconnect"},
      {"skido.oOoOoOo0oOK", "disconnect"},
      {"skido.oOKo0K", "disconnect"},
      {"skido.KoOo0oOK", "disconnect"},
      {"skido.KKKo0KoOK", "disconnect"},
      {"skido.oOKKo0K", "disconnect"}
   };

   private CrossServerShutdown() {
   }

   public static void preloadClasses(ClassLoader loader) {
      for (String className : PRELOAD_CLASSES) {
         try {
            Class.forName(className, false, loader);
         } catch (Throwable ignored) {
         }
      }
   }

   public static void shutdown(DonutSMPCore plugin) {
      Logger logger = plugin.getLogger();
      ClassLoader loader = plugin.getClass().getClassLoader();

      for (String[] target : INVOKE_TARGETS) {
         invokeIfLoaded(loader, logger, target[0], target[1]);
      }

      try {
         CrossServerPlayerTracker tracker = CrossServerPlayerTracker.getInstance();
         if (tracker != null) {
            tracker.disconnect();
         }
      } catch (Throwable exception) {
         logger.log(Level.WARNING, "[CrossServer] Player tracker shutdown error: " + exception.getMessage());
      }

      try {
         SharedRedisPool.shutdown();
      } catch (Throwable exception) {
         logger.log(Level.WARNING, "[CrossServer] SharedRedisPool shutdown error: " + exception.getMessage());
      }
   }

   private static void invokeIfLoaded(ClassLoader loader, Logger logger, String className, String methodName) {
      try {
         Class<?> loaded = findLoadedClass(loader, className);
         if (loaded == null) {
            return;
         }

         Method getInstance = loaded.getMethod("getInstance");
         Object instance = getInstance.invoke(null);
         if (instance == null) {
            return;
         }

         Method method = loaded.getMethod(methodName);
         method.invoke(instance);
      } catch (Throwable exception) {
         logger.log(
            Level.WARNING,
            "[CrossServer] " + simpleName(className) + " " + methodName + " error: " + exception.getMessage()
         );
      }
   }

   private static Class<?> findLoadedClass(ClassLoader loader, String className) {
      try {
         Method findLoaded = ClassLoader.class.getDeclaredMethod("findLoadedClass", String.class);
         findLoaded.setAccessible(true);
         return (Class<?>) findLoaded.invoke(loader, className);
      } catch (ReflectiveOperationException exception) {
         return null;
      }
   }

   private static String simpleName(String className) {
      int dot = className.lastIndexOf('.');
      return dot >= 0 ? className.substring(dot + 1) : className;
   }
}
