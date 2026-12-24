package dev.snipnow;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.win32.StdCallLibrary;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFWNativeWin32;

import java.util.Locale;

/**
 * Puts an image on the Windows clipboard as a CF_DIB bitmap (what Paint, Discord, Word and
 * the Snipping Tool understand). Uses JNA, which Minecraft already ships, so AWT isn't needed
 * (Minecraft runs with AWT in headless mode, which has no clipboard).
 */
public final class WindowsClipboard {
    private static final int CF_DIB = 8;
    private static final int GMEM_MOVEABLE = 0x0002;

    interface User32 extends StdCallLibrary {
        boolean OpenClipboard(Pointer hWndNewOwner);

        boolean EmptyClipboard();

        Pointer SetClipboardData(int uFormat, Pointer hMem);

        boolean CloseClipboard();
    }

    interface Kernel32 extends StdCallLibrary {
        Pointer GlobalAlloc(int uFlags, long dwBytes);

        Pointer GlobalLock(Pointer hMem);

        boolean GlobalUnlock(Pointer hMem);

        Pointer GlobalFree(Pointer hMem);
    }

    private static User32 user32;
    private static Kernel32 kernel32;

    public static boolean isSupported() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private static synchronized void load() {
        if (user32 == null) {
            user32 = Native.load("user32", User32.class);
            kernel32 = Native.load("kernel32", Kernel32.class);
        }
    }

    /** {@code argb} is row-major, top row first. Throws if the clipboard can't be set. */
    public static void copyImage(int[] argb, int width, int height) throws Exception {
        load();

        // CF_DIB = BITMAPINFOHEADER + 24-bit BGR rows, bottom row first, rows padded to 4 bytes
        int rowBytes = (width * 3 + 3) & ~3;
        int pixelBytes = rowBytes * height;
        byte[] dib = new byte[40 + pixelBytes];
        putInt(dib, 0, 40);          // biSize
        putInt(dib, 4, width);       // biWidth
        putInt(dib, 8, height);      // biHeight (positive = bottom-up)
        putShort(dib, 12, 1);        // biPlanes
        putShort(dib, 14, 24);       // biBitCount
        putInt(dib, 16, 0);          // biCompression = BI_RGB
        putInt(dib, 20, pixelBytes); // biSizeImage
        // biXPelsPerMeter, biYPelsPerMeter, biClrUsed, biClrImportant stay 0
        for (int y = 0; y < height; y++) {
            int row = 40 + (height - 1 - y) * rowBytes;
            for (int x = 0; x < width; x++) {
                int c = argb[y * width + x];
                int o = row + x * 3;
                dib[o] = (byte) (c & 0xFF);             // B
                dib[o + 1] = (byte) ((c >> 8) & 0xFF);  // G
                dib[o + 2] = (byte) ((c >> 16) & 0xFF); // R
            }
        }

        Pointer mem = kernel32.GlobalAlloc(GMEM_MOVEABLE, dib.length);
        if (mem == null) throw new IllegalStateException("out of memory for the clipboard");
        Pointer data = kernel32.GlobalLock(mem);
        if (data == null) {
            kernel32.GlobalFree(mem);
            throw new IllegalStateException("couldn't lock clipboard memory");
        }
        data.write(0, dib, 0, dib.length);
        kernel32.GlobalUnlock(mem);

        // The clipboard needs an owner window, or SetClipboardData fails; use the game window
        Pointer owner = new Pointer(GLFWNativeWin32.glfwGetWin32Window(Minecraft.getInstance().getWindow().handle()));
        boolean opened = false;
        for (int attempt = 0; attempt < 10 && !opened; attempt++) {
            opened = user32.OpenClipboard(owner); // another app may hold it for a moment
            if (!opened) Thread.sleep(30);
        }
        if (!opened) {
            kernel32.GlobalFree(mem);
            throw new IllegalStateException("the clipboard is busy");
        }
        try {
            user32.EmptyClipboard();
            if (user32.SetClipboardData(CF_DIB, mem) == null) {
                kernel32.GlobalFree(mem); // ownership only passes to Windows on success
                throw new IllegalStateException("Windows refused the image");
            }
        } finally {
            user32.CloseClipboard();
        }
    }

    private static void putInt(byte[] b, int o, int v) {
        b[o] = (byte) v;
        b[o + 1] = (byte) (v >> 8);
        b[o + 2] = (byte) (v >> 16);
        b[o + 3] = (byte) (v >> 24);
    }

    private static void putShort(byte[] b, int o, int v) {
        b[o] = (byte) v;
        b[o + 1] = (byte) (v >> 8);
    }

    private WindowsClipboard() {
    }
}
