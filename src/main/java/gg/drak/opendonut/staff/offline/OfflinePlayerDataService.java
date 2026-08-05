package gg.drak.opendonut.staff.offline;

import gg.drak.opendonut.DonutSMPCore;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

/**
 * Reads/writes offline player {@code playerdata/<uuid>.dat} via NMS reflection.
 * Compatible with modern Paper (1.21+) Optional-based CompoundTag APIs.
 */
public final class OfflinePlayerDataService {
   private static final boolean AVAILABLE;
   private static final Object playerDataStorage;
   private static final Object registryAccess;
   private static final Method loadMethod;
   private static final Method getPlayerDirMethod;
   private static final Method nbtWriteCompressed;
   private static final Class<?> compoundTagClass;
   private static final Class<?> listTagClass;
   private static final Class<?> doubleTagClass;
   private static final Class<?> floatTagClass;
   private static final Method asBukkitCopy;
   private static final Method asNmsCopy;
   private static final Method itemStackParse;
   private static final Method itemStackSave;
   private static final Constructor<?> nameAndIdConstructor;
   private static final String initError;

   static {
      Object storage = null;
      Object registry = null;
      Method load = null;
      Method playerDir = null;
      Method writeCompressed = null;
      Class<?> compound = null;
      Class<?> list = null;
      Class<?> doubleTag = null;
      Class<?> floatTag = null;
      Method toBukkit = null;
      Method toNms = null;
      Method parseItem = null;
      Method saveItem = null;
      Constructor<?> nameAndId = null;
      boolean available = false;
      String error = null;

      try {
         Object craftServer = Bukkit.getServer();
         Object minecraftServer = craftServer.getClass().getMethod("getServer").invoke(craftServer);
         storage = invokeNoArg(minecraftServer, "getPlayerDataStorage");
         registry = invokeNoArg(minecraftServer, "registryAccess");

         compound = Class.forName("net.minecraft.nbt.CompoundTag");
         list = Class.forName("net.minecraft.nbt.ListTag");
         doubleTag = Class.forName("net.minecraft.nbt.DoubleTag");
         floatTag = Class.forName("net.minecraft.nbt.FloatTag");
         Class<?> nbtIo = Class.forName("net.minecraft.nbt.NbtIo");
         writeCompressed = nbtIo.getMethod("writeCompressed", compound, Path.class);

         Class<?> craftStack = Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack");
         Class<?> nmsItemStack = Class.forName("net.minecraft.world.item.ItemStack");
         toBukkit = craftStack.getMethod("asBukkitCopy", nmsItemStack);
         toNms = craftStack.getMethod("asNMSCopy", ItemStack.class);
         parseItem = findItemParse(nmsItemStack, registry);
         saveItem = findItemSave(nmsItemStack, registry);

         nameAndId = resolveNameAndIdConstructor();
         if (storage != null && nameAndId != null) {
            Class<?> nameAndIdClass = nameAndId.getDeclaringClass();
            load = findLoadMethod(storage.getClass(), nameAndIdClass, compound);
            playerDir = findNoArgMethod(storage.getClass(), File.class, "getPlayerDir");
            available = load != null && playerDir != null && writeCompressed != null;
            if (!available) {
               error = "Missing load/getPlayerDir/NbtIo.writeCompressed on PlayerDataStorage";
            }
         } else {
            error = "NameAndId constructor unavailable";
         }
      } catch (ReflectiveOperationException exception) {
         error = exception.getClass().getSimpleName() + ": " + exception.getMessage();
      }

      playerDataStorage = storage;
      registryAccess = registry;
      loadMethod = load;
      getPlayerDirMethod = playerDir;
      nbtWriteCompressed = writeCompressed;
      compoundTagClass = compound;
      listTagClass = list;
      doubleTagClass = doubleTag;
      floatTagClass = floatTag;
      asBukkitCopy = toBukkit;
      asNmsCopy = toNms;
      itemStackParse = parseItem;
      itemStackSave = saveItem;
      nameAndIdConstructor = nameAndId;
      AVAILABLE = available;
      initError = error;

      if (!available) {
         Logger logger = Bukkit.getLogger();
         logger.warning("[StaffOffline] Offline playerdata bridge unavailable"
            + (error == null ? "." : ": " + error));
      }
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
         putShort(compound, "Fire", (short) -20);
         return true;
      });
   }

   public static boolean extinguish(UUID uuid, String name) {
      return updateCompound(uuid, name, compound -> {
         putShort(compound, "Fire", (short) -20);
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
         Object compound = unwrapOptional(result);
         if (compound != null && compoundTagClass.isInstance(compound)) {
            return Optional.of(compound);
         }
      } catch (ReflectiveOperationException exception) {
         logDebug("loadCompound failed for " + uuid + ": " + exception.getMessage());
      }
      return Optional.empty();
   }

   private static boolean updateCompound(UUID uuid, String name, CompoundUpdater updater) {
      if (!AVAILABLE) {
         return false;
      }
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
         File dir = (File) getPlayerDirMethod.invoke(playerDataStorage);
         Path path = dir.toPath().resolve(uuid.toString() + ".dat");
         nbtWriteCompressed.invoke(null, compound, path);
         return true;
      } catch (ReflectiveOperationException | RuntimeException exception) {
         logDebug("updateCompound failed for " + uuid + ": " + exception.getMessage());
         return false;
      }
   }

   private static Object createNameAndId(UUID uuid, String name) throws ReflectiveOperationException {
      String resolvedName = name == null || name.isBlank() ? uuid.toString() : name;
      Class<?>[] params = nameAndIdConstructor.getParameterTypes();
      if (params.length == 2 && params[0] == UUID.class) {
         return nameAndIdConstructor.newInstance(uuid, resolvedName);
      }
      return nameAndIdConstructor.newInstance(resolvedName, uuid);
   }

   private static Optional<Location> readLocation(Object compound) {
      try {
         Object posList = getList(compound, "Pos");
         if (posList == null) {
            // Legacy helper that may exist on older mappings.
            Object legacy = tryInvoke(compound, "getDoubles", new Class<?>[] {String.class}, "Pos");
            if (legacy instanceof double[] posArray && posArray.length >= 3) {
               World world = resolveWorld(readString(compound, "Dimension"));
               if (world == null) {
                  return Optional.empty();
               }
               return Optional.of(new Location(world, posArray[0], posArray[1], posArray[2]));
            }
            return Optional.empty();
         }

         double x = listDouble(posList, 0);
         double y = listDouble(posList, 1);
         double z = listDouble(posList, 2);

         float yaw = 0.0F;
         float pitch = 0.0F;
         Object rotation = getList(compound, "Rotation");
         if (rotation != null) {
            yaw = listFloat(rotation, 0);
            pitch = listFloat(rotation, 1);
         } else {
            Object legacyRotation = tryInvoke(compound, "getFloats", new Class<?>[] {String.class}, "Rotation");
            if (legacyRotation instanceof float[] rotationArray && rotationArray.length >= 2) {
               yaw = rotationArray[0];
               pitch = rotationArray[1];
            }
         }

         World world = resolveWorld(readString(compound, "Dimension"));
         if (world == null) {
            return Optional.empty();
         }
         return Optional.of(new Location(world, x, y, z, yaw, pitch));
      } catch (ReflectiveOperationException ignored) {
         return Optional.empty();
      }
   }

   private static void writeLocation(Object compound, Location location) throws ReflectiveOperationException {
      Object pos = listTagClass.getConstructor().newInstance();
      addDouble(pos, location.getX());
      addDouble(pos, location.getY());
      addDouble(pos, location.getZ());
      putTag(compound, "Pos", pos);

      Object rotation = listTagClass.getConstructor().newInstance();
      addFloat(rotation, location.getYaw());
      addFloat(rotation, location.getPitch());
      putTag(compound, "Rotation", rotation);
      invoke(compound, "putString", String.class, String.class, "Dimension", worldKey(location.getWorld()));
   }

   private static OfflineInventoryData readInventory(Object compound) {
      ItemStack[] contents = new ItemStack[36];
      ItemStack[] armor = new ItemStack[4];
      ItemStack offHand = ItemStack.empty();
      try {
         Object listTag = getList(compound, "Inventory");
         if (listTag == null) {
            // Older getList(String, int)
            listTag = unwrapOptional(tryInvoke(compound, "getList", new Class<?>[] {String.class, int.class}, "Inventory", 10));
         }
         if (listTag == null) {
            return new OfflineInventoryData(contents, armor, offHand);
         }
         int listSize = ((Number) invoke(listTag, "size", new Class<?>[0])).intValue();
         for (int i = 0; i < listSize; i++) {
            Object entry = unwrapOptional(tryInvoke(listTag, "getCompound", new Class<?>[] {int.class}, i));
            if (entry == null) {
               entry = tryInvoke(listTag, "getCompoundOrEmpty", new Class<?>[] {int.class}, i);
            }
            if (entry == null || !compoundTagClass.isInstance(entry)) {
               continue;
            }
            Byte slotObj = readByte(entry, "Slot");
            if (slotObj == null) {
               continue;
            }
            byte slot = slotObj;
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
      putTag(compound, "Inventory", listTag);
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
      if (asNmsCopy == null || itemStackSave == null) {
         return;
      }
      Object nmsStack = asNmsCopy.invoke(null, item);
      Object saved = itemStackSave.invoke(nmsStack, registryAccess);
      Object entry = unwrapOptional(saved);
      if (entry == null || !compoundTagClass.isInstance(entry)) {
         return;
      }
      putByte(entry, "Slot", slot);
      invoke(listTag, "add", Class.forName("net.minecraft.nbt.Tag"), entry);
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
            putTag(copy, key, value);
         }
      }
      return copy;
   }

   private static ItemStack parseItem(Object itemTag) {
      if (itemStackParse == null || asBukkitCopy == null) {
         return ItemStack.empty();
      }
      try {
         Object parsed = itemStackParse.invoke(null, registryAccess, itemTag);
         Object nms = unwrapOptional(parsed);
         if (nms == null) {
            return ItemStack.empty();
         }
         return (ItemStack) asBukkitCopy.invoke(null, nms);
      } catch (ReflectiveOperationException ignored) {
         return ItemStack.empty();
      }
   }

   private static Constructor<?> resolveNameAndIdConstructor() throws ReflectiveOperationException {
      try {
         Class<?> modern = Class.forName("net.minecraft.server.players.NameAndId");
         return modern.getConstructor(UUID.class, String.class);
      } catch (ClassNotFoundException | NoSuchMethodException ignored) {
      }
      Class<?> legacy = Class.forName("net.minecraft.world.level.storage.PlayerDataStorage$NameAndId");
      try {
         return legacy.getConstructor(UUID.class, String.class);
      } catch (NoSuchMethodException ignored) {
         return legacy.getConstructor(String.class, UUID.class);
      }
   }

   private static Method findLoadMethod(Class<?> storageClass, Class<?> nameAndIdClass, Class<?> compoundClass) {
      for (Method method : storageClass.getMethods()) {
         if (method.getParameterCount() != 1 || method.getParameterTypes()[0] != nameAndIdClass) {
            continue;
         }
         Class<?> returnType = method.getReturnType();
         if (Optional.class.isAssignableFrom(returnType) || compoundClass.isAssignableFrom(returnType)) {
            method.setAccessible(true);
            return method;
         }
      }
      return null;
   }

   private static Method findNoArgMethod(Class<?> type, Class<?> returnType, String preferredName) {
      try {
         Method method = type.getMethod(preferredName);
         if (returnType.isAssignableFrom(method.getReturnType())) {
            method.setAccessible(true);
            return method;
         }
      } catch (NoSuchMethodException ignored) {
      }
      for (Method method : type.getMethods()) {
         if (method.getParameterCount() == 0 && returnType.isAssignableFrom(method.getReturnType())) {
            method.setAccessible(true);
            return method;
         }
      }
      return null;
   }

   private static Method findItemParse(Class<?> nmsItemStack, Object registry) {
      // Try modern codec-backed helpers first, then legacy parseOptional.
      for (Method method : nmsItemStack.getMethods()) {
         if (!Optional.class.isAssignableFrom(method.getReturnType())) {
            continue;
         }
         if (method.getParameterCount() != 2) {
            continue;
         }
         String name = method.getName();
         if (name.equals("parseOptional") || name.equals("parse") || name.contains("parse")) {
            method.setAccessible(true);
            return method;
         }
      }
      return null;
   }

   private static Method findItemSave(Class<?> nmsItemStack, Object registry) {
      for (Method method : nmsItemStack.getMethods()) {
         if (method.getParameterCount() != 1) {
            continue;
         }
         String name = method.getName();
         if (name.equals("save") || name.equals("saveOptional") || name.contains("save")) {
            Class<?> ret = method.getReturnType();
            if (Optional.class.isAssignableFrom(ret) || compoundTagClass != null && compoundTagClass.isAssignableFrom(ret)) {
               method.setAccessible(true);
               return method;
            }
         }
      }
      return null;
   }

   private static World resolveWorld(String dimension) {
      if (dimension == null || dimension.isBlank()) {
         return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
      }
      for (World world : Bukkit.getWorlds()) {
         if (dimension.equals(worldKey(world)) || dimension.equals(world.getName())) {
            return world;
         }
      }
      int slash = dimension.lastIndexOf(':');
      if (slash >= 0 && slash + 1 < dimension.length()) {
         World byPath = Bukkit.getWorld(dimension.substring(slash + 1));
         if (byPath != null) {
            return byPath;
         }
      }
      int solidus = dimension.lastIndexOf('/');
      if (solidus >= 0 && solidus + 1 < dimension.length()) {
         return Bukkit.getWorld(dimension.substring(solidus + 1));
      }
      return Bukkit.getWorld(dimension);
   }

   private static String worldKey(World world) {
      return world.getKey().toString();
   }

   private static Object getList(Object compound, String key) throws ReflectiveOperationException {
      Object value = tryInvoke(compound, "getListOrEmpty", new Class<?>[] {String.class}, key);
      if (value != null && listTagClass.isInstance(value)) {
         return value;
      }
      value = unwrapOptional(tryInvoke(compound, "getList", new Class<?>[] {String.class}, key));
      if (value != null && listTagClass.isInstance(value)) {
         return value;
      }
      return null;
   }

   private static double listDouble(Object listTag, int index) throws ReflectiveOperationException {
      Object value = tryInvoke(listTag, "getDoubleOr", new Class<?>[] {int.class, double.class}, index, 0.0D);
      if (value instanceof Number number) {
         return number.doubleValue();
      }
      value = unwrapOptional(tryInvoke(listTag, "getDouble", new Class<?>[] {int.class}, index));
      if (value instanceof Number number) {
         return number.doubleValue();
      }
      return 0.0D;
   }

   private static float listFloat(Object listTag, int index) throws ReflectiveOperationException {
      Object value = tryInvoke(listTag, "getFloatOr", new Class<?>[] {int.class, float.class}, index, 0.0F);
      if (value instanceof Number number) {
         return number.floatValue();
      }
      value = unwrapOptional(tryInvoke(listTag, "getFloat", new Class<?>[] {int.class}, index));
      if (value instanceof Number number) {
         return number.floatValue();
      }
      return 0.0F;
   }

   private static void addDouble(Object listTag, double value) throws ReflectiveOperationException {
      Object tag = doubleTagClass.getMethod("valueOf", double.class).invoke(null, value);
      putListElement(listTag, tag);
   }

   private static void addFloat(Object listTag, float value) throws ReflectiveOperationException {
      Object tag = floatTagClass.getMethod("valueOf", float.class).invoke(null, value);
      putListElement(listTag, tag);
   }

   private static void putListElement(Object listTag, Object tag) throws ReflectiveOperationException {
      Class<?> tagClass = Class.forName("net.minecraft.nbt.Tag");
      try {
         Method add = listTag.getClass().getMethod("add", tagClass);
         add.invoke(listTag, tag);
      } catch (NoSuchMethodException ignored) {
         Method add = listTag.getClass().getMethod("add", int.class, tagClass);
         add.invoke(listTag, ((Number) invoke(listTag, "size", new Class<?>[0])).intValue(), tag);
      }
   }

   private static void putTag(Object compound, String key, Object tag) throws ReflectiveOperationException {
      Class<?> tagClass = Class.forName("net.minecraft.nbt.Tag");
      Method put = compound.getClass().getMethod("put", String.class, tagClass);
      put.invoke(compound, key, tag);
   }

   private static String readString(Object compound, String key) throws ReflectiveOperationException {
      Object value = tryInvoke(compound, "getStringOr", new Class<?>[] {String.class, String.class}, key, "");
      if (value instanceof String string) {
         return string;
      }
      value = unwrapOptional(tryInvoke(compound, "getString", new Class<?>[] {String.class}, key));
      return value instanceof String string ? string : "";
   }

   private static Byte readByte(Object compound, String key) throws ReflectiveOperationException {
      Object value = unwrapOptional(tryInvoke(compound, "getByte", new Class<?>[] {String.class}, key));
      if (value instanceof Number number) {
         return number.byteValue();
      }
      value = tryInvoke(compound, "getByteOr", new Class<?>[] {String.class, byte.class}, key, (byte) 0);
      return value instanceof Number number ? number.byteValue() : null;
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

   private static void putByte(Object compound, String key, byte value) throws ReflectiveOperationException {
      invoke(compound, "putByte", String.class, byte.class, key, value);
   }

   private static Object invokeNoArg(Object target, String methodName) throws ReflectiveOperationException {
      Method method = target.getClass().getMethod(methodName);
      method.setAccessible(true);
      return method.invoke(target);
   }

   private static Object invoke(Object target, String methodName, Class<?> param1, Object arg1)
      throws ReflectiveOperationException {
      return invoke(target, methodName, new Class<?>[] {param1}, new Object[] {arg1});
   }

   private static Object invoke(Object target, String methodName, Class<?> param1, Class<?> param2, Object arg1, Object arg2)
      throws ReflectiveOperationException {
      return invoke(target, methodName, new Class<?>[] {param1, param2}, new Object[] {arg1, arg2});
   }

   private static Object invoke(Object target, String methodName, Class<?>[] parameterTypes, Object... args)
      throws ReflectiveOperationException {
      Method method = target.getClass().getMethod(methodName, parameterTypes);
      method.setAccessible(true);
      return method.invoke(target, args);
   }

   private static Object tryInvoke(Object target, String methodName, Class<?>[] parameterTypes, Object... args) {
      try {
         return invoke(target, methodName, parameterTypes, args);
      } catch (ReflectiveOperationException ignored) {
         return null;
      }
   }

   private static Object unwrapOptional(Object value) {
      if (value instanceof Optional<?> optional) {
         return optional.orElse(null);
      }
      return value;
   }

   private static void logDebug(String message) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core != null) {
         core.getLogger().fine("[StaffOffline] " + message);
      }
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
