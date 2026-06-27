package gg.drak.opendonut.staff.offline;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

public final class OfflinePlayerDataService {
   private static final boolean AVAILABLE;
   private static final Object playerDataStorage;
   private static final Object registryAccess;
   private static final Method loadMethod;
   private static final Method saveMethod;
   private static final Class<?> compoundTagClass;
   private static final Class<?> listTagClass;
   private static final Method asBukkitCopy;
   private static final Method asNmsCopy;
   private static final Method parseOptional;
   private static final Constructor<?> nameAndIdConstructor;

   static {
      Object storage = null;
      Object registry = null;
      Method load = null;
      Method save = null;
      Class<?> compound = null;
      Class<?> list = null;
      Method toBukkit = null;
      Method toNms = null;
      Method parse = null;
      Constructor<?> nameAndId = null;
      boolean available = false;

      try {
         Object craftServer = Bukkit.getServer();
         Object minecraftServer = craftServer.getClass().getMethod("getServer").invoke(craftServer);
         storage = invokeNoArg(minecraftServer, "getPlayerDataStorage");
         registry = invokeNoArg(minecraftServer, "registryAccess");
         compound = Class.forName("net.minecraft.nbt.CompoundTag");
         list = Class.forName("net.minecraft.nbt.ListTag");
         Class<?> craftStack = Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack");
         Class<?> nmsItemStack = Class.forName("net.minecraft.world.item.ItemStack");
         toBukkit = craftStack.getMethod("asBukkitCopy", nmsItemStack);
         toNms = craftStack.getMethod("asNMSCopy", ItemStack.class);
         parse = nmsItemStack.getMethod("parseOptional", registry.getClass().getInterfaces()[0], compound);
         nameAndId = Class.forName("net.minecraft.world.level.storage.PlayerDataStorage$NameAndId")
            .getConstructor(String.class, UUID.class);

         if (storage != null && nameAndId != null) {
            Class<?> nameAndIdClass = nameAndId.getDeclaringClass();
            load = findLoadMethod(storage.getClass(), nameAndIdClass);
            save = findSaveMethod(storage.getClass(), compound, nameAndIdClass);
            available = load != null && save != null && parse != null;
         }
      } catch (ReflectiveOperationException ignored) {
      }

      playerDataStorage = storage;
      registryAccess = registry;
      loadMethod = load;
      saveMethod = save;
      compoundTagClass = compound;
      listTagClass = list;
      asBukkitCopy = toBukkit;
      asNmsCopy = toNms;
      parseOptional = parse;
      nameAndIdConstructor = nameAndId;
      AVAILABLE = available;
   }

   private OfflinePlayerDataService() {
   }

   public static boolean isAvailable() {
      return AVAILABLE;
   }

   public static Optional<Location> getLastLocation(UUID uuid, String name) {
      Optional<Location> fromEnderChest = EnderChestStaffAccess.getLastKnownLocation(uuid);
      if (fromEnderChest.isPresent()) {
         return fromEnderChest;
      }
      return loadCompound(uuid, name).flatMap(OfflinePlayerDataService::readLocation);
   }

   public static boolean setLastLocation(UUID uuid, String name, Location location) {
      if (location == null || location.getWorld() == null) {
         return false;
      }
      return updateCompound(uuid, name, compound -> {
         writeLocation(compound, location);
         return true;
      });
   }

   public static Optional<OfflineInventoryData> loadInventory(UUID uuid, String name) {
      return loadCompound(uuid, name).map(OfflinePlayerDataService::readInventory);
   }

   public static boolean saveInventory(UUID uuid, String name, OfflineInventoryData inventory) {
      return updateCompound(uuid, name, compound -> {
         writeInventory(compound, inventory);
         return true;
      });
   }

   public static boolean heal(UUID uuid, String name) {
      return updateCompound(uuid, name, compound -> {
         putFloat(compound, "Health", 20.0F);
         putShort(compound, "Air", (short) 300);
         return true;
      });
   }

