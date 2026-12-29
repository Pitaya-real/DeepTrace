package com.deeptrace.client.modules;

import com.deeptrace.client.module.Category;
import com.deeptrace.client.module.Module;
import com.deeptrace.client.render.Render;
import com.deeptrace.client.setting.BooleanSetting;
import com.deeptrace.client.setting.ColorSetting;
import com.deeptrace.client.setting.NumberSetting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public class PlayerEspModule extends Module {
    private final BooleanSetting glow = add(new BooleanSetting("Viền sáng", true));
    private final BooleanSetting box = add(new BooleanSetting("Khung hộp", true));
    private final BooleanSetting health = add(new BooleanSetting("Thanh máu", true));
    private final BooleanSetting skeleton = add(new BooleanSetting("Bộ xương", false));
    private final NumberSetting range = add(new NumberSetting("Tầm nhìn (m)", 128, 16, 512, 8));
    public final ColorSetting color = add(new ColorSetting("Màu", "#35E0E0FF"));

    public PlayerEspModule() {
        super("playeresp", "Đánh dấu người chơi", "Viền sáng, khung, thanh máu hoặc bộ xương", Category.OBSERVE, -1);
    }

    private boolean isTarget(Entity entity) {
        return entity instanceof AbstractClientPlayer && entity != mc.player && entity.isAlive()
                && !entity.isSpectator() && mc.player != null && entity.distanceTo(mc.player) <= range.get();
    }

    public boolean glows(Entity entity) {
        return isEnabled() && glow.value && isTarget(entity);
    }

    private float partial() {
        return mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    @Override
    public void onRenderWorld() {
        float partial = partial();
        for (AbstractClientPlayer player : mc.level.players()) {
            if (!isTarget(player)) continue;
            Vec3 offset = player.getPosition(partial).subtract(player.position());
            if (box.value) Render.box(player.getBoundingBox().move(offset), color.argb(), 2f);
            if (skeleton.value && !player.isSwimming() && !player.isFallFlying() && !player.isSleeping()) {
                drawSkeleton(player, partial);
            }
        }
    }

    private void drawSkeleton(AbstractClientPlayer p, float partial) {
        Vec3 base = p.getPosition(partial);
        float yaw = (float) Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
        boolean crouch = p.isCrouching();
        double hipY = crouch ? 0.6 : 0.75;
        double neckY = crouch ? 1.15 : 1.45;
        double lean = crouch ? 0.25 : 0;
        double swing = Math.sin(p.walkAnimation.position(partial) * 0.6662)
                * Math.min(1, p.walkAnimation.speed(partial)) * 0.35;

        Vec3 hip = local(base, yaw, 0, hipY, -lean);
        Vec3 neck = local(base, yaw, 0, neckY, 0);
        int c = color.argb();
        Render.line(hip, neck, c, 2f);
        Render.line(neck, local(base, yaw, 0, neckY + 0.35, 0), c, 2f);
        for (int side : new int[] {-1, 1}) {
            Vec3 pelvis = local(base, yaw, side * 0.13, hipY, -lean);
            Vec3 shoulder = local(base, yaw, side * 0.35, neckY - 0.05, 0);
            Render.line(hip, pelvis, c, 2f);
            Render.line(pelvis, local(base, yaw, side * 0.13, 0, side * swing - lean), c, 2f);
            Render.line(neck, shoulder, c, 2f);
            Render.line(shoulder, local(base, yaw, side * 0.38, neckY - 0.7, -side * swing), c, 2f);
        }
    }

    /** Điểm theo hệ trục của thân: x = ngang, z = phía trước. */
    private static Vec3 local(Vec3 base, float yaw, double x, double y, double z) {
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        return base.add(-x * cos - z * sin, y, -x * sin + z * cos);
    }

    @Override
    public void onRenderHud(GuiGraphics g) {
        if (!health.value) return;
        float partial = partial();
        for (AbstractClientPlayer player : mc.level.players()) {
            if (!isTarget(player)) continue;
            float[] p = Render.project(g, player.getPosition(partial).add(0, player.getBbHeight() + 0.55, 0));
            if (p == null) continue;
            float ratio = Mth.clamp(player.getHealth() / player.getMaxHealth(), 0, 1);
            int x = (int) p[0] - 20;
            int y = (int) p[1] - 6;
            int bar = 0xFF000000 | ((int) (255 * (1 - ratio)) << 16) | ((int) (255 * ratio) << 8) | 0x30;
            g.fill(x - 1, y - 1, x + 41, y + 4, 0xC0000000);
            g.fill(x, y, x + (int) (40 * ratio), y + 3, bar);
            g.drawCenteredString(mc.font,
                    player.getName().getString() + " " + Math.round(player.getHealth() + player.getAbsorptionAmount()),
                    x + 20, y - 11, 0xFFFFFFFF);
        }
    }
}
