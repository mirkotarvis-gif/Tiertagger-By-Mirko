package dev.tiertags.config;

import dev.tiertags.data.Modes;
import dev.tiertags.nick.NickManager;
import dev.tiertags.nick.NickSkins;
import dev.tiertags.data.PlayerTiers;
import dev.tiertags.data.TierCache;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Settings screen, opened from Mod Menu or with /tiertags. Plain vanilla widgets, no extra library needed. */
public class TierTagsConfigScreen extends Screen {
    private enum Page {
        GENERAL("General"), SOURCES("Sources"), DISPLAY("Display"), NICKS("Nicks"), TIER_COLORS("Tier colors"), REGION_COLORS("Regions");
        final String title;

        Page(String title) {
            this.title = title;
        }
    }

    private record ColorField(int x, int y, String label, Supplier<String> value) {
    }

    private static final int TOP = 56;
    private static final int ROW = 22;
    private static final int COL_W = 150;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;

    private static Page lastPage = Page.GENERAL;

    @Nullable
    private final Screen parent;
    private Page page = lastPage;
    private final List<ColorField> colorFields = new ArrayList<>();

    private record NickRow(int x, int y, String real, String nick) {
    }

    private final List<NickRow> nickRows = new ArrayList<>();
    private int hiddenNicks = 0;
    @Nullable
    private Component nickMessage = null;
    /** "Clear all nicks" was clicked once and is waiting for the second click. */
    private boolean confirmClearNicks = false;
    private final PlayerTiers preview = PlayerTiers.preview();
    /** Water setting when the screen opened, to know if chunks need redrawing. */
    private final int waterAtOpen = TierTagsConfig.get().waterOverride();

    public TierTagsConfigScreen(@Nullable Screen parent) {
        super(Component.literal("TierTags Settings"));
        this.parent = parent;
    }

    private static TierTagsConfig cfg() {
        return TierTagsConfig.get();
    }

    private int colX(int col) {
        return this.width / 2 - COL_W - 5 + col * (COL_W + 10);
    }

    private static int rowY(int row) {
        return TOP + row * ROW;
    }

