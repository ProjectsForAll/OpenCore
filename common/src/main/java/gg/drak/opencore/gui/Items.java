package gg.drak.opencore.gui;

import gg.drak.opencore.config.Lang;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.util.Skins;
import gg.drak.opencore.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;

/** Fluent construction of menu items with non-italic, colour-coded names and lore. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class Items {
    private final ItemStack item;

    public static Items of(Material material) {
        return new Items(new ItemStack(material == null || material.isAir() ? Material.STONE : material));
    }

    public static Items of(ItemStack base) {
        return new Items(base.clone());
    }

    /**
     * A player head for {@code uuid}, carrying skin textures whenever they are known so the
     * server does not look them up with Mojang. Without them the head shows the default
     * skin until {@link Menu} redraws it with the textures {@link Skins} fetches.
     */
    public static Items head(UUID uuid, String name) {
        Items items = of(Material.PLAYER_HEAD);
        Compat.editMeta(items.item, SkullMeta.class, meta -> meta.setOwnerProfile(profile(uuid, name)));
        return items;
    }

    /**
     * An online player's own profile when it has textures (premium accounts, skin
     * plugins), otherwise a profile given the textures {@link Skins} has cached, if any.
     * Bedrock players without known textures get {@link Skins#DEFAULT_SKIN}, since Mojang
     * cannot resolve a Floodgate UUID.
     */
    public static PlayerProfile profile(UUID uuid, String name) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            PlayerProfile own = Compat.playerProfile(online);
            if (!own.getTextures().isEmpty()) {
                Skins.remember(own);
                return own;
            }
            name = online.getName();
        } else if (name == null) {
            name = Bukkit.getOfflinePlayer(uuid).getName();
        }
        PlayerProfile profile = Bukkit.createPlayerProfile(uuid, name);
        String skin = Skins.cached(uuid);
        if (skin != null) {
            Skins.apply(profile, skin);
        } else if (Skins.bedrock(uuid)) {
            Skins.apply(profile, Skins.DEFAULT_SKIN);
        }
        return profile;
    }

    public static Items head(OfflinePlayer player) {
        return head(player.getUniqueId(), player.getName());
    }

    /**
     * Reads a menu item definition:
     * {@code material}, {@code name}, {@code lore} (or {@code lores}), {@code amount},
     * {@code glow}, {@code leather-color} (hex without #).
     */
    public static Items from(ConfigurationSection section, Object... placeholders) {
        if (section == null) {
            return of(Material.BARRIER).name(Lang.text("menus.common.missing-item"));
        }
        Material material = material(section.getString("material"), Material.STONE);
        Items items = of(material)
                .name(Messages.apply(Layouts.text(section, "name", ""), placeholders))
                .lore(apply(section.isList("lore") ? section.getStringList("lore") : section.getStringList("lores"), placeholders))
                .amount(Layouts.number(section, "amount", 1));
        if (Layouts.flag(section, "glow", false)) {
            items.glow();
        }
        String leather = section.getString("leather-color");
        if (leather != null && !leather.isBlank()) {
            try {
                Color color = Color.fromRGB(Integer.parseInt(leather.replaceFirst("^&?#", ""), 16));
                Compat.editMeta(items.item, LeatherArmorMeta.class, meta -> meta.setColor(color));
            } catch (NumberFormatException ignored) {
                // An unreadable colour leaves the default leather colour.
            }
        }
        return items.hideAttributes();
    }

    public static Material material(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material material = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
        return material == null || !material.isItem() ? fallback : material;
    }

    public static List<String> apply(List<String> lines, Object... placeholders) {
        List<String> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            out.add(Messages.apply(line, placeholders));
        }
        return out;
    }

    public Items name(String name) {
        if (name != null) {
            Compat.editMeta(item, meta -> meta.setDisplayName(Text.itemLegacy(name)));
        }
        return this;
    }

    public Items lore(List<String> lines) {
        if (lines != null) {
            Compat.editMeta(item, meta -> meta.setLore(Text.itemLegacyLines(lines)));
        }
        return this;
    }

    public Items lore(String... lines) {
        return lore(List.of(lines));
    }

    public Items addLore(List<String> lines) {
        Compat.editMeta(item, meta -> {
            List<String> current = meta.getLore() == null ? new ArrayList<>() : new ArrayList<>(meta.getLore());
            current.addAll(Text.itemLegacyLines(lines));
            meta.setLore(current);
        });
        return this;
    }

    public Items amount(int amount) {
        item.setAmount(Math.max(1, Math.min(amount, item.getMaxStackSize())));
        return this;
    }

    public Items glow() {
        Compat.editMeta(item, Compat::glint);
        return this;
    }

    public Items hideAttributes() {
        Compat.editMeta(item, meta -> meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES));
        return this;
    }

    public ItemStack build() {
        return item.clone();
    }

    // ---- common menu chrome -------------------------------------------------------------

    public static ItemStack filler(Material material) {
        ItemStack pane = new ItemStack(material);
        Compat.editMeta(pane, Compat::hideTooltip);
        return pane;
    }

    public static ItemStack blackPane() {
        return filler(Material.BLACK_STAINED_GLASS_PANE);
    }

    public static ItemStack grayPane() {
        return filler(Material.GRAY_STAINED_GLASS_PANE);
    }

    public static ItemStack back() {
        return of(Material.ARROW).name(Lang.text("menus.common.back.name")).lore(Lang.lines("menus.common.back.lore")).build();
    }

    public static ItemStack previousPage(int page) {
        return of(Material.ARROW).name(Lang.text("menus.common.previous-page.name"))
                .lore(Lang.lines("menus.common.previous-page.lore", "page", page)).build();
    }

    public static ItemStack nextPage(int page) {
        return of(Material.ARROW).name(Lang.text("menus.common.next-page.name"))
                .lore(Lang.lines("menus.common.next-page.lore", "page", page)).build();
    }

    /** The close button every menu uses. */
    public static ItemStack close() {
        return of(Material.BARRIER).name(Lang.text("menus.common.close.name")).lore(Lang.lines("menus.common.close.lore")).build();
    }
}