   public static boolean feed(UUID uuid, String name) {
      return updateCompound(uuid, name, compound -> {
         putInt(compound, "foodLevel", 20);
         putFloat(compound, "foodSaturationLevel", 20.0F);
         return true;
      });
   }

   public static boolean restoreAir(UUID uuid, String name) {
      return updateCompound(uuid, name, compound -> {
         putShort(compound, "Air", (short) 300);
         return true;
      });
   }

   public static boolean setGamemode(UUID uuid, String name, GameMode gameMode) {
      return updateCompound(uuid, name, compound -> {
         putInt(compound, "playerGameType", gameMode.getValue());
         return true;
      });
   }

   private static Optional<Object> loadCompound(UUID uuid, String name) {
      if (!AVAILABLE) {
         return Optional.empty();
      }
      try {
         Object nameAndId = createNameAndId(uuid, name);
         Object result = loadMethod.invoke(playerDataStorage, nameAndId);
         if (result instanceof Optional<?> optional) {
            if (optional.isEmpty()) {
               return Optional.empty();
            }
            Object value = optional.get();
            if (compoundTagClass.isInstance(value)) {
               return Optional.of(value);
            }
         }
         if (compoundTagClass.isInstance(result)) {
            return Optional.of(result);
         }
      } catch (ReflectiveOperationException ignored) {
      }
      return Optional.empty();
   }

   private static boolean updateCompound(UUID uuid, String name, CompoundUpdater updater) {
      Optional<Object> existing = loadCompound(uuid, name);
      try {
         Object compound = existing.orElseGet(() -> {
            try {
               return compoundTagClass.getConstructor().newInstance();
            } catch (ReflectiveOperationException exception) {
               throw new IllegalStateException(exception);
            }
         });
         if (!updater.update(compound)) {
            return false;
         }
         Object nameAndId = createNameAndId(uuid, name);
         saveMethod.invoke(playerDataStorage, compound, nameAndId);
         return true;
      } catch (ReflectiveOperationException ignored) {
         return false;
      }
   }

   private static Object createNameAndId(UUID uuid, String name) throws ReflectiveOperationException {
      String resolvedName = name == null || name.isBlank() ? uuid.toString() : name;
      return nameAndIdConstructor.newInstance(resolvedName, uuid);
   }

   private static Optional<Location> readLocation(Object compound) {
      try {
         Object pos = invoke(compound, "getDoubles", String.class, "Pos");
         Object rotation = invoke(compound, "getFloats", String.class, "Rotation");
         String dimension = (String) invoke(compound, "getString", String.class, "Dimension");
         if (!(pos instanceof double[] posArray) || posArray.length < 3) {
            return Optional.empty();
         }
         World world = resolveWorld(dimension);
         if (world == null) {
            return Optional.empty();
         }
         float yaw = 0.0F;
         float pitch = 0.0F;
         if (rotation instanceof float[] rotationArray && rotationArray.length >= 2) {
            yaw = rotationArray[0];
            pitch = rotationArray[1];
         }
         return Optional.of(new Location(world, posArray[0], posArray[1], posArray[2], yaw, pitch));
      } catch (ReflectiveOperationException ignored) {
         return Optional.empty();
      }
   }

   private static void writeLocation(Object compound, Location location) throws ReflectiveOperationException {
      invoke(compound, "putDoubles", String.class, double[].class, "Pos",
         new double[] { location.getX(), location.getY(), location.getZ() });
      invoke(compound, "putFloats", String.class, float[].class, "Rotation",
         new float[] { location.getYaw(), location.getPitch() });
      invoke(compound, "putString", String.class, String.class, "Dimension", worldKey(location.getWorld()));
   }

