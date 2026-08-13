package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.DonutSMPCore;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class ShopAliasCommands {
   private static ShopAliasCommands instance;

   private final Map<String, ShopAliasCommand> registered = new HashMap<>();

   private ShopAliasCommands() {
   }

   public static ShopAliasCommands get() {
      if (instance == null) {
         instance = new ShopAliasCommands();
      }
      return instance;
   }

   public void syncAll(Iterable<VirtualShop> shops) {
      this.unregisterAll();
      for (VirtualShop shop : shops) {
         this.syncShop(shop);
      }
   }

   public void syncShop(VirtualShop shop) {
      this.unregisterShop(shop);
      for (String alias : shop.aliases()) {
         this.register(alias, shop.shopId());
      }
   }

   public void unregisterShop(VirtualShop shop) {
      ArrayList<String> toRemove = new ArrayList<>();
      for (Map.Entry<String, ShopAliasCommand> entry : this.registered.entrySet()) {
         if (entry.getValue().shopId.equalsIgnoreCase(shop.shopId())) {
            toRemove.add(entry.getKey());
         }
      }
      CommandMap commandMap = resolveCommandMap();
      for (String alias : toRemove) {
         ShopAliasCommand command = this.registered.remove(alias);
         if (command != null) {
            command.unregisterFromMap(commandMap);
         }
      }
   }

   public void unregisterAll() {
      CommandMap commandMap = resolveCommandMap();
      for (ShopAliasCommand command : this.registered.values()) {
         command.unregisterFromMap(commandMap);
      }
      this.registered.clear();
   }

   private void register(String alias, String shopId) {
      if (alias == null || alias.isBlank()) {
         return;
      }
      String key = alias.toLowerCase(Locale.ROOT).replace("/", "");
      if (key.isBlank() || this.registered.containsKey(key)) {
         return;
      }
      CommandMap commandMap = resolveCommandMap();
      if (commandMap == null) {
         return;
      }
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      ShopAliasCommand command = new ShopAliasCommand(key, shopId, plugin);
      commandMap.register("opendonut", command);
      this.registered.put(key, command);
   }

   private static CommandMap resolveCommandMap() {
      try {
         Field field = Bukkit.getServer().getClass().getDeclaredField("commandMap");
         field.setAccessible(true);
         return (CommandMap) field.get(Bukkit.getServer());
      } catch (ReflectiveOperationException exception) {
         DonutSMPCore plugin = DonutSMPCore.getInstance();
         if (plugin != null) {
            plugin.getLogger().warning("[Shop] Could not access command map: " + exception.getMessage());
         }
         return null;
      }
   }

   private static final class ShopAliasCommand extends Command implements PluginIdentifiableCommand {
      private final String shopId;
      private final Plugin plugin;

      private ShopAliasCommand(String name, String shopId, Plugin plugin) {
         super(name);
         this.shopId = shopId;
         this.plugin = plugin;
         this.setDescription("Open shop " + shopId);
      }

      @Override
      public boolean execute(CommandSender sender, String label, String[] args) {
         if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
         }
         VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
         if (shop == null) {
            player.sendMessage("Unknown shop.");
            return true;
         }
         VirtualShopMenu.open(player, shop, 1, VirtualShopMenu.ViewMode.NORMAL, null);
         return true;
      }

      @Override
      public Plugin getPlugin() {
         return this.plugin;
      }

      private void unregisterFromMap(CommandMap commandMap) {
         if (commandMap == null) {
            return;
         }
         if (this.unregister(commandMap)) {
            return;
         }
         try {
            Field field = SimpleCommandMap.class.getDeclaredField("knownCommands");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<String, Command> knownCommands = (Map<String, Command>) field.get(commandMap);
            knownCommands.entrySet().removeIf(entry -> entry.getValue() == this);
         } catch (ReflectiveOperationException ignored) {
         }
      }
   }
}
