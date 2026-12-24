package dev.snipnow;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Snip Now: an in-game Snipping Tool. Press the key and the current frame freezes on screen;
 * drag a box (or press Enter for the whole screen) and it's copied to the clipboard and saved
 * to the screenshots folder. Works in fullscreen, where Win+Shift+S grabs an old frame.
 */
public class SnipNow implements ClientModInitializer {
    public static final String MOD_ID = "snipnow";
    public static final Logger LOGGER = LoggerFactory.getLogger("SnipNow");

    private static KeyMapping snipKey;
    private static boolean capturing = false;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        snipKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.snipnow.snip", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (snipKey.consumeClick()) {
                startSnip(client);
            }
        });
    }

    /** Grabs the frame that's on screen right now, then opens the selection screen over it. */
    public static void startSnip(Minecraft client) {
        if (capturing || client.screen instanceof SnipScreen) return;
        capturing = true;
        Screenshot.takeScreenshot(client.getMainRenderTarget(), image -> client.execute(() -> {
            capturing = false;
            client.setScreen(new SnipScreen(image, client.screen));
        }));
    }
}
