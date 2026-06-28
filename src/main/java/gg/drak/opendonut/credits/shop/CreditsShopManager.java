package gg.drak.opendonut.credits.shop;

import gg.drak.opendonut.credits.CreditsManager;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.CommandEntry;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.PackageEntry;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.TagShopEntry;
import gg.drak.opendonut.tags.TagManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class CreditsShopManager {
   private static CreditsShopManager instance;

   private final CreditsShopRepository repository;
   private final Map<String, TagShopEntry> tagEntries = new ConcurrentHashMap<>();
   private final Map<String, PackageEntry> packages = new ConcurrentHashMap<>();
   private final Map<String, List<CommandEntry>> packageCommands = new ConcurrentHashMap<>();

   public CreditsShopManager(CreditsShopRepository repository) {
      this.repository = repository;
      instance = this;
      this.reloadFromDatabase();
   }

   public static CreditsShopManager getInstance() {
      return instance;
   }

   public void reloadFromDatabase() {
      this.tagEntries.clear();
      this.tagEntries.putAll(this.repository.loadAllTagEntries());
      this.packages.clear();
      for (PackageEntry entry : this.repository.loadAllPackages()) {
         this.packages.put(entry.packageId(), entry);
      }
      this.packageCommands.clear();
   }

   public List<TagShopEntry> getEnabledTagsForSale() {
      TagManager tagManager = TagManager.getInstance();
      if (tagManager == null) {
         return List.of();
      }

      ArrayList<TagShopEntry> enabled = new ArrayList<>();
      for (String tagId : tagManager.getAllTagIds()) {
         TagShopEntry entry = this.tagEntries.get(tagId);
         if (entry != null && entry.enabled()) {
            enabled.add(entry);
         }
      }
      enabled.sort(Comparator.comparing(TagShopEntry::tagId));
      return enabled;
   }

   public List<PackageEntry> getEnabledPackages() {
      return this.packages.values().stream()
         .filter(PackageEntry::enabled)
         .sorted(Comparator.comparingInt(PackageEntry::sortOrder).thenComparing(PackageEntry::packageId))
         .toList();
   }

   public List<PackageEntry> getAllPackages() {
      return this.packages.values().stream()
         .sorted(Comparator.comparingInt(PackageEntry::sortOrder).thenComparing(PackageEntry::packageId))
         .toList();
   }

   public TagShopEntry getTagEntry(String tagId) {
      return this.tagEntries.get(tagId);
   }

   public PackageEntry getPackage(String packageId) {
      return this.packages.get(packageId);
   }

   public List<CommandEntry> getCommands(String packageId) {
      return this.packageCommands.computeIfAbsent(packageId, this.repository::loadCommands);
   }

   public void refreshCommands(String packageId) {
      this.packageCommands.put(packageId, this.repository.loadCommands(packageId));
   }

   public boolean setTagEnabled(String tagId, boolean enabled) {
      TagShopEntry current = this.tagEntries.get(tagId);
      long price = current == null ? 0L : current.price();
      if (!this.repository.saveTagEntry(tagId, enabled, price)) {
         return false;
      }
      this.tagEntries.put(tagId, new TagShopEntry(tagId, enabled, price));
      return true;
   }

   public boolean setTagPrice(String tagId, long price) {
      if (price < 0L) {
         return false;
      }
      TagShopEntry current = this.tagEntries.get(tagId);
      boolean enabled = current != null && current.enabled();
      if (!this.repository.saveTagEntry(tagId, enabled, price)) {
         return false;
      }
      this.tagEntries.put(tagId, new TagShopEntry(tagId, enabled, price));
      return true;
   }

   public boolean createPackage(String packageId, String displayName) {
      if (!packageId.matches("[a-z0-9_-]+")) {
         return false;
      }
      if (!this.repository.createPackage(packageId, displayName)) {
         return false;
      }
      PackageEntry entry = new PackageEntry(packageId, displayName, 0L, false, this.packages.size());
      this.packages.put(packageId, entry);
      return true;
   }

   public boolean setPackageEnabled(String packageId, boolean enabled) {
      PackageEntry current = this.packages.get(packageId);
      if (current == null) {
         return false;
      }
      PackageEntry updated = new PackageEntry(packageId, current.displayName(), current.price(), enabled, current.sortOrder());
      if (!this.repository.savePackage(updated)) {
         return false;
      }
      this.packages.put(packageId, updated);
      return true;
   }

   public boolean setPackagePrice(String packageId, long price) {
      if (price < 0L) {
         return false;
      }
      PackageEntry current = this.packages.get(packageId);
      if (current == null) {
         return false;
      }
      PackageEntry updated = new PackageEntry(packageId, current.displayName(), price, current.enabled(), current.sortOrder());
      if (!this.repository.savePackage(updated)) {
         return false;
      }
      this.packages.put(packageId, updated);
      return true;
   }

   public boolean addCommand(String packageId, String command) {
      List<CommandEntry> commands = this.getCommands(packageId);
      int nextPriority = commands.isEmpty() ? 0 : commands.get(commands.size() - 1).priority() + 1;
      if (!this.repository.addCommand(packageId, nextPriority, command)) {
         return false;
      }
      this.refreshCommands(packageId);
      return true;
   }

   public boolean swapCommandPriority(String packageId, int commandId, boolean increase) {
      List<CommandEntry> commands = new ArrayList<>(this.getCommands(packageId));
      int index = -1;
      for (int i = 0; i < commands.size(); i++) {
         if (commands.get(i).id() == commandId) {
            index = i;
            break;
         }
      }
      if (index < 0) {
         return false;
      }

      int swapIndex = increase ? index - 1 : index + 1;
      if (swapIndex < 0 || swapIndex >= commands.size()) {
         return false;
      }

      CommandEntry current = commands.get(index);
      CommandEntry other = commands.get(swapIndex);
      if (!this.repository.updateCommandPriority(current.id(), other.priority())) {
         return false;
      }
      if (!this.repository.updateCommandPriority(other.id(), current.priority())) {
         return false;
      }
      this.refreshCommands(packageId);
      return true;
   }

   public boolean deleteCommand(int commandId, String packageId) {
      if (!this.repository.deleteCommand(commandId)) {
         return false;
      }
      this.refreshCommands(packageId);
      return true;
   }

   public enum PurchaseResult {
      SUCCESS,
      ALREADY_OWNED,
      INSUFFICIENT,
      NOT_FOR_SALE,
      NOT_FOUND,
      FAILED
   }

   public PurchaseResult purchaseTag(Player player, String tagId) {
      TagManager tagManager = TagManager.getInstance();
      if (tagManager == null || !tagManager.tagExists(tagId)) {
         return PurchaseResult.NOT_FOUND;
      }

      TagShopEntry entry = this.tagEntries.get(tagId);
      if (entry == null || !entry.enabled()) {
         return PurchaseResult.NOT_FOR_SALE;
      }

      if (tagManager.hasTagAccess(player, tagId)) {
         return PurchaseResult.ALREADY_OWNED;
      }

      CreditsManager creditsManager = CreditsManager.getInstance();
      if (creditsManager.getBalance(player) < entry.price()) {
         return PurchaseResult.INSUFFICIENT;
      }

      if (!creditsManager.withdrawIfEnough(player.getUniqueId(), player.getName(), entry.price())) {
         return PurchaseResult.INSUFFICIENT;
      }

      int grantResult = tagManager.grantTag(player.getUniqueId(), tagId);
      if (grantResult != 1) {
         creditsManager.addCredits(player.getUniqueId(), player.getName(), entry.price());
         return PurchaseResult.FAILED;
      }
      return PurchaseResult.SUCCESS;
   }

   public PurchaseResult purchasePackage(Player player, String packageId) {
      PackageEntry entry = this.packages.get(packageId);
      if (entry == null) {
         return PurchaseResult.NOT_FOUND;
      }
      if (!entry.enabled()) {
         return PurchaseResult.NOT_FOR_SALE;
      }

      CreditsManager creditsManager = CreditsManager.getInstance();
      if (creditsManager.getBalance(player) < entry.price()) {
         return PurchaseResult.INSUFFICIENT;
      }

      if (!creditsManager.withdrawIfEnough(player.getUniqueId(), player.getName(), entry.price())) {
         return PurchaseResult.INSUFFICIENT;
      }

      List<CommandEntry> commands = this.getCommands(packageId);
      for (CommandEntry commandEntry : commands) {
         String command = commandEntry.command()
            .replace("%player%", player.getName())
            .replace("{player}", player.getName());
         if (command.startsWith("/")) {
            command = command.substring(1);
         }
         Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
      }
      return PurchaseResult.SUCCESS;
   }

   public static String normalizePackageId(String input) {
      return input.toLowerCase(Locale.ROOT).replace(' ', '-');
   }
}
