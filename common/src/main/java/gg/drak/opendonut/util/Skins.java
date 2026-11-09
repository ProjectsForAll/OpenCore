package gg.drak.opendonut.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.drak.opendonut.OpenDonut;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import lombok.experimental.UtilityClass;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;

/**
 * Skin textures for player heads, looked up from community profile mirrors
 * (<a href="https://playerdb.co">playerdb.co</a>, then
 * <a href="https://api.minetools.eu">minetools.eu</a>) instead of Mojang's session server.
 * Bedrock players joining through Geyser/Floodgate have no Java account, so their skins
 * come from the <a href="https://api.geysermc.org">GeyserMC global API</a>, keyed by XUID.
 *
 * <p>Skins are kept as their texture URL, which is what Bukkit's {@link PlayerTextures}
 * takes. A head whose profile already carries a skin is drawn as is, so
 * the server never resolves it against Mojang. Results are kept in memory: found textures
 * for {@link #TTL}, misses for {@link #RETRY}.
 *
 * <p>Works without Mojang accounts and without internet:
 * <ul>
 *   <li>Offline-mode UUIDs (version 3, derived from the name) mean nothing to the mirrors,
 *       so those players are looked up by name, which finds the premium account's skin if
 *       one exists under that name.</li>
 *   <li>When no mirror can be reached at all, every lookup is skipped for {@link #RETRY},
 *       so a server without internet makes one failed attempt per window, not one per
 *       head. Heads then show the default skin.</li>
 *   <li>{@code skins.lookup: false} in {@code config.yml} turns requests off entirely.</li>
 * </ul>
 * Nothing here blocks the main thread; menus draw immediately and redraw once a lookup lands.
 */
@UtilityClass
public class Skins {
    private static final Duration TTL = Duration.ofHours(6);
    private static final Duration RETRY = Duration.ofMinutes(10);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /**
     * The default Steve skin, given to Bedrock heads whose skin is not known (yet). A head
     * without textures gets resolved against Mojang, which has no profile for a Floodgate
     * UUID and rate-limits the server for asking.
     */
    public static final String DEFAULT_SKIN = "http://textures.minecraft.net/texture/"
            + "31f477eb1a7beee631c2ca64d06f8f68fa93a3386d04452ab27f43acdf1b60cb";

    private static final Map<UUID, Entry> cache = new ConcurrentHashMap<>();
    private static final Map<UUID, CompletableFuture<String>> pending = new ConcurrentHashMap<>();
    /** Until when every lookup is skipped, after no mirror could be reached. */
    private static volatile long unreachableUntil;

    private record Entry(String textures, long expires) {
    }

    /** A mirror reply: the textures if found, and whether the mirror answered at all. */
    private record Reply(String textures, boolean reached) {
        static final Reply UNREACHABLE = new Reply(null, false);
        static final Reply NOT_FOUND = new Reply(null, true);
    }

    /** The cached skin URL for {@code uuid}, or null when unknown or expired. Never blocks. */
    public static String cached(UUID uuid) {
        Entry entry = uuid == null ? null : cache.get(uuid);
        return entry == null || entry.expires() < System.currentTimeMillis() ? null : entry.textures();
    }

    /** Stores the skin of a profile that already has one, such as an online player's. */
    public static void remember(PlayerProfile profile) {
        String skin = skin(profile);
        if (skin != null && profile.getUniqueId() != null) {
            cache.put(profile.getUniqueId(), new Entry(skin, System.currentTimeMillis() + TTL.toMillis()));
        }
    }

    /** The skin URL a profile carries, or null when it has none. */
    public static String skin(PlayerProfile profile) {
        URL skin = profile == null ? null : profile.getTextures().getSkin();
        return skin == null ? null : skin.toString();
    }

