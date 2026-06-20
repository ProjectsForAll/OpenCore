package gg.drak.opendonut.worth;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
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

   public static void recoverAfterFailedInit(Logger logger) {
      try {
         Class<?> injectorClass = Class.forName("skido.oOo0oOoOoOK");
         Field initFailedField = injectorClass.getDeclaredField("initFailed");
         initFailedField.setAccessible(true);
         if (!initFailedField.getBoolean(null)) {
            return;
         }

         Class<?> craftItemStackClass = KKoOoOKoOK.getCraftBukkitClass("inventory.CraftItemStack");
         Method asNMSCopyMethod = craftItemStackClass.getMethod("asNMSCopy", ItemStack.class);
         Class<?> nmsItemStackClass = asNMSCopyMethod.getReturnType();
         Method asBukkitCopyMethod = resolveAsBukkitCopy(craftItemStackClass);
         Method nmsItemCopyMethod = nmsItemStackClass.getMethod("copy");

         setStatic(injectorClass, "craftItemStackClass", craftItemStackClass);
         setStatic(injectorClass, "asBukkitCopyMethod", asBukkitCopyMethod);
         setStatic(injectorClass, "asNMSCopyMethod", asNMSCopyMethod);
         setStatic(injectorClass, "nmsItemCopyMethod", nmsItemCopyMethod);

         Field initializedField = injectorClass.getDeclaredField("initialized");
         initializedField.setAccessible(true);
         initializedField.setBoolean(null, true);
         initFailedField.setBoolean(null, false);

         Method injectAll = injectorClass.getMethod("injectAll");
         injectAll.invoke(null);
         logger.info("[Worth] Recovered NMS packet injection for Paper 26.x.");
      } catch (ReflectiveOperationException exception) {
         logger.warning("[Worth] Failed to recover packet injection: " + exception.getMessage());
      }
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
