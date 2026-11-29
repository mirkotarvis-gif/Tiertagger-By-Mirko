package dev.tiertags;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import com.mojang.brigadier.context.CommandContext;
import dev.tiertags.config.TierTagsConfig;
import dev.tiertags.config.TierTagsConfigScreen;
import dev.tiertags.nick.NickManager;
import dev.tiertags.screen.TiersScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class TierTags implements ClientModInitializer {
    public static final String MOD_ID = "tiertags";
    public static final Logger LOGGER = LoggerFactory.getLogger("TierTags");

    /** Screens opened from a chat command must wait a tick, otherwise closing the chat closes them too. */
    private static volatile Screen pendingScreen = null;

    @Override
    public void onInitializeClient() {
        TierTagsConfig.load();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                literal("tiertags")
                        .executes(ctx -> {
                            pendingScreen = new TierTagsConfigScreen(null);
                            return 1;
                        })
                        // /tiertags nick <player> <nick>
                        .then(literal("nick")
                                .then(argument("player", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(ctx.getSource().getOnlinePlayerNames(), builder))
                                        .then(argument("nick", StringArgumentType.word())
                                                .executes(TierTags::runNick))))
                        // /tiertags unnick <player>
                        .then(literal("unnick")
                                .then(argument("player", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(NickManager.all().keySet(), builder))
                                        .executes(TierTags::runUnnick)))
                        // /tiertags clearnicks
                        .then(literal("clearnicks").executes(TierTags::runClearNicks))
                        // /tiertags nicks
                        .then(literal("nicks").executes(ctx -> {
                            var all = NickManager.all();
                            if (all.isEmpty()) {
                                ctx.getSource().sendFeedback(raw("No nicks. Add one with /tiertags nick <player> <nick>"));
                            } else {
                                ctx.getSource().sendFeedback(raw("Nicks (" + all.size() + "):"));
                                all.forEach((real, nick) -> ctx.getSource().sendFeedback(raw("  " + real + " -> " + nick)));
                            }
                            return 1;
                        }))
        ));

        // Short versions: /tnick <player> <nick> and /tunnick <player>
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(literal("tnick")
                    .then(argument("player", StringArgumentType.word())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(ctx.getSource().getOnlinePlayerNames(), builder))
                            .then(argument("nick", StringArgumentType.word())
                                    .executes(TierTags::runNick))));
            dispatcher.register(literal("tclearnicks").executes(TierTags::runClearNicks));
            dispatcher.register(literal("tunnick")
                    .then(argument("player", StringArgumentType.word())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(NickManager.all().keySet(), builder))
                            .executes(TierTags::runUnnick)));
        });

        // Typing a nick in a command or chat message sends the real name (/msg ItzRealMe -> /msg Zyphory)
        ClientSendMessageEvents.MODIFY_COMMAND.register(command -> {
            if (!TierTagsConfig.get().nickCommands) return command;
            if (command.startsWith("tiertags") || command.startsWith("tiers ")
                    || command.startsWith("tnick") || command.startsWith("tunnick") || command.startsWith("tclearnicks")) return command; // our own commands
            return NickManager.unnick(command);
        });
        ClientSendMessageEvents.MODIFY_CHAT.register(message ->
                TierTagsConfig.get().nickCommands ? NickManager.unnick(message) : message);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                literal("tiers")
                        .then(argument("player", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(ctx.getSource().getOnlinePlayerNames(), builder))
                                .executes(ctx -> {
                                    openProfile(StringArgumentType.getString(ctx, "player"));
                                    return 1;
                                }))
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Screen screen = pendingScreen;
            if (screen != null) {
                pendingScreen = null;
                client.setScreen(screen);
            }
        });

        LOGGER.info("TierTags loaded");
    }

    private static int runNick(CommandContext<FabricClientCommandSource> ctx) {
        String real = StringArgumentType.getString(ctx, "player");
        String nick = StringArgumentType.getString(ctx, "nick");
        String error = NickManager.set(real, nick);
        if (error != null) {
            ctx.getSource().sendError(raw(error));
            return 0;
        }
        ctx.getSource().sendFeedback(raw("Now showing " + real + " as " + nick + ", with " + nick + "'s tiers and skin (only you see this)"));
        return 1;
    }

    private static int runUnnick(CommandContext<FabricClientCommandSource> ctx) {
        String real = StringArgumentType.getString(ctx, "player");
        if (!NickManager.remove(real)) {
            ctx.getSource().sendError(raw(real + " has no nick"));
            return 0;
        }
        ctx.getSource().sendFeedback(raw("Removed the nick from " + real));
        return 1;
    }

    private static int runClearNicks(CommandContext<FabricClientCommandSource> ctx) {
        int count = NickManager.clearAll();
        ctx.getSource().sendFeedback(raw(count == 0 ? "There were no nicks to clear"
                : "Cleared " + count + (count == 1 ? " nick" : " nicks") + ", everyone shows their real name again"));
        return 1;
    }

    /** A chat message from TierTags that keeps real names (isn't nick-swapped). */
    private static Component raw(String text) {
        return Component.literal(text).withStyle(style -> style.withInsertion(NickManager.RAW));
    }

    private static void openProfile(String name) {
        Minecraft mc = Minecraft.getInstance();
        UUID uuid = null;
        String shownName = name;

        // If the player is nearby we already know their UUID (and probably their tiers)
        if (mc.level != null) {
            for (Player player : mc.level.players()) {
                if (player.getScoreboardName().equalsIgnoreCase(name)) {
                    uuid = player.getUUID();
                    shownName = player.getScoreboardName();
                    break;
                }
            }
        }

        pendingScreen = new TiersScreen(shownName, uuid);
    }
}