    /** Gives {@code profile} the skin at {@code url}; an unusable URL leaves it unchanged. */
    public static void apply(PlayerProfile profile, String url) {
        if (url == null) {
            return;
        }
        try {
            PlayerTextures textures = profile.getTextures();
            textures.setSkin(new URL(url));
            profile.setTextures(textures);
        } catch (MalformedURLException | IllegalArgumentException ignored) {
            // Mirrors only hand out textures.minecraft.net URLs; anything else is skipped.
        }
    }

    /** Whether a lookup for this player would make a request now. */
    public static boolean wouldLookUp(UUID uuid, String name) {
        long now = System.currentTimeMillis();
        if (uuid == null || !enabled() || (!bedrock(uuid) && now < unreachableUntil)) {
            return false;
        }
        if (offline(uuid) && !validName(name)) {
            return false;
        }
        Entry entry = cache.get(uuid);
        return entry == null || entry.expires() < now;
    }

    /**
     * Looks up the textures for a player off the main thread. Completes with null when no
     * mirror has them or none can be reached; concurrent calls for one player share a request.
     */
    public static CompletableFuture<String> lookup(UUID uuid, String name) {
        String known = cached(uuid);
        if (known != null || !wouldLookUp(uuid, name)) {
            return CompletableFuture.completedFuture(known);
        }
        CompletableFuture<String> future = new CompletableFuture<>();
        CompletableFuture<String> running = pending.putIfAbsent(uuid, future);
        if (running != null) {
            return running;
        }
        boolean bedrock = bedrock(uuid);
        CompletableFuture<Reply> request;
        if (bedrock) {
            request = geyser(uuid.getLeastSignificantBits());
        } else {
            boolean byName = offline(uuid);
            String key = byName ? encode(name) : uuid.toString().replace("-", "");
            request = playerDb(key)
                    .thenCompose(reply -> reply.textures() != null ? CompletableFuture.completedFuture(reply)
                            : minetools(key, byName).thenApply(next -> next.reached() || reply.reached()
                                    ? new Reply(next.textures(), true) : Reply.UNREACHABLE));
        }
        request.whenComplete((reply, error) -> {
            Reply result = reply == null ? Reply.UNREACHABLE : reply;
            long now = System.currentTimeMillis();
            // An unreachable GeyserMC API says nothing about the Java mirrors; the
            // per-player retry entry below already spaces out Bedrock requests.
            if (!result.reached() && !bedrock) {
                unreachableUntil = now + RETRY.toMillis();
            }
            long ttl = result.textures() != null ? TTL.toMillis() : RETRY.toMillis();
            cache.put(uuid, new Entry(result.textures(), now + ttl));
            pending.remove(uuid);
            future.complete(result.textures());
        });
        return future;
    }

    /** {@code key} is an undashed UUID or a player name; playerdb accepts either. */
    private static CompletableFuture<Reply> playerDb(String key) {
        return get("https://playerdb.co/api/player/minecraft/" + key).thenApply(reply -> {
            if (reply == null) {
                return Reply.UNREACHABLE;
            }
            JsonObject data = reply.has("data") && reply.get("data").isJsonObject() ? reply.getAsJsonObject("data") : null;
            JsonObject player = data != null && data.has("player") && data.get("player").isJsonObject()
                    ? data.getAsJsonObject("player") : null;
            return new Reply(player == null ? null : textures(player.getAsJsonArray("properties")), true);
        });
    }

    /**
     * Geyser uploads each Bedrock player's skin, converted and signed, to its global API
     * under their XUID. An empty object means the player has no skin there.
     */
    private static CompletableFuture<Reply> geyser(long xuid) {
        return get("https://api.geysermc.org/v2/skin/" + xuid).thenApply(reply -> {
            if (reply == null) {
                return Reply.UNREACHABLE;
            }
            if (!reply.has("value") || reply.get("value").isJsonNull()) {
                return Reply.NOT_FOUND;
            }
            return new Reply(skinUrl(reply.get("value").getAsString()), true);
        });
    }

