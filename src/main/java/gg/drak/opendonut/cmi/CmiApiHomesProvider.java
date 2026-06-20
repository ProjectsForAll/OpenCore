package gg.drak.opendonut.cmi;

import gg.drak.opendonut.DonutSMPCore;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

final class CmiApiHomesProvider {
   private static final String CMI_PLUGIN = "CMI";
   private static final String CMI_USER_CLASS = "com.Zrips.CMI.Containers.CMIUser";

   private CmiApiHomesProvider() {
   }

   static boolean isAvailable() {
      Plugin plugin = Bukkit.getPluginManager().getPlugin(CMI_PLUGIN);
      return plugin != null && plugin.isEnabled();
   }

   static Optional<CmiHomesRepository.CmiPlayerHomes> resolve(UUID uuid) {
      return resolveInternal(uuid, null);
   }

   static Optional<CmiHomesRepository.CmiPlayerHomes> resolve(String playerName) {
      OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerName);
      if (offlinePlayer.getUniqueId() != null) {
         Optional<CmiHomesRepository.CmiPlayerHomes> byUuid = resolveInternal(offlinePlayer.getUniqueId(), playerName);
         if (byUuid.isPresent()) {
            return byUuid;
         }
      }
      return resolveInternal(null, playerName);
   }

   private static Optional<CmiHomesRepository.CmiPlayerHomes> resolveInternal(UUID uuid, String playerName) {
      if (!isAvailable()) {
         return Optional.empty();
      }

      try {
         Class<?> cmiUserClass = Class.forName(CMI_USER_CLASS);
         Object cmiUser = getCmiUser(cmiUserClass, uuid, playerName);
         if (cmiUser == null) {
            return Optional.empty();
         }

         String username = readUsername(cmiUser);
         List<CmiHome> homes = readHomes(cmiUser);
         return Optional.of(new CmiHomesRepository.CmiPlayerHomes(username, homes));
      } catch (ReflectiveOperationException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[CmiHomes] Failed to read homes from CMI API: " + exception.getMessage()
         );
         return Optional.empty();
      }
   }

   private static Object getCmiUser(Class<?> cmiUserClass, UUID uuid, String playerName)
      throws ReflectiveOperationException {
      if (uuid != null) {
         Method byUuid = cmiUserClass.getMethod("getUser", UUID.class);
         Object user = byUuid.invoke(null, uuid);
         if (user != null) {
            return user;
         }
      }

      if (playerName != null && !playerName.isBlank()) {
         Method byName = cmiUserClass.getMethod("getUser", String.class);
         return byName.invoke(null, playerName);
      }

      return null;
   }

   private static String readUsername(Object cmiUser) throws ReflectiveOperationException {
      Method getName = cmiUser.getClass().getMethod("getName");
      Object name = getName.invoke(cmiUser);
      return name == null ? "Unknown" : name.toString();
   }

   private static List<CmiHome> readHomes(Object cmiUser) throws ReflectiveOperationException {
      Method getHomes = cmiUser.getClass().getMethod("getHomes");
      Object homesObject = getHomes.invoke(cmiUser);
      if (!(homesObject instanceof Map<?, ?> homesMap) || homesMap.isEmpty()) {
         return List.of();
      }

      ArrayList<CmiHome> homes = new ArrayList<>();
      for (Object homeObject : homesMap.values()) {
         if (homeObject == null) {
            continue;
         }

         Method getLoc = homeObject.getClass().getMethod("getLoc");
         Object locationObject = getLoc.invoke(homeObject);
         if (locationObject == null) {
            continue;
         }

         Class<?> locationClass = locationObject.getClass();
         String worldName = invokeString(locationClass, locationObject, "getWorldName");
         double x = invokeDouble(locationClass, locationObject, "getX");
         double y = invokeDouble(locationClass, locationObject, "getY");
         double z = invokeDouble(locationClass, locationObject, "getZ");
         float pitch = (float) invokeDouble(locationClass, locationObject, "getPitch");
         float yaw = (float) invokeDouble(locationClass, locationObject, "getYaw");
         String name = invokeString(homeObject.getClass(), homeObject, "getName");
         boolean bedHome = invokeBoolean(homeObject, "isBed");
         homes.add(new CmiHome(name, worldName, x, y, z, pitch, yaw, bedHome));
      }

      return List.copyOf(homes);
   }

   private static String invokeString(Class<?> type, Object target, String methodName)
      throws ReflectiveOperationException {
      Method method = type.getMethod(methodName);
      Object value = method.invoke(target);
      return value == null ? "" : value.toString();
   }

   private static double invokeDouble(Class<?> type, Object target, String methodName)
      throws ReflectiveOperationException {
      Method method = type.getMethod(methodName);
      Object value = method.invoke(target);
      if (value instanceof Number number) {
         return number.doubleValue();
      }
      return 0.0D;
   }

   private static boolean invokeBoolean(Object target, String methodName) {
      try {
         Method method = target.getClass().getMethod(methodName);
         Object value = method.invoke(target);
         return Boolean.TRUE.equals(value);
      } catch (ReflectiveOperationException ignored) {
         return false;
      }
   }
}
