package com.deeptrace.client.gui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Thông báo nhỏ ở góc dưới bên phải. */
public final class ToastManager {
    private record Toast(String text, long created) {}

    private static final long LIFE = 2500;
    private static final List<Toast> TOASTS = new ArrayList<>();

    public static void show(String text) {
        TOASTS.add(new Toast(text, System.currentTimeMillis()));
        if (TOASTS.size() > 5) TOASTS.remove(0);
    }

    public static void render(GuiGraphics g) {
        long now = System.currentTimeMillis();
        TOASTS.removeIf(t -> now - t.created > LIFE);
        Font font = Minecraft.getInstance().font;
        int y = g.guiHeight() - 24;
        for (int i = TOASTS.size() - 1; i >= 0; i--) {
            Toast toast = TOASTS.get(i);
            int width = font.width(toast.text) + 14;
            int x = g.guiWidth() - width - 6;
            g.fill(x, y, x + width, y + 18, 0xE0151922);
            g.fill(x, y, x + 2, y + 18, 0xFF35E0E0);
            g.drawString(font, toast.text, x + 8, y + 5, 0xFFFFFFFF, false);
            y -= 22;
        }
    }
}