    /** minetools only takes UUIDs for profiles, so a name is resolved to one first. */
    private static CompletableFuture<Reply> minetools(String key, boolean byName) {
        CompletableFuture<String> id = !byName ? CompletableFuture.completedFuture(key)
                : get("https://api.minetools.eu/uuid/" + key).thenApply(reply -> reply == null ? null
                        : reply.has("id") && !reply.get("id").isJsonNull() ? reply.get("id").getAsString() : "");
        return id.thenCompose(uuid -> {
            if (uuid == null) {
                return CompletableFuture.completedFuture(Reply.UNREACHABLE);
            }
            if (uuid.isEmpty()) {
                return CompletableFuture.completedFuture(Reply.NOT_FOUND);
            }
            return get("https://api.minetools.eu/profile/" + uuid).thenApply(reply -> reply == null ? Reply.UNREACHABLE
                    : new Reply(reply.has("raw") && reply.get("raw").isJsonObject()
                    ? textures(reply.getAsJsonObject("raw").getAsJsonArray("properties")) : null, true));
        });
    }

    /**
     * The parsed JSON reply, an empty object when the mirror answered but had nothing
     * usable (such as a 404), or null when it could not be reached.
     */
    private static CompletableFuture<JsonObject> get(String url) {
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("User-Agent", "OpenDonut")
                    .GET()
                    .build();
        } catch (IllegalArgumentException exception) {
            return CompletableFuture.completedFuture(new JsonObject());
        }
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() >= 500) {
                        return (JsonObject) null;
                    }
                    try {
                        JsonElement body = JsonParser.parseString(response.body());
                        return body.isJsonObject() ? body.getAsJsonObject() : new JsonObject();
                    } catch (RuntimeException malformed) {
                        return new JsonObject();
                    }
                })
                .exceptionally(error -> null);
    }

    private static String textures(JsonArray properties) {
        if (properties == null) {
            return null;
        }
        for (JsonElement element : properties) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject property = element.getAsJsonObject();
            if (property.has("name") && "textures".equals(property.get("name").getAsString()) && property.has("value")) {
                return skinUrl(property.get("value").getAsString());
            }
        }
        return null;
    }

    /**
     * The skin URL inside a base64 {@code textures} property value
     * ({@code {"textures":{"SKIN":{"url":...}}}}), or null when it has none.
     */
    private static String skinUrl(String value) {
        try {
            JsonElement decoded = JsonParser.parseString(new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8));
            JsonObject textures = decoded.isJsonObject() && decoded.getAsJsonObject().has("textures")
                    ? decoded.getAsJsonObject().getAsJsonObject("textures") : null;
            JsonObject skin = textures != null && textures.has("SKIN") ? textures.getAsJsonObject("SKIN") : null;
            return skin != null && skin.has("url") ? skin.get("url").getAsString() : null;
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    /**
     * Floodgate gives Bedrock players the UUID {@code 00000000-0000-0000-xxxx-xxxxxxxxxxxx},
     * whose low 64 bits are the player's XUID.
     */
    public static boolean bedrock(UUID uuid) {
        return uuid != null && uuid.getMostSignificantBits() == 0 && uuid.getLeastSignificantBits() != 0;
    }

    /** Whether {@code profile} carries {@link #DEFAULT_SKIN} rather than the player's own skin. */
    public static boolean placeholder(PlayerProfile profile) {
        return DEFAULT_SKIN.equals(skin(profile));
    }

    /** Offline-mode servers hand out version 3 UUIDs; Mojang accounts are version 4. */
    private static boolean offline(UUID uuid) {
        return uuid.version() != 4 && !bedrock(uuid);
    }

    private static boolean validName(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{1,16}");
    }

    private static String encode(String name) {
        return URLEncoder.encode(name, StandardCharsets.UTF_8);
    }

    private static boolean enabled() {
        OpenDonut plugin = OpenDonut.getInstance();
        return plugin == null || plugin.getConf() == null || plugin.getConf().bool("skins.lookup", true);
    }
}
