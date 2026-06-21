package gg.drak.opendonut.worth;

import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.inventory.ItemStack;
import skido.KKoOoOKoOK;

/**
 * Paper 26.x exposes multiple CraftItemStack.asBukkitCopy overloads and the bundled
 * worth injector resolves the wrong NMS ItemStack class from the plugin classloader.
 */
public final class WorthReflectionCompat {
   private WorthReflectionCompat() {
   }

   /**
    * Prepares the obfuscated worth packet injector before {@code o0KoOKoOK} is constructed.
    * Runs the legacy initializer once (muted) so reflection fields are populated, patches
    * {@code asBukkitCopy}, then marks the injector initialized so the listener skips the
    * broken init path.
    */
   public static void ensureInitialized(Logger logger) {
      try {
         Class<?> injectorClass = Class.forName("skido.oOo0oOoOoOK");
         if (isInitialized(injectorClass)) {
            return;
         }

         runLegacyInitializeQuietly(injectorClass);
         configureInjectorFields(injectorClass);
         markInitialized(injectorClass);
      } catch (ReflectiveOperationException exception) {
         logger.warning("[Worth] Failed to prepare packet injection: " + exception.getMessage());
      }
   }

   private static boolean isInitialized(Class<?> injectorClass) throws ReflectiveOperationException {
      Field initializedField = injectorClass.getDeclaredField("initialized");
      initializedField.setAccessible(true);
      return initializedField.getBoolean(null);
   }

   private static void runLegacyInitializeQuietly(Class<?> injectorClass) throws ReflectiveOperationException {
      Field loggerField = injectorClass.getDeclaredField("logger");
      loggerField.setAccessible(true);
      Logger originalLogger = (Logger) loggerField.get(null);
      Logger mutedLogger = Logger.getLogger("OpenDonut.WorthInitMute");
      mutedLogger.setUseParentHandlers(false);
      mutedLogger.setLevel(Level.OFF);

      PrintStream originalErr = System.err;
      PrintStream nullErr = new PrintStream(OutputStream.nullOutputStream());
      System.setErr(nullErr);

      try {
         loggerField.set(null, mutedLogger);
         Method initialize = injectorClass.getMethod("initialize");
         initialize.invoke(null);
      } finally {
         loggerField.set(null, originalLogger);
         System.setErr(originalErr);
         nullErr.close();
      }
   }

   private static void configureInjectorFields(Class<?> injectorClass) throws ReflectiveOperationException {
      Class<?> craftItemStackClass = KKoOoOKoOK.getCraftBukkitClass("inventory.CraftItemStack");
      Method asNMSCopyMethod = craftItemStackClass.getMethod("asNMSCopy", ItemStack.class);
      Class<?> nmsItemStackClass = asNMSCopyMethod.getReturnType();
      Method asBukkitCopyMethod = resolveAsBukkitCopy(craftItemStackClass);
      Method nmsItemCopyMethod = nmsItemStackClass.getMethod("copy");

      setStatic(injectorClass, "craftItemStackClass", craftItemStackClass);
      setStatic(injectorClass, "asBukkitCopyMethod", asBukkitCopyMethod);
      setStatic(injectorClass, "asNMSCopyMethod", asNMSCopyMethod);
      setStatic(injectorClass, "nmsItemCopyMethod", nmsItemCopyMethod);
   }

   private static void markInitialized(Class<?> injectorClass) throws ReflectiveOperationException {
      Field initializedField = injectorClass.getDeclaredField("initialized");
      initializedField.setAccessible(true);
      initializedField.setBoolean(null, true);

      Field initFailedField = injectorClass.getDeclaredField("initFailed");
      initFailedField.setAccessible(true);
      initFailedField.setBoolean(null, false);
   }

   private static Method resolveAsBukkitCopy(Class<?> craftItemStackClass) throws ReflectiveOperationException {
      Method fallback = null;
      for (Method method : craftItemStackClass.getMethods()) {
         if (!method.getName().equals("asBukkitCopy") || method.getParameterCount() != 1) {
            continue;
         }
         if (!ItemStack.class.isAssignableFrom(method.getReturnType())) {
            continue;
         }

         Class<?> parameterType = method.getParameterTypes()[0];
         if (parameterType.getName().endsWith("ItemStackTemplate")) {
            continue;
         }

         fallback = method;
         if (parameterType.getName().contains("world.item.ItemStack")) {
            return method;
         }
      }

      if (fallback != null) {
         return fallback;
      }

      throw new NoSuchMethodException("CraftItemStack.asBukkitCopy");
   }

   private static void setStatic(Class<?> type, String fieldName, Object value) throws ReflectiveOperationException {
      Field field = type.getDeclaredField(fieldName);
      field.setAccessible(true);
      field.set(null, value);
   }
}