   private static OfflineInventoryData readInventory(Object compound) {
      ItemStack[] contents = new ItemStack[36];
      ItemStack[] armor = new ItemStack[4];
      ItemStack offHand = ItemStack.empty();
      try {
         Object listTag = invoke(compound, "getList", String.class, int.class, "Inventory", 10);
         if (listTag == null) {
            return new OfflineInventoryData(contents, armor, offHand);
         }
         int listSize = (int) invoke(listTag, "size");
         for (int i = 0; i < listSize; i++) {
            Object entry = invoke(listTag, "getCompound", int.class, i);
            if (entry == null) {
               continue;
            }
            byte slot = ((Number) invoke(entry, "getByte", String.class, "Slot")).byteValue();
            Object itemTag = copyWithoutSlot(entry);
            ItemStack stack = parseItem(itemTag);
            if (stack == null || stack.isEmpty()) {
               continue;
            }
            if (slot >= 0 && slot < 36) {
               contents[slot] = stack;
            } else if (slot >= 100 && slot <= 103) {
               armor[103 - slot] = stack;
            } else if (slot == -106) {
               offHand = stack;
            }
         }
      } catch (ReflectiveOperationException ignored) {
      }
      return new OfflineInventoryData(contents, armor, offHand);
   }

   private static void writeInventory(Object compound, OfflineInventoryData inventory) throws ReflectiveOperationException {
      Object listTag = listTagClass.getConstructor().newInstance();
      writeInventorySlot(listTag, inventory.contents(), 0, 36, 0);
      writeInventorySlot(listTag, inventory.armor(), 0, 4, 100);
      if (inventory.offHand() != null && !inventory.offHand().isEmpty()) {
         writeSingleSlot(listTag, inventory.offHand(), (byte) -106);
      }
      invoke(compound, "put", String.class, listTagClass, "Inventory", listTag);
   }

   private static void writeInventorySlot(Object listTag, ItemStack[] items, int from, int length, int slotOffset)
      throws ReflectiveOperationException {
      for (int index = 0; index < length; index++) {
         ItemStack item = items[from + index];
         if (item == null || item.isEmpty()) {
            continue;
         }
         writeSingleSlot(listTag, item, (byte) (slotOffset + (slotOffset == 100 ? 3 - index : index)));
      }
   }

   private static void writeSingleSlot(Object listTag, ItemStack item, byte slot) throws ReflectiveOperationException {
      Object nmsStack = asNmsCopy.invoke(null, item);
      Object saveTag = invoke(nmsStack, "saveOptional", registryAccess.getClass().getInterfaces()[0]);
      if (!(saveTag instanceof Optional<?> optional) || optional.isEmpty()) {
         return;
      }
      Object entry = optional.get();
      invoke(entry, "putByte", String.class, byte.class, "Slot", slot);
      invoke(listTag, "add", Object.class, entry);
   }

   private static Object copyWithoutSlot(Object entry) throws ReflectiveOperationException {
      Object copy = compoundTagClass.getConstructor().newInstance();
      Method getAllKeys = entry.getClass().getMethod("getAllKeys");
      Object keys = getAllKeys.invoke(entry);
      if (!(keys instanceof Iterable<?> iterable)) {
         return copy;
      }
      for (Object keyObject : iterable) {
         String key = String.valueOf(keyObject);
         if ("Slot".equals(key)) {
            continue;
         }
         Object value = invoke(entry, "get", String.class, key);
         if (value != null) {
            invoke(copy, "put", String.class, value.getClass(), key, value);
         }
      }
      return copy;
   }

   private static ItemStack parseItem(Object itemTag) {
      try {
         Object optional = parseOptional.invoke(null, registryAccess, itemTag);
         if (!(optional instanceof Optional<?> parsed) || parsed.isEmpty()) {
            return ItemStack.empty();
         }
         return (ItemStack) asBukkitCopy.invoke(null, parsed.get());
      } catch (ReflectiveOperationException ignored) {
         return ItemStack.empty();
      }
   }

