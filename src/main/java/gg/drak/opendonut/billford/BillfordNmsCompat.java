package gg.drak.opendonut.billford;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Resilient NMS static-field lookup for Billford NPC hooks on Paper 26.2+.
 * EntityType.PLAYER (and similar) may no longer be public fields; fall back to
 * declared fields and the built-in entity-type registry.
 */
public final class BillfordNmsCompat {
   /**
    * Bridge field used when EntityType.PLAYER is registry-only. Billford still
    * calls {@code Field.get(null)} after {@link #resolveField}, so this must be
    * a real public static field.
    */
   public static Object PLAYER_ENTITY_TYPE;

   private BillfordNmsCompat() {
   }

   /**
    * Drop-in replacement for {@code Class.getField(name)} that also finds
    * declared/static fields and synthesizes a bridge field for registry-only
    * EntityType.PLAYER values.
    */
   public static Field resolveField(Class<?> type, String name) throws Exception {
      try {
         return type.getField(name);
      } catch (NoSuchFieldException ignored) {
         // continue
      }

      try {
         Field field = type.getDeclaredField(name);
         field.setAccessible(true);
         return field;
      } catch (NoSuchFieldException ignored) {
         // continue
      }

      Field scanned = scanStaticFieldHandle(type, name);
      if (scanned != null) {
         return scanned;
      }

      if ("PLAYER".equals(name) && "net.minecraft.world.entity.EntityType".equals(type.getName())) {
         Object fromRegistry = resolvePlayerEntityType(type);
         if (fromRegistry != null) {
            PLAYER_ENTITY_TYPE = fromRegistry;
            return BillfordNmsCompat.class.getField("PLAYER_ENTITY_TYPE");
         }
      }

      throw new NoSuchFieldException(type.getName() + "." + name);
   }

   /**
    * Drop-in replacement for {@code Class.getField(name).get(null)}.
    */
   public static Object getStatic(Class<?> type, String name) throws Exception {
      Field field = resolveField(type, name);
      return field.get(null);
   }

   private static Field scanStaticFieldHandle(Class<?> type, String name) {
      for (Field field : type.getDeclaredFields()) {
         if (!Modifier.isStatic(field.getModifiers())) {
            continue;
         }
         if (!field.getName().equals(name) && !field.getName().equalsIgnoreCase(name)) {
            continue;
         }
         field.setAccessible(true);
         return field;
      }
      return null;
   }

   private static Object resolvePlayerEntityType(Class<?> entityTypeClass) {
      try {
         Class<?> registries = Class.forName("net.minecraft.core.registries.BuiltInRegistries");
         Field registryField = findStaticField(registries, "ENTITY_TYPE");
         if (registryField == null) {
            return null;
         }
         Object registry = registryField.get(null);
         if (registry == null) {
            return null;
         }

         Class<?> resourceLocation = Class.forName("net.minecraft.resources.ResourceLocation");
         Object location = createResourceLocation(resourceLocation, "minecraft:player");
         if (location == null) {
            return null;
         }

         Object value = invokeRegistryGet(registry, resourceLocation, location);
         return unwrapHolder(value, entityTypeClass);
      } catch (ReflectiveOperationException ignored) {
         return null;
      }
   }

   private static Field findStaticField(Class<?> type, String name) {
      try {
         Field field = type.getField(name);
         field.setAccessible(true);
         return field;
      } catch (NoSuchFieldException ignored) {
      }
      try {
         Field field = type.getDeclaredField(name);
         field.setAccessible(true);
         return field;
      } catch (NoSuchFieldException ignored) {
         return null;
      }
   }

   private static Object createResourceLocation(Class<?> resourceLocation, String id)
      throws ReflectiveOperationException {
      try {
         Method parse = resourceLocation.getMethod("parse", String.class);
         return parse.invoke(null, id);
      } catch (NoSuchMethodException ignored) {
      }
      try {
         Method of = resourceLocation.getMethod("withDefaultNamespace", String.class);
         return of.invoke(null, "player");
      } catch (NoSuchMethodException ignored) {
      }
      try {
         Method of = resourceLocation.getMethod("fromNamespaceAndPath", String.class, String.class);
         return of.invoke(null, "minecraft", "player");
      } catch (NoSuchMethodException ignored) {
      }
      return null;
   }

   private static Object invokeRegistryGet(Object registry, Class<?> resourceLocation, Object location)
      throws ReflectiveOperationException {
      Class<?> registryClass = registry.getClass();
      for (String methodName : new String[] {"getValue", "get", "getOptional"}) {
         try {
            Method method = registryClass.getMethod(methodName, resourceLocation);
            Object result = method.invoke(registry, location);
            if (result instanceof java.util.Optional<?> optional) {
               return optional.orElse(null);
            }
            return result;
         } catch (NoSuchMethodException ignored) {
         }
      }

      try {
         Class<?> resourceKey = Class.forName("net.minecraft.resources.ResourceKey");
         Class<?> registries = Class.forName("net.minecraft.core.registries.Registries");
         Field entityTypeKey = findStaticField(registries, "ENTITY_TYPE");
         if (entityTypeKey == null) {
            return null;
         }
         Object registryKey = entityTypeKey.get(null);
         Method createTyped = null;
         for (Method method : resourceKey.getMethods()) {
            if (!"create".equals(method.getName()) || method.getParameterCount() != 2) {
               continue;
            }
            Class<?>[] params = method.getParameterTypes();
            if (params[0].getName().contains("ResourceKey") && params[1] == resourceLocation) {
               createTyped = method;
               break;
            }
         }
         if (createTyped == null) {
            return null;
         }
         Object key = createTyped.invoke(null, registryKey, location);
         for (String methodName : new String[] {"getValue", "get", "getValueOrThrow"}) {
            try {
               Method method = registryClass.getMethod(methodName, resourceKey);
               return method.invoke(registry, key);
            } catch (NoSuchMethodException ignored) {
            }
         }
      } catch (ReflectiveOperationException ignored) {
      }
      return null;
   }

   private static Object unwrapHolder(Object value, Class<?> entityTypeClass) {
      if (value == null) {
         return null;
      }
      if (entityTypeClass.isInstance(value)) {
         return value;
      }
      try {
         Method valueMethod = value.getClass().getMethod("value");
         Object unwrapped = valueMethod.invoke(value);
         if (entityTypeClass.isInstance(unwrapped)) {
            return unwrapped;
         }
      } catch (ReflectiveOperationException ignored) {
      }
      try {
         Method valueMethod = value.getClass().getMethod("get");
         Object unwrapped = valueMethod.invoke(value);
         if (entityTypeClass.isInstance(unwrapped)) {
            return unwrapped;
         }
      } catch (ReflectiveOperationException ignored) {
      }
      return value;
   }
}
