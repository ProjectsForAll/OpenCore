package gg.drak.opendonut.menu;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Loads a multi-page YAML info menu ({@code store.yml}, {@code guide.yml}, etc.).
 */
public final class YamlMenuConfig {
   public static final String MAIN_MENU = "main";

   private final JavaPlugin plugin;
   private final String resourcePath;
   private final File file;
   private FileConfiguration config;
   private String defaultUrl = "";
   private String urlClickText = "#38C1FCClick here to open the store";
   private String urlHoverText = "#AAAAAAOpens in your browser";
   private Map<String, YamlMenuPage> pages = Collections.emptyMap();

   public YamlMenuConfig(JavaPlugin plugin, String fileName) {
      this.plugin = plugin;
      this.resourcePath = fileName;
      this.file = new File(plugin.getDataFolder(), fileName);
      this.reload();
   }

   public void reload() {
      if (!this.file.exists()) {
         this.plugin.saveResource(this.resourcePath, false);
      }
      this.config = YamlConfiguration.loadConfiguration(this.file);
      this.defaultUrl = this.config.getString("store-url", this.config.getString("url", ""));
      this.urlClickText = this.config.getString("url-click-text", this.urlClickText);
      this.urlHoverText = this.config.getString("url-hover-text", this.urlHoverText);

      LinkedHashMap<String, YamlMenuPage> loaded = new LinkedHashMap<>();
      loaded.put(
         MAIN_MENU,
         this.parsePage(
            MAIN_MENU,
            this.config.getString("title", "Menu"),
            this.config.getInt("size", 27),
            this.config.getConfigurationSection("items")
         )
      );

      ConfigurationSection menus = this.config.getConfigurationSection("menus");
      if (menus != null) {
         for (String menuId : menus.getKeys(false)) {
            ConfigurationSection section = menus.getConfigurationSection(menuId);
            if (section == null) {
               continue;
            }
            loaded.put(
               menuId.toLowerCase(Locale.ROOT),
               this.parsePage(
                  menuId.toLowerCase(Locale.ROOT),
                  section.getString("title", menuId),
                  section.getInt("size", 27),
                  section.getConfigurationSection("items")
               )
            );
         }
      }

      this.pages = Collections.unmodifiableMap(loaded);
   }

   public YamlMenuPage getPage(String menuId) {
      if (menuId == null || menuId.isBlank()) {
         return this.pages.get(MAIN_MENU);
      }
      return this.pages.getOrDefault(menuId.toLowerCase(Locale.ROOT), this.pages.get(MAIN_MENU));
   }

   public String getDefaultUrl() {
      return this.defaultUrl == null ? "" : this.defaultUrl;
   }

   public String getUrlClickText() {
      return this.urlClickText;
   }

   public String getUrlHoverText() {
      return this.urlHoverText;
   }

   public File getFile() {
      return this.file;
   }

   private YamlMenuPage parsePage(String id, String title, int size, ConfigurationSection itemsSection) {
      LinkedHashMap<String, YamlMenuItem> items = new LinkedHashMap<>();
      if (itemsSection != null) {
         for (String key : itemsSection.getKeys(false)) {
            ConfigurationSection section = itemsSection.getConfigurationSection(key);
            if (section == null) {
               continue;
            }
            List<String> lore = section.getStringList("lore");
            List<String> messages = section.getStringList("messages");
            if (messages.isEmpty() && section.isString("message")) {
               messages = List.of(section.getString("message", ""));
            }
            items.put(
               key,
               new YamlMenuItem(
                  key,
                  section.getString("material", "STONE"),
                  section.getInt("slot", 0),
                  Math.max(1, section.getInt("amount", 1)),
                  section.getString("name", key),
                  lore == null ? List.of() : List.copyOf(lore),
                  section.getString("leather-color"),
                  section.getString("action", "none"),
                  section.getString("menu"),
                  section.getString("url"),
                  section.getString("command"),
                  section.getString("message"),
                  messages == null ? List.of() : List.copyOf(messages)
               )
            );
         }
      }
      int normalizedSize = Math.max(9, Math.min(54, size));
      if (normalizedSize % 9 != 0) {
         normalizedSize = 27;
      }
      return new YamlMenuPage(id, title == null ? id : title, normalizedSize, items);
   }

   public static YamlMenuConfig loadStore(JavaPlugin plugin) {
      return new YamlMenuConfig(plugin, "store.yml");
   }

   public static YamlMenuConfig loadGuide(JavaPlugin plugin) {
      return new YamlMenuConfig(plugin, "guide.yml");
   }
}
