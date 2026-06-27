package gg.drak.opendonut.staff.offline;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import skido.KoOKoOK;
import skido.oOKo0o0K;

public final class EnderChestStaffAccess {
   private static final Method LOAD_VANILLA;
   private static final Method LOAD_EXTRA;
   private static final Method SAVE_VANILLA;
   private static final Method SAVE_EXTRA;
   private static final Method GET_LOCATION;
   private static final Method OPEN_OFFLINE;

   static {
      LOAD_VANILLA = findMethod(oOKo0o0K.class, "loadVanillaItemsSync", UUID.class);
      LOAD_EXTRA = findMethod(oOKo0o0K.class, "loadExtraItemsSync", UUID.class);
      SAVE_VANILLA = findMethod(oOKo0o0K.class, "saveVanillaItemsSync", UUID.class, ItemStack[].class);
      SAVE_EXTRA = findMethod(oOKo0o0K.class, "saveExtraItemsSync", UUID.class, ItemStack[].class);
      GET_LOCATION = findMethod(KoOKoOK.class, "getLocation", UUID.class);
      OPEN_OFFLINE = findOpenOfflineMethod();
   }

   private EnderChestStaffAccess() {
   }

   static boolean isExpandedEnabled() {
      oOKo0o0K manager = oOKo0o0K.getInstance();
      return manager != null && manager.isEnabled();
   }

   public static Optional<Location> getLastKnownLocation(UUID uuid) {
      if (GET_LOCATION == null) {
         return Optional.empty();
      }
      try {
         Object value = GET_LOCATION.invoke(null, uuid);
         if (value instanceof Location location && location.getWorld() != null) {
            return Optional.of(location);
         }
      } catch (ReflectiveOperationException ignored) {
      }
      return Optional.empty();
   }

   static ItemStack[] loadVanillaItems(UUID uuid) {
      return invokeItemArray(LOAD_VANILLA, uuid);
   }

   static ItemStack[] loadExtraItems(UUID uuid) {
      return invokeItemArray(LOAD_EXTRA, uuid);
   }

   static void saveVanillaItems(UUID uuid, ItemStack[] items) {
      invokeSave(SAVE_VANILLA, uuid, items);
   }

   static void saveExtraItems(UUID uuid, ItemStack[] items) {
      invokeSave(SAVE_EXTRA, uuid, items);
   }

   public static boolean openOfflineEditor(org.bukkit.entity.Player viewer, UUID targetUuid, String targetName, Location fallbackLocation) {
      if (OPEN_OFFLINE == null) {
         return false;
      }

      ItemStack[] vanilla = loadVanillaItems(targetUuid);
      ItemStack[] extra = loadExtraItems(targetUuid);
      Location location = getLastKnownLocation(targetUuid).orElse(fallbackLocation);
      if (location == null || location.getWorld() == null) {
         location = viewer.getLocation();
      }

      try {
         OPEN_OFFLINE.invoke(null, viewer, true, targetUuid, vanilla, extra, location);
         return true;
      } catch (ReflectiveOperationException ignored) {
         return false;
      }
   }

   private static ItemStack[] invokeItemArray(Method method, UUID uuid) {
      if (method == null) {
         return new ItemStack[0];
      }
      try {
         Object value = method.invoke(oOKo0o0K.getInstance(), uuid);
         if (value instanceof ItemStack[] items) {
            return items;
         }
      } catch (ReflectiveOperationException ignored) {
      }
      return new ItemStack[0];
   }

   private static void invokeSave(Method method, UUID uuid, ItemStack[] items) {
      if (method == null) {
         return;
      }
      try {
         method.invoke(oOKo0o0K.getInstance(), uuid, items);
      } catch (ReflectiveOperationException ignored) {
      }
   }

   private static Method findOpenOfflineMethod() {
      for (Method method : KoOKoOK.class.getDeclaredMethods()) {
         Class<?>[] params = method.getParameterTypes();
         if (params.length != 6) {
            continue;
         }
         if (params[0] != org.bukkit.entity.Player.class
            || params[1] != boolean.class
            || params[2] != UUID.class
            || !params[3].isArray()
            || !params[4].isArray()
            || params[5] != Location.class) {
            continue;
         }
         method.setAccessible(true);
         return method;
      }
      return null;
   }

   private static Method findMethod(Class<?> type, String name, Class<?>... parameterTypes) {
      try {
         Method method = type.getDeclaredMethod(name, parameterTypes);
         method.setAccessible(true);
         return method;
      } catch (ReflectiveOperationException ignored) {
         return null;
      }
   }

   public static Location defaultWorldSpawn() {
      World world = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
      return world == null ? null : world.getSpawnLocation();
   }
}
