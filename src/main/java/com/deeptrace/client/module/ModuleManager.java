package com.deeptrace.client.module;

import com.deeptrace.client.config.ConfigManager;
import com.deeptrace.client.gui.ClickGuiScreen;
import com.deeptrace.client.gui.ToastManager;
import com.deeptrace.client.modules.AutoRtpModule;
import com.deeptrace.client.modules.AutoTotemModule;
import com.deeptrace.client.modules.BaseFinderModule;
import com.deeptrace.client.modules.FreecamModule;
import com.deeptrace.client.modules.PlayerEspModule;
import com.deeptrace.client.modules.TraceModule;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.gizmos.Gizmos;
import org.lwjgl.glfw.GLFW;

public final class ModuleManager {
    public static final ModuleManager INSTANCE = new ModuleManager();

    public final TraceModule trace = new TraceModule();
    public final BaseFinderModule baseFinder = new BaseFinderModule();
    public final FreecamModule freecam = new FreecamModule();
    public final PlayerEspModule playerEsp = new PlayerEspModule();
    public final AutoTotemModule autoTotem = new AutoTotemModule();
    public final AutoRtpModule autoRtp = new AutoRtpModule();
    public final List<Module> modules = List.of(trace, baseFinder, autoRtp, freecam, playerEsp, autoTotem);

    private final Set<Integer> held = new HashSet<>();

    private ModuleManager() {}

    public void toggle(Module module) {
        module.setEnabled(!module.isEnabled());
        ToastManager.show("✔ DeepTrace / " + module.name + " · " + (module.isEnabled() ? "Bật" : "Tắt"));
        ConfigManager.save();
    }

    public void tick(Minecraft mc) {
        if (pressed(mc, GLFW.GLFW_KEY_RIGHT_SHIFT) && mc.screen == null) {
            mc.setScreen(new ClickGuiScreen());
        }
        for (Module module : modules) {
            // Luôn cập nhật trạng thái phím để đóng GUI không làm kích hoạt nhầm
            if (module.key >= 0 && pressed(mc, module.key) && mc.screen == null && mc.player != null) {
                toggle(module);
            }
        }
        // Theo dõi thế giới ngay cả khi module tắt (hiệu chuẩn ID, đổi thế giới)
        trace.backgroundTick();
        for (Module module : modules) {
            if (module.isEnabled() && mc.player != null && mc.level != null) module.onTick();
        }
    }

    /** true đúng một lần khi phím vừa được nhấn xuống. */
    private boolean pressed(Minecraft mc, int key) {
        boolean down = GLFW.glfwGetKey(mc.getWindow().handle(), key) == GLFW.GLFW_PRESS;
        if (!down) {
            held.remove(key);
            return false;
        }
        return held.add(key);
    }

    public void renderWorld() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        try (Gizmos.TemporaryCollection ignored = mc.levelRenderer.collectPerFrameGizmos()) {
            for (Module module : modules) {
                if (module.isEnabled()) module.onRenderWorld();
            }
        }
    }

    public void renderHud(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        for (Module module : modules) {
            if (module.isEnabled()) module.onRenderHud(graphics);
        }
    }
}
