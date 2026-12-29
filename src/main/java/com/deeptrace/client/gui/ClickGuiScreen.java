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
    private static final int BG = 0xF2101319;
    private static final int PANEL = 0xFF181D26;
    private static final int HOVER = 0xFF222936;
    private static final int ACCENT = 0xFF35E0E0;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8D97A6;

    /** Vùng bấm được dựng lại mỗi khung hình; action nhận số nút chuột. */
    private record Hit(int x, int y, int w, int h, IntConsumer action) {}

    private final List<Hit> hits = new ArrayList<>();
    private Category category = Category.ALL;
    private String search = "";
    private boolean searching;
    private Module opened;
    private Module binding;
    private ColorSetting editing;
    private String colorText = "";
    private NumberSetting dragging;
    private int sliderX;
    private int sliderWidth;
    private int scroll;
    private int maxScroll;

    public ClickGuiScreen() {
        super(Component.literal("DeepTrace Client"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0x80000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        hits.clear();
        int w = Math.min(460, width - 16);
        int h = Math.min(270, height - 16);
        int x = (width - w) / 2;
        int y = (height - h) / 2;
        int side = 108;
        g.fill(x, y, x + w, y + h, BG);
        g.fill(x, y, x + side, y + h, PANEL);

        g.drawString(font, "DeepTrace", x + 10, y + 9, ACCENT, false);
        int cy = y + 28;
        g.drawString(font, "CHỨC NĂNG", x + 10, cy, MUTED, false);
        cy += 12;
        for (Category c : new Category[] {Category.ALL, Category.SEARCH, Category.OBSERVE}) {
            cy = categoryRow(g, c, x, cy, side, mouseX, mouseY);
        }
        cy += 6;
        g.drawString(font, "HỖ TRỢ", x + 10, cy, MUTED, false);
        categoryRow(g, Category.SURVIVAL, x, cy + 12, side, mouseX, mouseY);
        g.drawString(font, fit(minecraft.getUser().getName(), side - 14), x + 8, y + h - 24, TEXT, false);
        g.drawString(font, "Fabric 1.21.11", x + 8, y + h - 13, MUTED, false);

        int left = x + side + 8;
        int right = x + w - 8;
        g.fill(left, y + 6, right, y + 22, searching ? HOVER : PANEL);
        String shown = search.isEmpty() && !searching ? "Tìm chức năng" : search + (searching ? "_" : "");
        g.drawString(font, shown, left + 6, y + 10, search.isEmpty() ? MUTED : TEXT, false);
        hits.add(new Hit(left, y + 6, right - left, 16, b -> {
            searching = true;
            opened = null;
            editing = null;
        }));

        int top = y + 28;
        int bottom = y + h - 18;
        int before = hits.size();
        g.enableScissor(left, top, right, bottom);
        int end = opened == null
                ? drawModules(g, left, right, top - scroll, mouseX, mouseY)
                : drawSettings(g, left, right, top - scroll);
        g.disableScissor();
        maxScroll = Math.max(0, end + scroll - bottom);
        scroll = Math.min(scroll, maxScroll);
        // Bỏ vùng bấm nằm ngoài khung cuộn
        for (int i = hits.size() - 1; i >= before; i--) {
            Hit hit = hits.get(i);
            if (hit.y + hit.h <= top || hit.y >= bottom) hits.remove(i);
        }

        String help = binding != null ? "Nhấn phím cho " + binding.name + " · Delete/Esc: xoá"
                : "Trái: bật/tắt · Phải: cài đặt · Giữa: gán phím";
        g.drawString(font, help, left, y + h - 12, binding != null ? ACCENT : MUTED, false);
    }

    private int categoryRow(GuiGraphics g, Category c, int x, int y, int w, int mouseX, int mouseY) {
        boolean selected = c == category;
        if (selected || inside(mouseX, mouseY, x, y, w, 15)) g.fill(x + 4, y, x + w - 4, y + 15, HOVER);
        if (selected) g.fill(x + 4, y, x + 6, y + 15, ACCENT);
        g.drawString(font, c.title, x + 12, y + 4, selected ? TEXT : MUTED, false);
        hits.add(new Hit(x, y, w, 15, b -> {
            category = c;
            opened = null;
            editing = null;
            scroll = 0;
        }));
        return y + 16;
    }

    private static String plain(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd');
    }

    private String fit(String text, int max) {
        if (font.width(text) <= max) return text;
        return font.plainSubstrByWidth(text, max - font.width("…")) + "…";
    }

    private int drawModules(GuiGraphics g, int left, int right, int y, int mouseX, int mouseY) {
        String query = plain(search.trim());
        for (Module module : ModuleManager.INSTANCE.modules) {
            if (category != Category.ALL && module.category != category) continue;
            if (!plain(module.name + " " + module.description).contains(query)) continue;
            g.fill(left, y, right, y + 32, inside(mouseX, mouseY, left, y, right - left, 32) ? HOVER : PANEL);
            g.fill(left, y, left + 2, y + 32, module.isEnabled() ? ACCENT : 0xFF3A4250);
            String status = module.key >= 0 ? "[" + keyName(module.key) + "] " : "";
            status += module.isEnabled() ? "Bật" : "Tắt";
            g.drawString(font, module.name, left + 9, y + 6, TEXT, false);
            g.drawString(font, fit(module.description, right - left - 18), left + 9, y + 19, MUTED, false);
            g.drawString(font, status, right - 6 - font.width(status), y + 6,
                    module.isEnabled() ? ACCENT : MUTED, false);
            hits.add(new Hit(left, y, right - left, 32, button -> {
                if (button == 0) ModuleManager.INSTANCE.toggle(module);
                else if (button == 1) {
                    opened = module;
                    scroll = 0;
                } else if (button == 2) binding = module;
            }));
            y += 36;
        }
        return y;
    }

    private int drawSettings(GuiGraphics g, int left, int right, int y) {
        g.drawString(font, "← " + opened.name, left + 4, y + 4, ACCENT, false);
        hits.add(new Hit(left, y, right - left, 16, b -> {
            opened = null;
            editing = null;
            scroll = 0;
        }));
        y += 20;
        for (Setting setting : opened.settings) {
            g.fill(left, y, right, y + 20, PANEL);
            g.drawString(font, setting.name, left + 6, y + 6, TEXT, false);
            int rowY = y;
            if (setting instanceof BooleanSetting bool) {
                drawValue(g, bool.value ? "Bật" : "Tắt", right, y, bool.value ? ACCENT : MUTED);
                hits.add(new Hit(left, rowY, right - left, 20, b -> bool.value = !bool.value));
            } else if (setting instanceof ModeSetting mode) {
                drawValue(g, "‹ " + mode.get() + " ›", right, y, ACCENT);
                hits.add(new Hit(left, rowY, right - left, 20, b -> mode.cycle()));
            } else if (setting instanceof NumberSetting number) {
                int bw = 90;
                int bx = right - bw - 40;
                double ratio = (number.get() - number.min) / (number.max - number.min);
                g.fill(bx, y + 8, bx + bw, y + 12, 0xFF3A4250);
                g.fill(bx, y + 8, bx + (int) (bw * ratio), y + 12, ACCENT);
                drawValue(g, number.display(), right, y, TEXT);
                hits.add(new Hit(bx - 3, rowY, bw + 6, 20, b -> {
                    dragging = number;
                    sliderX = bx;
                    sliderWidth = bw;
                }));
            } else if (setting instanceof ColorSetting color) {
                String text = editing == color ? colorText + "_" : color.hex();
                drawValue(g, text, right, y, TEXT);
                int sw = right - 20 - font.width(text);
                g.fill(sw, y + 5, sw + 10, y + 15, color.argb());
                hits.add(new Hit(left, rowY, right - left, 20, b -> {
                    editing = color;
                    colorText = color.hex();
                    searching = false;
                }));
            }
            y += 23;
        }
        return y;
    }

    private void drawValue(GuiGraphics g, String value, int right, int y, int color) {
        g.drawString(font, value, right - 6 - font.width(value), y + 6, color, false);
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
            if (inside(event.x(), event.y(), hit.x, hit.y, hit.w, hit.h)) {
                hit.action.accept(event.button());
                if (dragging != null) drag(event.x());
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
        drag(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = (int) Math.max(0, Math.min(maxScroll, scroll - vertical * 18));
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
        scroll = 0;
        return true;
    }

    @Override
    public void onClose() {
        ConfigManager.save();
        super.onClose();
    }
}
