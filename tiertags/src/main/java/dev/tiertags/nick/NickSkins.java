package dev.tiertags.nick;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import dev.tiertags.TierTags;
import dev.tiertags.data.TierCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Skins for nicks: a player nicked as ItzRealMe is drawn with ItzRealMe's real skin.
 * The nick's profile (with its skin) is fetched from Mojang once, then the game loads the
 * skin like it does for any player in the tab list.
 */
public final class NickSkins {
    private static final long RETRY_MS = 5 * 60 * 1000L;

    /** lowercase nick -> a PlayerInfo for the nick's real account, used only for its skin */
    private static final Map<String, PlayerInfo> INFOS = new ConcurrentHashMap<>();
    /** lowercase nick -> when we started (or last failed) fetching it */
    private static final Map<String, Long> STARTED = new ConcurrentHashMap<>();
    /** Guards against loops (A nicked as B and B nicked as A). */
    private static final ThreadLocal<Boolean> RESOLVING = ThreadLocal.withInitial(() -> false);

    /** The nick's skin, or null while it's still loading (or the name has no account). */
    @Nullable
    public static PlayerSkin skinFor(String nick) {
        String key = nick.toLowerCase(Locale.ROOT);
        PlayerInfo info = INFOS.get(key);
        if (info == null) {
            start(nick, key);
            return null;
        }
        if (RESOLVING.get()) return null;
        RESOLVING.set(true);
        try {
            return info.getSkin();
        } finally {
            RESOLVING.set(false);
        }
    }

    private static void start(String nick, String key) {
        long now = System.currentTimeMillis();
        Long started = STARTED.get(key);
        if (started != null && now - started < RETRY_MS) return; // loading, or failed recently
        STARTED.put(key, now);

        TierCache.lookupUuid(nick)
                .thenApplyAsync(uuid -> uuid.map(id -> {
                    ProfileResult result = Minecraft.getInstance().services().sessionService().fetchProfile(id, true);
                    return result == null ? null : result.profile();
                }))
                .exceptionally(e -> {
                    TierTags.LOGGER.warn("Couldn't load the skin for nick {}: {}", nick, e.toString());
                    return Optional.empty();
                })
                .thenAccept(profile -> {
                    if (profile.isEmpty()) {
                        STARTED.put(key, System.currentTimeMillis()); // try again in a few minutes
                        return;
                    }
                    GameProfile p = profile.get();
                    // PlayerInfo starts the skin download; create it on the game thread
                    Minecraft.getInstance().execute(() -> INFOS.put(key, new PlayerInfo(p, false)));
                });
    }

    /** Forget loaded skins (e.g. after "Refresh all tiers"). */
    public static void clear() {
        INFOS.clear();
        STARTED.clear();
    }

    private NickSkins() {
    }
}
