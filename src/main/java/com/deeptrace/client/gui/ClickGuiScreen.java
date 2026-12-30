package com.deeptrace.client.gui;

import com.deeptrace.client.config.ConfigManager;
import com.deeptrace.client.module.Category;
import com.deeptrace.client.module.Module;
import com.deeptrace.client.module.ModuleManager;
import com.deeptrace.client.setting.BooleanSetting;
import com.deeptrace.client.setting.ColorSetting;
import com.deeptrace.client.setting.ModeSetting;
import com.deeptrace.client.setting.NumberSetting;
import com.deeptrace.client.setting.Setting;
import com.mojang.blaze3d.platform.InputConstants;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class ClickGuiScreen extends Screen {
    private static final int PANEL = 0xFF141821;
    private static final int LINE = 0xFF252A36;
    private static final int HOVER = 0xFF1F2430;
    private static final int ON_BG = 0xFF2A2342;
    private static final int ACCENT = 0xFFB9A2FF;
    private static final int ON_ACCENT = 0xFF160F2E;
    private static final int TEXT = 0xFFEEF2F7;
    private static final int MUTED = 0xFF98A2B3;
    /** Khung thiết kế; màn hình nhỏ hơn thì cả GUI được thu nhỏ. */
    private static final int BASE_W = 480;
    private static final int BASE_H = 270;

    /** Vùng bấm được dựng lại mỗi khung hình; action nhận số nút chuột. */
    private record Hit(int x, int y, int w, int h, IntConsumer action) {}

    private static Module selected;

    private final List<Hit> hits = new ArrayList<>();
    private String search = "";
    private boolean searching;
    private Module binding;
    private ColorSetting editing;
    private String colorText = "";
    private NumberSetting dragging;
    private int sliderX;
    private int sliderWidth;
    private int scroll;
    private float scale = 1;
    private float originX;
    private float originY;

    public ClickGuiScreen() {
        super(Component.literal("DeepTrace Client"));
        if (selected == null) selected = ModuleManager.INSTANCE.trace;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0xD00A0C10);
    }

    private double localX(double x) {
        return (x - originX) / scale;
    }

    private double localY(double y) {
        return (y - originY) / scale;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        hits.clear();
        scale = Math.min(1f, Math.min(width / (float) BASE_W, height / (float) BASE_H));
        originX = (width - BASE_W * scale) / 2;
        originY = (height - BASE_H * scale) / 2;
        int mx = (int) localX(mouseX);
        int my = (int) localY(mouseY);
        g.pose().pushMatrix();
        g.pose().translate(originX, originY);
        g.pose().scale(scale, scale);

        g.drawString(font, "Deep", 8, 12, TEXT, false);
        g.drawString(font, "Trace", 8 + font.width("Deep"), 12, ACCENT, false);
        g.fill(180, 7, 300, 25, searching ? HOVER : PANEL);
        String shown = search.isEmpty() && !searching ? "Tìm chức năng…" : search + (searching ? "_" : "");
        g.drawString(font, shown, 188, 12, search.isEmpty() ? MUTED : TEXT, false);
        hits.add(new Hit(180, 7, 120, 18, b -> {
            searching = true;
            editing = null;
        }));

        drawColumn(g, Category.SEARCH, 8, mx, my);
        drawColumn(g, Category.OBSERVE, 116, mx, my);
        drawColumn(g, Category.SURVIVAL, 224, mx, my);
        drawSettings(g, 332, 140);

        String help = binding != null ? "Nhấn phím cho " + binding.name + " · Delete/Esc: xoá"
                : "Trái: bật/tắt · Phải: cài đặt · Giữa: gán phím";
        g.drawString(font, help, 8, BASE_H - 14, binding != null ? ACCENT : MUTED, false);
        String user = minecraft.getUser().getName();
        g.drawString(font, user, BASE_W - 8 - font.width(user), BASE_H - 14, MUTED, false);
        g.pose().popMatrix();
    }

    private void drawColumn(GuiGraphics g, Category category, int x, int mx, int my) {
        int w = 104;
        int y = 36;
        g.fill(x, y, x + w, y + 20, ACCENT);
        g.drawString(font, category.title.toUpperCase(Locale.ROOT), x + 6, y + 6, ON_ACCENT, false);
        y += 20;
        String query = plain(search.trim());
        for (Module module : ModuleManager.INSTANCE.modules) {
            if (module.category != category) continue;
            if (!plain(module.name + " " + module.description).contains(query)) continue;
            boolean on = module.isEnabled();
            g.fill(x, y, x + w, y + 30, on ? ON_BG : inside(mx, my, x, y, w, 30) ? HOVER : PANEL);
            g.fill(x, y, x + w, y + 1, LINE);
            if (module == selected) g.fill(x, y + 1, x + 2, y + 30, ACCENT);
            // Tên dài được xuống dòng thay vì bị cắt
            List<String> lines = wrap(module.name, w - 12);
            int ty = y + (lines.size() > 1 ? 2 : 7);
            for (String line : lines) {
                g.drawString(font, line, x + 6, ty, TEXT, false);
                ty += 9;
            }
            String status = on ? "Bật" : "Tắt";
            if (module.key >= 0) status = "[" + keyName(module.key) + "] " + status;
            g.drawString(font, status, x + w - 6 - font.width(status), y + 20, on ? ACCENT : MUTED, false);
            hits.add(new Hit(x, y, w, 30, button -> {
                if (button == 0) ModuleManager.INSTANCE.toggle(module);
                else if (button == 1) {
                    selected = module;
                    scroll = 0;
                } else if (button == 2) binding = module;
            }));
            y += 30;
        }
    }

    private List<String> wrap(String text, int max) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (font.width(next) > max && !line.isEmpty()) {
                lines.add(line);
                line = word;
            } else line = next;
        }
        lines.add(line);
        return lines;
    }

    private void drawSettings(GuiGraphics g, int x, int w) {
        int y = 36;
        int rows = 8;
        List<Setting> all = selected.settings;
        scroll = Math.max(0, Math.min(scroll, all.size() - rows));
        int end = Math.min(all.size(), scroll + rows);
        g.fill(x, y, x + w, y + 20 + (end - scroll) * 24 + 2, PANEL);
        g.drawString(font, fit(selected.name, w - 28), x + 6, y + 6, TEXT, false);
        if (all.size() > rows) g.drawString(font, "↕", x + w - 12, y + 6, ACCENT, false);
        y += 20;
        for (Setting setting : all.subList(scroll, end)) {
            int rowY = y;
            g.fill(x, y, x + w, y + 1, LINE);
            g.drawString(font, fit(setting.name, w - 12), x + 6, y + 3, MUTED, false);
            int vy = y + 13;
            if (setting instanceof BooleanSetting bool) {
                drawValue(g, bool.value ? "Bật" : "Tắt", x + w, vy, bool.value ? ACCENT : TEXT);
                hits.add(new Hit(x, rowY, w, 24, b -> bool.value = !bool.value));
            } else if (setting instanceof ModeSetting mode) {
                drawValue(g, "‹ " + mode.get() + " ›", x + w, vy, ACCENT);
                hits.add(new Hit(x, rowY, w, 24, b -> mode.cycle()));
            } else if (setting instanceof NumberSetting number) {
                int bx = x + 6;
                int bw = w - 46;
                double ratio = (number.get() - number.min) / (number.max - number.min);
                g.fill(bx, vy + 3, bx + bw, vy + 5, LINE);
                g.fill(bx, vy + 3, bx + (int) (bw * ratio), vy + 5, ACCENT);
                drawValue(g, number.display(), x + w, vy, TEXT);
                hits.add(new Hit(bx - 3, rowY, bw + 6, 24, b -> {
                    dragging = number;
                    sliderX = bx;
                    sliderWidth = bw;
                }));
            } else if (setting instanceof ColorSetting color) {
                g.fill(x + 6, vy, x + 16, vy + 8, color.argb());
                drawValue(g, editing == color ? colorText + "_" : color.hex(), x + w, vy, TEXT);
                hits.add(new Hit(x, rowY, w, 24, b -> {
                    editing = color;
                    colorText = color.hex();
                    searching = false;
                }));
            }
            y += 24;
        }
    }

    private void drawValue(GuiGraphics g, String value, int right, int y, int color) {
        g.drawString(font, value, right - 6 - font.width(value), y, color, false);
    }

    private static String plain(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd');
    }

    private String fit(String text, int max) {
        if (font.width(text) <= max) return text;
        return font.plainSubstrByWidth(text, max - font.width("…")) + "…";
    }

    private static String keyName(int key) {
        return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        searching = false;
        editing = null;
        for (Hit hit : List.copyOf(hits)) {
            if (inside(localX(event.x()), localY(event.y()), hit.x, hit.y, hit.w, hit.h)) {
                hit.action.accept(event.button());
                if (dragging != null) drag(localX(event.x()));
                return true;
            }
        }
        return false;
    }

    private void drag(double mouseX) {
        double ratio = Math.max(0, Math.min(1, (mouseX - sliderX) / sliderWidth));
        dragging.set(dragging.min + ratio * (dragging.max - dragging.min));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return false;
        drag(localX(event.x()));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll -= (int) Math.signum(vertical); // được giới hạn khi vẽ
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (binding != null) {
            boolean clear = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE;
            // Right Shift dành riêng cho GUI
            if (key != GLFW.GLFW_KEY_RIGHT_SHIFT) binding.key = clear ? -1 : key;
            binding = null;
            ConfigManager.save();
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        if (editing != null) {
            if (enter) {
                if (!editing.set(colorText)) ToastManager.show("✖ Màu phải có dạng #RRGGBBAA");
                editing = null;
            } else if (key == GLFW.GLFW_KEY_BACKSPACE && !colorText.isEmpty()) {
                colorText = colorText.substring(0, colorText.length() - 1);
            } else if (key == GLFW.GLFW_KEY_ESCAPE) {
                editing = null;
            }
            return true;
        }
        if (searching) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                search = search.substring(0, search.length() - 1);
            } else if (enter || key == GLFW.GLFW_KEY_ESCAPE) {
                searching = false;
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!event.isAllowedChatCharacter()) return false;
        if (editing != null && colorText.length() < 9) colorText += event.codepointAsString();
        else if (searching && search.length() < 30) search += event.codepointAsString();
        return true;
    }

    @Override
    public void onClose() {
        ConfigManager.save();
        super.onClose();
    }
}
