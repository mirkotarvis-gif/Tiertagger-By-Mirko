package dev.snipnow;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Shows the frozen frame. Drag to select an area, Enter/Space for the whole screen, Esc to cancel.
 * The selected part is copied to the clipboard and saved as a PNG.
 */
public class SnipScreen extends Screen {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(SnipNow.MOD_ID, "frozen_frame");
    private static final int DIM = 0x88000000;
    private static final int BORDER = 0xFFFFFFFF;

    private final NativeImage image;
    private final int imageW;
    private final int imageH;
    @Nullable
    private final Screen previous;
    private DynamicTexture texture;
    private boolean done = false;

    // selection in GUI coordinates
    private boolean dragging = false;
    private boolean hasSelection = false;
    private double startX, startY, endX, endY;

    public SnipScreen(NativeImage image, @Nullable Screen previous) {
        super(Component.literal("Snip"));
        this.image = image;
        this.imageW = image.getWidth();
        this.imageH = image.getHeight();
        this.previous = previous;
        // the texture owns the image from here on and closes it when released
        this.texture = new DynamicTexture(() -> "snipnow frozen frame", image);
        net.minecraft.client.Minecraft.getInstance().getTextureManager().register(TEXTURE, this.texture);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // the frozen frame, stretched over the whole screen
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0f, 0f, this.width, this.height, imageW, imageH, imageW, imageH);

        if (hasSelection || dragging) {
            int x1 = (int) Math.min(startX, endX), y1 = (int) Math.min(startY, endY);
            int x2 = (int) Math.max(startX, endX), y2 = (int) Math.max(startY, endY);
            // dim everything outside the box
            graphics.fill(0, 0, this.width, y1, DIM);
            graphics.fill(0, y2, this.width, this.height, DIM);
            graphics.fill(0, y1, x1, y2, DIM);
            graphics.fill(x2, y1, this.width, y2, DIM);
            // white border
            graphics.fill(x1 - 1, y1 - 1, x2 + 1, y1, BORDER);
            graphics.fill(x1 - 1, y2, x2 + 1, y2 + 1, BORDER);
            graphics.fill(x1 - 1, y1, x1, y2, BORDER);
            graphics.fill(x2, y1, x2 + 1, y2, BORDER);
            int pw = Math.max(1, (int) Math.round((x2 - x1) * (double) imageW / this.width));
            int ph = Math.max(1, (int) Math.round((y2 - y1) * (double) imageH / this.height));
            graphics.drawString(this.font, pw + " x " + ph, x1 + 2, Math.max(2, y1 - 11), BORDER);
        } else {
            graphics.fill(0, 0, this.width, this.height, 0x44000000);
        }

        String hint = "Drag to snip  |  Enter = whole screen  |  Esc = cancel";
        int w = this.font.width(hint);
        graphics.fill(this.width / 2 - w / 2 - 4, 4, this.width / 2 + w / 2 + 4, 17, 0xAA000000);
        graphics.drawString(this.font, hint, this.width / 2 - w / 2, 7, BORDER);
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // no blur/dirt: the frozen frame is the background
    }

    @Override
    public boolean mouseClicked(@NotNull MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = true;
            hasSelection = false;
            startX = endX = event.x();
            startY = endY = event.y();
            return true;
        }
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            this.onClose(); // right click cancels, like the Snipping Tool
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(@NotNull MouseButtonEvent event, double dragX, double dragY) {
        if (dragging) {
            endX = Math.max(0, Math.min(this.width, event.x()));
            endY = Math.max(0, Math.min(this.height, event.y()));
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(@NotNull MouseButtonEvent event) {
        if (dragging && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = false;
            endX = Math.max(0, Math.min(this.width, event.x()));
            endY = Math.max(0, Math.min(this.height, event.y()));
            if (Math.abs(endX - startX) >= 2 && Math.abs(endY - startY) >= 2) {
                hasSelection = true;
                snip(startX, startY, endX, endY);
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(@NotNull KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) {
            snip(0, 0, this.width, this.height);
            return true;
        }
        return super.keyPressed(event); // Esc closes
    }

    /** Copies the selected part (GUI coordinates) of the frozen frame and closes the screen. */
    private void snip(double gx1, double gy1, double gx2, double gy2) {
        if (done) return;
        double sx = (double) imageW / this.width;
        double sy = (double) imageH / this.height;
        int x1 = clamp((int) Math.floor(Math.min(gx1, gx2) * sx), 0, imageW - 1);
        int y1 = clamp((int) Math.floor(Math.min(gy1, gy2) * sy), 0, imageH - 1);
        int x2 = clamp((int) Math.ceil(Math.max(gx1, gx2) * sx), x1 + 1, imageW);
        int y2 = clamp((int) Math.ceil(Math.max(gy1, gy2) * sy), y1 + 1, imageH);
        int w = x2 - x1, h = y2 - y1;

        // read the pixels now, the image goes away with the texture
        int[] argb = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                argb[y * w + x] = image.getPixel(x1 + x, y1 + y);
            }
        }
        done = true;
        this.onClose();
        SnipOutput.deliver(argb, w, h);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.setScreen(this.previous);
    }

    @Override
    public void removed() {
        if (texture != null) {
            net.minecraft.client.Minecraft.getInstance().getTextureManager().release(TEXTURE);
            texture = null; // releasing closes the texture and the image
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
