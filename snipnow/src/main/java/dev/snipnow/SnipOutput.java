package dev.snipnow;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.File;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Puts a snip on the clipboard and saves it to .minecraft/screenshots, off the game thread. */
public final class SnipOutput {
    private static final SimpleDateFormat NAME = new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss", Locale.ROOT);

    /** {@code argb} is row-major, top row first. */
    public static void deliver(int[] argb, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        File dir = new File(mc.gameDirectory, "screenshots");
        String fileName;
        synchronized (NAME) {
            fileName = "snip_" + NAME.format(new Date()) + ".png";
        }
        Path file = dir.toPath().resolve(fileName);

        Thread worker = new Thread(() -> {
            boolean copied = false;
            String clipboardError = null;
            try {
                if (WindowsClipboard.isSupported()) {
                    WindowsClipboard.copyImage(argb, width, height);
                    copied = true;
                } else {
                    clipboardError = "clipboard copy only works on Windows";
                }
            } catch (Throwable t) {
                clipboardError = t.getMessage() == null ? t.toString() : t.getMessage();
                SnipNow.LOGGER.warn("Couldn't copy the snip to the clipboard", t);
            }

            boolean saved = false;
            try (NativeImage out = new NativeImage(width, height, false)) {
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        out.setPixel(x, y, argb[y * width + x]);
                    }
                }
                dir.mkdirs();
                out.writeToFile(file);
                saved = true;
            } catch (Throwable t) {
                SnipNow.LOGGER.warn("Couldn't save the snip", t);
            }

            boolean finalCopied = copied;
            boolean finalSaved = saved;
            String finalError = clipboardError;
            mc.execute(() -> tell(mc, finalCopied, finalSaved, finalError, fileName, width, height));
        }, "SnipNow-output");
        worker.setDaemon(true);
        worker.start();
    }

    private static void tell(Minecraft mc, boolean copied, boolean saved, String error, String fileName, int w, int h) {
        if (mc.player == null) return;
        Component msg;
        if (copied) {
            msg = Component.literal("Snip copied to clipboard (" + w + " x " + h + ")").withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(saved ? ", saved as " + fileName : "").withStyle(ChatFormatting.GRAY));
        } else if (saved) {
            msg = Component.literal("Snip saved as " + fileName).withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal(" (not copied: " + error + ")").withStyle(ChatFormatting.GRAY));
        } else {
            msg = Component.literal("Snip failed, check the log").withStyle(ChatFormatting.RED);
        }
        mc.player.displayClientMessage(msg, false);
    }

    private SnipOutput() {
    }
}
