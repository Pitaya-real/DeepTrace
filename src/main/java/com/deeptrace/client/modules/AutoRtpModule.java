package com.deeptrace.client.modules;

import com.deeptrace.client.gui.ToastManager;
import com.deeptrace.client.module.Category;
import com.deeptrace.client.module.Module;
import com.deeptrace.client.module.ModuleManager;
import com.deeptrace.client.setting.NumberSetting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Gửi /rtp, quét một lúc, dừng khi thấy nghi vấn, không thì /rtp tiếp. */
public class AutoRtpModule extends Module {
    private static final int TELEPORT_TIMEOUT = 15 * 20;
    private static final int GRACE = 5 * 20;

    private final NumberSetting scanTime = add(new NumberSetting("Thời gian quét (s)", 60, 20, 300, 5));
    private final NumberSetting needSigns = add(new NumberSetting("Số dấu hiệu để dừng", 3, 1, 20, 1));
    private final NumberSetting needChunks = add(new NumberSetting("Số chunk nghi vấn để dừng", 1, 1, 10, 1));
    private final NumberSetting maxTries = add(new NumberSetting("Số lần RTP tối đa", 30, 1, 200, 1));

    private boolean waiting;
    private int timer;
    private int sent;
    private int failures;
    private float lastHealth;
    private Vec3 before = Vec3.ZERO;
    private ClientLevel level;

    public AutoRtpModule() {
        super("autortp", "Tự động RTP", "Dịch chuyển và quét đến khi thấy nghi vấn", Category.SEARCH, -1);
    }

    @Override
    public boolean persistEnabled() {
        return false;
    }

    @Override
    protected void onEnable() {
        if (mc.player == null) return;
        ModuleManager.INSTANCE.trace.setEnabled(true);
        ModuleManager.INSTANCE.baseFinder.setEnabled(true);
        level = mc.level;
        lastHealth = mc.player.getHealth();
        waiting = false;
        timer = sent = failures = 0;
    }

    @Override
    public void onTick() {
        if (mc.level != level) {
            // Một số server chuyển thế giới khi RTP
            if (!waiting) {
                stop("Đã đổi thế giới");
                return;
            }
            level = mc.level;
            arrived();
            return;
        }
        float health = mc.player.getHealth();
        if (!mc.player.isAlive() || health < lastHealth) {
            stop("Bạn đang bị sát thương");
            return;
        }
        lastHealth = health;
        timer++;

        if (waiting) {
            if (mc.player.position().distanceTo(before) > 100) {
                arrived();
            } else if (timer > TELEPORT_TIMEOUT) {
                waiting = false;
                timer = 0;
                if (++failures >= 3) stop("/rtp không hoạt động 3 lần liền");
            }
            return;
        }

        // Chờ vài giây cho dữ liệu của chỗ cũ được dọn
        if (timer >= GRACE) {
            int signs = ModuleManager.INSTANCE.trace.signCount();
            int chunks = ModuleManager.INSTANCE.baseFinder.suspiciousCount();
            if (signs >= needSigns.asInt() || chunks >= needChunks.asInt()) {
                stop("Thấy nghi vấn: " + signs + " dấu hiệu, " + chunks + " chunk");
                return;
            }
        }

        // Lần đầu quét ngay tại chỗ đang đứng rồi mới RTP
        if (timer >= scanTime.asInt() * 20) {
            if (sent >= maxTries.asInt()) {
                stop("Đã đủ số lần RTP");
                return;
            }
            before = mc.player.position();
            mc.player.connection.sendCommand("rtp");
            sent++;
            waiting = true;
            timer = 0;
        }
    }

    private void arrived() {
        waiting = false;
        failures = 0;
        timer = 0;
    }

    private void stop(String reason) {
        setEnabled(false);
        ToastManager.show("✔ Dừng RTP · " + reason);
        mc.player.displayClientMessage(Component.literal("[DeepTrace] Dừng RTP: " + reason), false);
    }

    @Override
    public void onRenderHud(GuiGraphics g) {
        String text = waiting ? "Tự động RTP #" + sent + " · đang chờ dịch chuyển"
                : "Tự động RTP #" + sent + " · quét " + Math.max(0, scanTime.asInt() - timer / 20) + "s";
        g.drawCenteredString(mc.font, text, g.guiWidth() / 2, 48, 0xFF35E0E0);
    }
}