   private static Object invokeNoArg(Object target, String methodName) throws ReflectiveOperationException {
      Method method = target.getClass().getMethod(methodName);
      method.setAccessible(true);
      return method.invoke(target);
   }

   private static Method findLoadMethod(Class<?> storageClass, Class<?> nameAndIdClass) {
      for (Method method : storageClass.getMethods()) {
         if (method.getParameterCount() != 1 || method.getParameterTypes()[0] != nameAndIdClass) {
            continue;
         }
         if (Optional.class.isAssignableFrom(method.getReturnType()) || compoundTagClass.isAssignableFrom(method.getReturnType())) {
            method.setAccessible(true);
            return method;
         }
      }
      return null;
   }

   private static Method findSaveMethod(Class<?> storageClass, Class<?> compoundClass, Class<?> nameAndIdClass) {
      for (Method method : storageClass.getMethods()) {
         if (method.getParameterCount() != 2) {
            continue;
         }
         Class<?>[] params = method.getParameterTypes();
         if (params[0] == compoundClass && params[1] == nameAndIdClass) {
            method.setAccessible(true);
            return method;
         }
      }
      return null;
   }

   private static World resolveWorld(String dimension) {
      if (dimension == null || dimension.isBlank()) {
         return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
      }
      for (World world : Bukkit.getWorlds()) {
         if (dimension.equals(worldKey(world))) {
            return world;
         }
      }
      int slash = dimension.lastIndexOf('/');
      if (slash >= 0 && slash + 1 < dimension.length()) {
         return Bukkit.getWorld(dimension.substring(slash + 1));
      }
      return Bukkit.getWorld(dimension);
   }

   private static String worldKey(World world) {
      return world.getKey().toString();
   }

   private static Object invoke(Object target, String methodName, Class<?>... parameterTypes) throws ReflectiveOperationException {
      return invoke(target, methodName, parameterTypes, new Object[parameterTypes.length]);
   }

   private static Object invoke(Object target, String methodName, Class<?> param1, Object arg1)
      throws ReflectiveOperationException {
      return invoke(target, methodName, new Class<?>[] { param1 }, new Object[] { arg1 });
   }

   private static Object invoke(Object target, String methodName, Class<?> param1, Class<?> param2, Object arg1, Object arg2)
      throws ReflectiveOperationException {
      return invoke(target, methodName, new Class<?>[] { param1, param2 }, new Object[] { arg1, arg2 });
   }

   private static Object invoke(Object target, String methodName, Class<?> param1, Class<?> param2, Class<?> param3,
      Object arg1, Object arg2, Object arg3) throws ReflectiveOperationException {
      return invoke(target, methodName, new Class<?>[] { param1, param2, param3 }, new Object[] { arg1, arg2, arg3 });
   }

   private static Object invoke(Object target, String methodName, Class<?>[] parameterTypes, Object... args)
      throws ReflectiveOperationException {
      Method method = target.getClass().getMethod(methodName, parameterTypes);
      method.setAccessible(true);
      return method.invoke(target, args);
   }

   private static void putFloat(Object compound, String key, float value) throws ReflectiveOperationException {
      invoke(compound, "putFloat", String.class, float.class, key, value);
   }

   private static void putInt(Object compound, String key, int value) throws ReflectiveOperationException {
      invoke(compound, "putInt", String.class, int.class, key, value);
   }

   private static void putShort(Object compound, String key, short value) throws ReflectiveOperationException {
      invoke(compound, "putShort", String.class, short.class, key, value);
   }

   public record OfflineInventoryData(ItemStack[] contents, ItemStack[] armor, ItemStack offHand) {
      public static OfflineInventoryData empty() {
         return new OfflineInventoryData(new ItemStack[36], new ItemStack[4], ItemStack.empty());
      }
   }

   @FunctionalInterface
   private interface CompoundUpdater {
      boolean update(Object compound) throws ReflectiveOperationException;
   }
}