    @Override
    protected void init() {
        colorFields.clear();
        nickRows.clear();
        hiddenNicks = 0;
        confirmClearNicks = false;

        // Page tabs
        Page[] pages = Page.values();
        int gap = 4;
        int tabW = Math.min(80, (this.width - 20) / pages.length - gap);
        int x = this.width / 2 - (pages.length * (tabW + gap) - gap) / 2;
        for (Page p : pages) {
            Button tab = Button.builder(Component.literal(p.title), b -> {
                this.page = p;
                lastPage = p;
                this.rebuildWidgets();
            }).bounds(x, 28, tabW, 20).build();
            tab.active = p != this.page;
            this.addRenderableWidget(tab);
            x += tabW + gap;
        }

        switch (page) {
            case GENERAL -> {
                toggle(0, 0, "Enabled", () -> cfg().enabled, v -> cfg().enabled = v, null);
                toggle(1, 0, "Nametags", () -> cfg().nametags, v -> cfg().nametags = v, null);
                toggle(0, 1, "Tab list", () -> cfg().tablist, v -> cfg().tablist = v, null);
                toggle(1, 1, "Server nametags", () -> cfg().serverNametags, v -> cfg().serverNametags = v,
                        "Adds tiers to custom nametags that servers draw with text displays");
                toggle(0, 2, "Cracked lookup", () -> cfg().crackedLookup, v -> cfg().crackedLookup = v,
                        "On offline-mode (cracked) servers, look up the real account by name to find its tiers");
                this.addRenderableWidget(Button.builder(Component.literal("Refresh all tiers"), b -> {
                    TierCache.clear();
                    NickSkins.clear();
                })
                        .bounds(colX(1), rowY(2), COL_W, 20)
                        .tooltip(Tooltip.create(Component.literal("Forget cached tiers and download them again")))
                        .build());
                boolean custom = cfg().waterTint == TierTagsConfig.WaterTint.CUSTOM;
                this.addRenderableWidget(Button.builder(cycleText("Water", cfg().waterTint.label), b -> {
                    cfg().waterTint = next(cfg().waterTint);
                    TierTagsConfig.changed();
                    this.rebuildWidgets(); // show or hide the color button
                }).bounds(colX(0), rowY(3), custom ? 205 : COL_W, 20)
                        .tooltip(Tooltip.create(Component.literal(
                                "Biome = normal. Texture only = no biome blue, so a red water pack is bright everywhere. Custom = pick a color")))
                        .build());
                if (custom) {
                    colorField(2, 3, "Color", "~~~", () -> cfg().waterColor, v -> cfg().waterColor = v, "#FF0000");
                }
            }
            case SOURCES -> {
                toggle(0, 0, "MCTiers", () -> cfg().mctiers, v -> cfg().mctiers = v, "mctiers.net");
                toggle(1, 0, "PvPTiers", () -> cfg().pvptiers, v -> cfg().pvptiers = v, "pvptiers.com");
                toggle(0, 1, "SubTiers", () -> cfg().subtiers, v -> cfg().subtiers = v, "subtiers.net");
                toggle(1, 1, "GoatTierList", () -> cfg().goattierlist, v -> cfg().goattierlist = v,
                        "goattierlist.zenvex.cloud (matched by player name)");
                toggle(0, 2, "MCPVP", () -> cfg().mcpvp, v -> cfg().mcpvp = v, "mcpvp.com (beta tiers)");
                toggle(1, 2, "PvPHQ", () -> cfg().pvphq, v -> cfg().pvphq = v, "pvphq.com");
            }
            case DISPLAY -> {
                cycle(0, 0, "Tags", () -> String.valueOf(cfg().tagCount),
                        () -> cfg().tagCount = cfg().tagCount == 1 ? 2 : 1, "How many tiers to show around the name");
                cycle(1, 0, "Gamemode", () -> cfg().mode.isEmpty() ? "Best" : Modes.get(cfg().mode).title(),
                        this::nextMode, "Always show one gamemode instead of the best ones");
                toggle(0, 1, "Icons", () -> cfg().icons, v -> cfg().icons = v, null);
                cycle(1, 1, "Region", () -> cfg().region.label, () -> cfg().region = next(cfg().region),
                        "Show the player's region (NA, EU, ...) next to their tiers");
                cycle(0, 2, "Brackets", () -> cfg().brackets.label, () -> cfg().brackets = next(cfg().brackets), null);
                toggle(1, 2, "Bold", () -> cfg().bold, v -> cfg().bold = v, null);
                toggle(0, 3, "Retired tiers", () -> cfg().showRetired, v -> cfg().showRetired = v, null);
                toggle(1, 3, "Source letter", () -> cfg().sourceLetter, v -> cfg().sourceLetter = v,
                        "Prefix tiers with the list they came from: M, P, S, G, MP or HQ");
                toggle(0, 4, "Tierlist logo", () -> cfg().listLogo, v -> cfg().listLogo = v,
                        "Show the logo of the tierlist each tier came from");
                cycle(1, 4, "Icon style", () -> cfg().iconStyle.label, () -> cfg().iconStyle = next(cfg().iconStyle),
                        "Which gamemode icons to use: MCTiers, PvPTiers or Classic");
            }
            case NICKS -> {
                toggle(0, 0, "Nicks", () -> cfg().nicks, v -> cfg().nicks = v,
                        "Show players under another name, with that name's tiers. Only you see it");
                toggle(1, 0, "Nicks in chat", () -> cfg().nickChat, v -> cfg().nickChat = v,
                        "Also swap the names in chat messages");
                toggle(0, 1, "Send real names", () -> cfg().nickCommands, v -> cfg().nickCommands = v,
                        "Typing a nick in a command or chat sends the real name, so /msg and /duel still work");
                toggle(1, 1, "Nick skins", () -> cfg().nickSkins, v -> cfg().nickSkins = v,
                        "Nicked players use the skin of the name they're nicked as");

                // Add a nick: [player] [nick] [Add]
                EditBox player = new EditBox(this.font, colX(0), rowY(2), COL_W, 20, Component.literal("Player"));
                player.setMaxLength(16);
                player.setHint(Component.literal("Real name").withStyle(ChatFormatting.DARK_GRAY));
                EditBox nick = new EditBox(this.font, colX(1), rowY(2), COL_W - 44, 20, Component.literal("Nick"));
                nick.setMaxLength(16);
                nick.setHint(Component.literal("Show as").withStyle(ChatFormatting.DARK_GRAY));
                this.addRenderableWidget(player);
                this.addRenderableWidget(nick);
                this.addRenderableWidget(Button.builder(Component.literal("Add"), b -> {
                    String error = NickManager.set(player.getValue().trim(), nick.getValue().trim());
                    this.nickMessage = error == null
                            ? Component.literal("Added").withStyle(ChatFormatting.GREEN)
                            : Component.literal(error).withStyle(ChatFormatting.RED);
                    this.rebuildWidgets();
                }).bounds(colX(1) + COL_W - 40, rowY(2), 40, 20).build());

                // Current nicks, two columns, each with a remove button
                List<Map.Entry<String, String>> nicks = new ArrayList<>(NickManager.all().entrySet());
                int shown = Math.min(nicks.size(), 6);
                for (int i = 0; i < shown; i++) {
                    Map.Entry<String, String> e = nicks.get(i);
                    int rowX = colX(i % 2);
                    int rowYPos = rowY(3 + i / 2);
                    nickRows.add(new NickRow(rowX, rowYPos, e.getKey(), e.getValue()));
                    String real = e.getKey();
                    this.addRenderableWidget(Button.builder(Component.literal("x").withStyle(ChatFormatting.RED), b -> {
                        NickManager.remove(real);
                        this.rebuildWidgets();
                    }).bounds(rowX + COL_W - 20, rowYPos, 20, 20)
                            .tooltip(Tooltip.create(Component.literal("Remove this nick"))).build());
                }
                hiddenNicks = nicks.size() - shown;
            }
            case TIER_COLORS -> {
                String[] keys = TierTagsConfig.TIER_KEYS;
                for (int i = 0; i < keys.length; i++) {
                    String key = keys[i];
                    String label = switch (key) {
                        case "RETIRED" -> "Retired";
                        case "T6" -> "Tier 6";
                        default -> key;
                    };
                    String sample = key.equals("RETIRED") ? "RHT1" : key.equals("T6") ? "HT6" : key;
                    colorField(i % 3, i / 3, label, sample, () -> cfg().tierColors.get(key),
                            v -> cfg().tierColors.put(key, v), TierTagsConfig.defaultTierColor(key));
                }
                int i = keys.length;
                colorField(i % 3, i / 3, "Brackets", "[ ]", () -> cfg().bracketColor, v -> cfg().bracketColor = v,
                        TierTagsConfig.defaultTierColor("BRACKETS"));
            }
            case REGION_COLORS -> {
                String[] keys = TierTagsConfig.REGION_KEYS;
                for (int i = 0; i < keys.length; i++) {
                    String key = keys[i];
                    colorField(i % 3, i / 3, key, key, () -> cfg().regionColors.get(key),
                            v -> cfg().regionColors.put(key, v), TierTagsConfig.defaultRegionColor(key));
                }
            }
        }

        boolean colors = page == Page.TIER_COLORS || page == Page.REGION_COLORS;
        if (colors) {
            this.addRenderableWidget(Button.builder(Component.literal("Reset colors"), b -> {
                if (page == Page.TIER_COLORS) cfg().resetTierColors();
                else cfg().resetRegionColors();
                TierTagsConfig.changed();
                this.rebuildWidgets();
            }).bounds(this.width / 2 - 155, this.height - 27, 150, 20).build());
            this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                    .bounds(this.width / 2 + 5, this.height - 27, 150, 20).build());
        } else if (page == Page.NICKS) {
            Button clear = Button.builder(Component.literal("Clear all nicks"), b -> {
                if (!confirmClearNicks) {
                    confirmClearNicks = true; // first click: ask to click again
                    b.setMessage(Component.literal("Click again to clear").withStyle(ChatFormatting.RED));
                    return;
                }
                int count = NickManager.clearAll();
                confirmClearNicks = false;
                this.nickMessage = Component.literal(count == 0 ? "There were no nicks"
                        : "Cleared " + count + (count == 1 ? " nick" : " nicks")).withStyle(ChatFormatting.GREEN);
                this.rebuildWidgets();
            }).bounds(this.width / 2 - 155, this.height - 27, 150, 20)
                    .tooltip(Tooltip.create(Component.literal("Remove every nick (click twice)"))).build();
            clear.active = !NickManager.all().isEmpty();
            this.addRenderableWidget(clear);
            this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                    .bounds(this.width / 2 + 5, this.height - 27, 150, 20).build());
        } else {
            this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                    .bounds(this.width / 2 - 100, this.height - 27, 200, 20).build());
        }
    }

    // ---- widget helpers ----

    private void toggle(int col, int row, String label, BooleanSupplier get, Consumer<Boolean> set, @Nullable String tooltip) {
        Button.Builder b = Button.builder(toggleText(label, get.getAsBoolean()), btn -> {
            set.accept(!get.getAsBoolean());
            TierTagsConfig.changed();
            btn.setMessage(toggleText(label, get.getAsBoolean()));
        }).bounds(colX(col), rowY(row), COL_W, 20);
        if (tooltip != null) b.tooltip(Tooltip.create(Component.literal(tooltip)));
        this.addRenderableWidget(b.build());
    }

    private void cycle(int col, int row, String label, Supplier<String> value, Runnable advance, @Nullable String tooltip) {
        Button.Builder b = Button.builder(cycleText(label, value.get()), btn -> {
            advance.run();
            TierTagsConfig.changed();
            btn.setMessage(cycleText(label, value.get()));
        }).bounds(colX(col), rowY(row), COL_W, 20);
        if (tooltip != null) b.tooltip(Tooltip.create(Component.literal(tooltip)));
        this.addRenderableWidget(b.build());
    }

    /** A color button: shows the current color, click it to open the color picker. */
    private void colorField(int col, int row, String label, String sample, Supplier<String> get, Consumer<String> set, String defaultHex) {
        int x = this.width / 2 - 155 + col * 105;
        int y = rowY(row);
        this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
            if (this.minecraft != null) {
                this.minecraft.gui.setScreen(new ColorPickerScreen(this, label, sample, get, set, defaultHex));
            }
        }).bounds(x, y, 100, 20).tooltip(Tooltip.create(Component.literal("Click to change"))).build());
        colorFields.add(new ColorField(x, y, label, get));
    }

    private static Component toggleText(String label, boolean on) {
        return Component.literal(label + ": ")
                .append(on ? Component.literal("ON").withStyle(ChatFormatting.GREEN) : Component.literal("OFF").withStyle(ChatFormatting.RED));
    }

    private static Component cycleText(String label, String value) {
        return Component.literal(label + ": ").append(Component.literal(value).withStyle(ChatFormatting.YELLOW));
    }

    private void nextMode() {
        List<String> ids = Modes.IDS;
        String cur = cfg().mode;
        if (cur.isEmpty()) {
            cfg().mode = ids.get(0);
        } else {
            int i = ids.indexOf(cur.toLowerCase(Locale.ROOT));
            cfg().mode = i < 0 || i + 1 >= ids.size() ? "" : ids.get(i + 1);
        }
    }

    private static <E extends Enum<E>> E next(E value) {
        E[] all = value.getDeclaringClass().getEnumConstants();
        return all[(value.ordinal() + 1) % all.length];
    }

    // ---- rendering ----

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, this.title, this.width / 2, 12, WHITE);

        for (ColorField f : colorFields) {
            int color = TierTagsConfig.parseColor(f.value().get());
            int sx = f.x() + 100 - 17;
            int sy = f.y() + 4;
            graphics.fill(sx - 1, sy - 1, sx + 13, sy + 13, 0xFF000000);
            graphics.fill(sx, sy, sx + 12, sy + 12, 0xFF000000 | Math.max(0, color));
        }

        if (page == Page.NICKS) {
            for (NickRow r : nickRows) {
                Component line = Component.literal(r.real()).withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(" > ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.literal(r.nick()).withStyle(ChatFormatting.WHITE))
                        .withStyle(st -> st.withInsertion(NickManager.RAW));
                // keep clear of the remove button
                graphics.text(this.font, Language.getInstance().getVisualOrder(this.font.substrByWidth(line, COL_W - 26)),
                        r.x() + 2, r.y() + 6, WHITE);
            }
            if (nickRows.isEmpty()) {
                graphics.text(this.font, Component.literal("No nicks yet. Type a player and a nick, then Add.").withStyle(ChatFormatting.GRAY),
                        colX(0), rowY(3) + 6, WHITE);
            }
            Component bottom = nickMessage != null ? nickMessage
                    : hiddenNicks > 0 ? Component.literal("+" + hiddenNicks + " more, see /tiertags nicks").withStyle(ChatFormatting.GRAY)
                    : Component.literal("/tnick <player> <nick>  /tunnick <player>  /tclearnicks").withStyle(ChatFormatting.DARK_GRAY);
            graphics.centeredText(this.font, bottom, this.width / 2, this.height - 44, WHITE);
            return; // no nametag preview on this page
        }

        // Live preview of a nametag with the current settings
        MutableComponent name = Component.literal("Steve").withStyle(ChatFormatting.WHITE);
        Component sample = Component.literal("Preview: ").withStyle(ChatFormatting.GRAY).append(this.preview.decorate(name));
        graphics.centeredText(this.font, sample, this.width / 2, this.height - 44, WHITE);
    }

    @Override
    public void onClose() {
        TierTagsConfig.save();
        TierTagsConfig.changed();
        // water colors are baked into chunk meshes, redraw them if the setting changed
        if (this.minecraft != null && this.minecraft.levelRenderer != null && cfg().waterOverride() != waterAtOpen) {
            if (this.minecraft.level != null) {
                this.minecraft.levelRenderer.invalidateCompiledGeometry(this.minecraft.level, this.minecraft.options,
                        this.minecraft.gameRenderer.mainCamera(), this.minecraft.getBlockColors());
            }
        }
        if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
