package dev.tiertags.nick;

import dev.tiertags.config.TierTagsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client-side nicks: show a player under another name (nametag, tab list, scoreboard, chat,
 * server nametags) with that name's tiers. Commands and chat you send with the nick are
 * changed back to the real name, so /msg and /duel still reach the right player.
 * Nobody else sees any of this.
 */
public final class NickManager {
    public static final Pattern VALID_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    /** Messages from TierTags itself carry this insertion so their names aren't swapped. */
    public static final String RAW = "tiertags:raw";

    private static int builtRevision = -1;
    private static Map<String, String> realToNick = Map.of();   // lowercase real -> nick
    private static Map<String, String> nickToReal = Map.of();   // lowercase nick -> real
    @Nullable
    private static Pattern realPattern = null;
    @Nullable
    private static Pattern nickPattern = null;

    private static synchronized void rebuild() {
        int rev = TierTagsConfig.revision();
        if (rev == builtRevision) return;
        builtRevision = rev;

        Map<String, String> r2n = new HashMap<>();
        Map<String, String> n2r = new HashMap<>();
        for (Map.Entry<String, String> e : TierTagsConfig.get().nickNames.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            r2n.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue());
            n2r.put(e.getValue().toLowerCase(Locale.ROOT), e.getKey());
        }
        realToNick = r2n;
        nickToReal = n2r;
        realPattern = names(r2n.keySet());
        nickPattern = names(n2r.keySet());
    }

    /** Whole-name matches only: "Zyphory" matches in "Zyphory: hi", not inside "Zyphory2". */
    @Nullable
    private static Pattern names(Iterable<String> names) {
        StringBuilder sb = new StringBuilder();
        for (String n : names) {
            if (!sb.isEmpty()) sb.append('|');
            sb.append(Pattern.quote(n));
        }
        if (sb.isEmpty()) return null;
        return Pattern.compile("(?<![A-Za-z0-9_])(?:" + sb + ")(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
    }

    public static boolean active() {
        TierTagsConfig cfg = TierTagsConfig.get();
        if (!cfg.nicks || cfg.nickNames.isEmpty()) return false;
        rebuild();
        return realPattern != null;
    }

    /** The nick for a real player name, or null. */
    @Nullable
    public static String nickFor(@Nullable String realName) {
        if (realName == null || !active()) return null;
        return realToNick.get(realName.toLowerCase(Locale.ROOT));
    }

    /** True if this name is used as someone's nick (its tiers get looked up). */
    public static boolean isNick(@Nullable String name) {
        if (name == null || !active()) return false;
        return nickToReal.containsKey(name.toLowerCase(Locale.ROOT));
    }

    /** The UUID TierTags uses to look up a nick's tiers (resolved to the real account by name). */
    public static UUID nickUuid(String nick) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(StandardCharsets.UTF_8));
    }

    /** Swaps real names for nicks in some text, keeping colors and click/hover actions. */
    public static Component apply(@Nullable Component text) {
        if (text == null || !active()) return text;
        // Only on the client thread: in singleplayer the built-in server formats names too
        if (!Minecraft.getInstance().isSameThread()) return text;
        if (RAW.equals(text.getStyle().getInsertion())) return text;
        Pattern p = realPattern;
        if (p == null || !p.matcher(text.getString()).find()) return text;

        MutableComponent out = Component.empty();
        text.visit((style, part) -> {
            out.append(Component.literal(replace(part, p, realToNick)).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    /** Swaps nicks back to real names in something you're sending (a command or chat message). */
    public static String unnick(String sent) {
        if (sent == null || !active()) return sent;
        Pattern p = nickPattern;
        return p == null ? sent : replace(sent, p, nickToReal);
    }

    private static String replace(String text, Pattern p, Map<String, String> map) {
        Matcher m = p.matcher(text);
        if (!m.find()) return text;
        StringBuilder sb = new StringBuilder();
        do {
            String to = map.get(m.group().toLowerCase(Locale.ROOT));
            m.appendReplacement(sb, Matcher.quoteReplacement(to == null ? m.group() : to));
        } while (m.find());
        m.appendTail(sb);
        return sb.toString();
    }

    // ---- editing ----

    /** Nicks a player. Returns an error message, or null if it worked. */
    @Nullable
    public static String set(String realName, String nick) {
        if (!VALID_NAME.matcher(realName).matches()) return "\"" + realName + "\" isn't a valid player name";
        if (!VALID_NAME.matcher(nick).matches()) return "\"" + nick + "\" isn't a valid name (letters, numbers and _ only, max 16)";
        if (realName.equalsIgnoreCase(nick)) return "The nick is the same as the real name";

        Map<String, String> nicks = TierTagsConfig.get().nickNames;
        // one nick per player, and one player per nick
        nicks.keySet().removeIf(k -> k.equalsIgnoreCase(realName));
        nicks.entrySet().removeIf(e -> e.getValue().equalsIgnoreCase(nick));
        nicks.put(realName, nick);
        TierTagsConfig.changed();
        TierTagsConfig.save();
        return null;
    }

    /** Removes a nick. Returns false if that player had none. */
    public static boolean remove(String realName) {
        boolean removed = TierTagsConfig.get().nickNames.keySet().removeIf(k -> k.equalsIgnoreCase(realName));
        if (removed) {
            TierTagsConfig.changed();
            TierTagsConfig.save();
        }
        return removed;
    }

    /** Removes every nick. Returns how many there were. */
    public static int clearAll() {
        Map<String, String> nicks = TierTagsConfig.get().nickNames;
        int count = nicks.size();
        if (count > 0) {
            nicks.clear();
            TierTagsConfig.changed();
            TierTagsConfig.save();
        }
        return count;
    }

    /** Real name -> nick, in the order they were added. */
    public static Map<String, String> all() {
        return new LinkedHashMap<>(TierTagsConfig.get().nickNames);
    }

    private NickManager() {
    }
}
