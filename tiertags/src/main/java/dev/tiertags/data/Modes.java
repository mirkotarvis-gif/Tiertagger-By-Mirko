package dev.tiertags.data;

import dev.tiertags.config.TierTagsConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Display name, icon glyph and color for every gamemode on the tierlists. */
public final class Modes {
    public record Mode(String title, char icon, int color) {
    }

    // Icon glyphs are defined in assets/minecraft/font/default.json
    private static final Map<String, Mode> MODES = Map.ofEntries(
            // MCTiers / PvPTiers
            Map.entry("vanilla", new Mode("Vanilla", '', 0xFF55FF)),
            Map.entry("crystal", new Mode("Crystal", '', 0xFF55FF)),
            Map.entry("smp", new Mode("SMP", '', 0xECCB45)),
            Map.entry("sword", new Mode("Sword", '', 0xA4FDF0)),
            Map.entry("pot", new Mode("Pot", '', 0xFF0000)),
            Map.entry("uhc", new Mode("UHC", '', 0xFF5555)),
            Map.entry("axe", new Mode("Axe", '', 0x55FF55)),
            Map.entry("nethop", new Mode("Netherite OP", '', 0x7D4A40)),
            Map.entry("neth_pot", new Mode("Netherite Pot", '', 0x7D4A40)),
            Map.entry("mace", new Mode("Mace", '', 0xAAAAAA)),
            // SubTiers
            Map.entry("minecart", new Mode("Minecart", '', 0xAAAAAA)),
            Map.entry("dia_crystal", new Mode("Diamond Crystal", '', 0x55FFFF)),
            Map.entry("debuff", new Mode("Debuff", '', 0x555555)),
            Map.entry("elytra", new Mode("Elytra", '', 0x8D8DB1)),
            Map.entry("speed", new Mode("Speed", '', 0x43A9D1)),
            Map.entry("creeper", new Mode("Creeper", '', 0x55FF55)),
            Map.entry("manhunt", new Mode("Manhunt", '', 0xFF5555)),
            Map.entry("dia_smp", new Mode("Diamond SMP", '', 0x8C668B)),
            Map.entry("bow", new Mode("Bow", '', 0x663D10)),
            Map.entry("bed", new Mode("Bed", '', 0xFF0000)),
            Map.entry("og_vanilla", new Mode("OG Vanilla", '', 0xFFAA00)),
            Map.entry("trident", new Mode("Trident", '', 0x579B8C)),
            // GoatTierList
            Map.entry("diapot", new Mode("Diamond Pot", '\uea04', 0x55FFFF)),
            Map.entry("spear", new Mode("Spear", '\uea08', 0x9AA7B0)),
            Map.entry("spearmace", new Mode("Spear Mace", '\uea08', 0x9AA7B0)),
            // MCPVP kits
            Map.entry("shield", new Mode("Shield", '\uea01', 0xC8C8C8)),
            Map.entry("early_game", new Mode("Early Game", '\uea13', 0xFFAA00)),
            Map.entry("end_game", new Mode("End Game", '\uea01', 0xFF55FF)),
            Map.entry("late_game", new Mode("Late Game", '\uea07', 0x7D4A40))
    );

    /** Other names the sites use for gamemodes we already know. */
    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("nethpot", "neth_pot"),
            Map.entry("netherite_pot", "neth_pot"),
            Map.entry("diasmp", "dia_smp"),
            Map.entry("diamond_smp", "dia_smp"),
            Map.entry("cart", "minecart"),
            Map.entry("cartht", "minecart"),
            Map.entry("ht_cart", "minecart"),
            Map.entry("spear_mace", "spearmace")
    );

    /** Turns a site's gamemode name ("Netherite-Pot", "diamond_smp") into our id ("neth_pot", "dia_smp"). */
    public static String normalize(String raw) {
        String id = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return ALIASES.getOrDefault(id, id);
    }

    /** Gamemode ids for the "Gamemode" setting, in a stable order. */
    public static final List<String> IDS = MODES.keySet().stream().sorted().toList();

    public static Mode get(String id) {
        Mode mode = MODES.get(id.toLowerCase(Locale.ROOT));
        if (mode != null) return mode;
        // Unknown gamemode (added to a site after this mod was made): show a dot and a prettified id
        String pretty = id.isEmpty() ? id : Character.toUpperCase(id.charAt(0)) + id.substring(1).replace('_', ' ');
        return new Mode(pretty, '•', 0xFFFFFF);
    }

    /**
     * Which picture each gamemode uses in the PvPTiers and Classic icon styles
     * (index into their glyph range, see assets/minecraft/font/default.json).
     * Order: sword, axe, mace, uhc, pot, neth_pot, smp, crystal.
     */
    private static final Map<String, Integer> STYLE_INDEX = Map.ofEntries(
            Map.entry("sword", 0),
            Map.entry("axe", 1),
            Map.entry("mace", 2), Map.entry("spear", 2), Map.entry("spearmace", 2),
            Map.entry("uhc", 3),
            Map.entry("pot", 4), Map.entry("diapot", 4),
            Map.entry("neth_pot", 5), Map.entry("nethop", 5), Map.entry("late_game", 5),
            Map.entry("smp", 6), Map.entry("dia_smp", 6),
            Map.entry("vanilla", 7), Map.entry("crystal", 7), Map.entry("end_game", 7), Map.entry("shield", 7)
    );

    /** The glyph for a gamemode in the chosen icon style. Gamemodes a style has no picture for use the MCTiers one. */
    public static char glyph(String id) {
        TierTagsConfig.IconStyle style = TierTagsConfig.get().iconStyle;
        if (style != null && style.base != 0) {
            Integer i = STYLE_INDEX.get(normalize(id));
            if (i != null) return (char) (style.base + i);
        }
        return get(id).icon();
    }

    /** The icon as a component. Kept white so the bitmap isn't tinted. */
    public static MutableComponent icon(String id) {
        return Component.literal(String.valueOf(glyph(id))).withStyle(ChatFormatting.WHITE);
    }

    private Modes() {
    }
}
