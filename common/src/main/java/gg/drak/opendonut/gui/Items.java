package gg.drak.opendonut.gui;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import gg.drak.opendonut.config.Messages;
import gg.drak.opendonut.util.Skins;
import gg.drak.opendonut.util.Text;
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
        items.item.editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(profile(uuid, name)));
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
            PlayerProfile own = online.getPlayerProfile();
            if (own.hasTextures()) {
                Skins.remember(own);
                return own;
            }
            name = online.getName();
        } else if (name == null) {
            name = Bukkit.getOfflinePlayer(uuid).getName();
        }
        PlayerProfile profile = Bukkit.createProfile(uuid, name);
        ProfileProperty textures = Skins.cached(uuid);
        if (textures != null) {
            profile.setProperty(textures);
        } else if (Skins.bedrock(uuid)) {
            profile.setProperty(Skins.DEFAULT_SKIN);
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
            return of(Material.BARRIER).name("&cMissing menu item");
        }
        Material material = material(section.getString("material"), Material.STONE);
        Items items = of(material)
                .name(Messages.apply(section.getString("name", ""), placeholders))
                .lore(apply(section.isList("lore") ? section.getStringList("lore") : section.getStringList("lores"), placeholders))
                .amount(section.getInt("amount", 1));
        if (section.getBoolean("glow", false)) {
            items.glow();
        }
        String leather = section.getString("leather-color");
        if (leather != null && !leather.isBlank()) {
            try {
                Color color = Color.fromRGB(Integer.parseInt(leather.replace("#", ""), 16));
                items.item.editMeta(LeatherArmorMeta.class, meta -> meta.setColor(color));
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
            item.editMeta(meta -> meta.displayName(Text.item(name)));
        }
        return this;
    }

    public Items lore(List<String> lines) {
        if (lines != null) {
            item.editMeta(meta -> meta.lore(Text.itemLines(lines)));
        }
        return this;
    }

    public Items lore(String... lines) {
        return lore(List.of(lines));
    }

    public Items addLore(List<String> lines) {
        item.editMeta(meta -> {
            List<net.kyori.adventure.text.Component> current = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            current.addAll(Text.itemLines(lines));
            meta.lore(current);
        });
        return this;
    }

    public Items amount(int amount) {
        item.setAmount(Math.max(1, Math.min(amount, item.getMaxStackSize())));
        return this;
    }

    public Items glow() {
        item.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
        return this;
    }

    public Items hideAttributes() {
        item.editMeta(meta -> meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES));
        return this;
    }

    public ItemStack build() {
        return item.clone();
    }

    // ---- common menu chrome -------------------------------------------------------------

    public static ItemStack filler(Material material) {
        ItemStack pane = new ItemStack(material);
        pane.editMeta(meta -> meta.setHideTooltip(true));
        return pane;
    }

    public static ItemStack blackPane() {
        return filler(Material.BLACK_STAINED_GLASS_PANE);
    }

    public static ItemStack grayPane() {
        return filler(Material.GRAY_STAINED_GLASS_PANE);
    }

    public static ItemStack back() {
        return of(Material.ARROW).name("#00FC88ʙᴀᴄᴋ").lore("#FFFFFFClick to go back").build();
    }

    public static ItemStack previousPage(int page) {
        return of(Material.ARROW).name("#00FC88ᴘʀᴇᴠɪᴏᴜѕ ᴘᴀɢᴇ").lore("#AAAAAAPage " + page).build();
    }

    public static ItemStack nextPage(int page) {
        return of(Material.ARROW).name("#00FC88ɴᴇxᴛ ᴘᴀɢᴇ").lore("#AAAAAAPage " + page).build();
    }

    /** The close button every menu uses. */
    public static ItemStack close() {
        return of(Material.BARRIER).name("&c&lClose").lore("&7Close this GUI.").build();
    }
}
