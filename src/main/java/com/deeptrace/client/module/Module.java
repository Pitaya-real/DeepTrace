package com.deeptrace.client.module;

import com.deeptrace.client.setting.Setting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public abstract class Module {
    protected final Minecraft mc = Minecraft.getInstance();
    public final String id;
    public final String name;
    public final String description;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    /** Mã phím GLFW, -1 = chưa gán. */
    public int key;
    private boolean enabled;

    protected Module(String id, String name, String description, Category category, int key) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.key = key;
    }

    protected <T extends Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean value) {
        if (value == enabled) return;
        enabled = value;
        if (value) onEnable();
        else onDisable();
    }

    /** false = không lưu trạng thái bật vào config. */
    public boolean persistEnabled() {
        return true;
    }

    protected void onEnable() {}

    protected void onDisable() {}

    public void onTick() {}

    public void onRenderWorld() {}

    public void onRenderHud(GuiGraphics graphics) {}
}
