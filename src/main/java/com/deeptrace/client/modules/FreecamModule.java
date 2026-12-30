package com.deeptrace.client.modules;

import com.deeptrace.client.module.Category;
import com.deeptrace.client.module.Module;
import com.deeptrace.client.render.Render;
import com.deeptrace.client.setting.BooleanSetting;
import com.deeptrace.client.setting.NumberSetting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public class FreecamModule extends Module {
    private final NumberSetting speed = add(new NumberSetting("Tốc độ (block/giây)", 12, 2, 60, 1));
    public final BooleanSetting allowUse = add(new BooleanSetting("Cho phép đặt/dùng đồ", false));

    public float yaw;
    public float pitch;
    private Vec3 pos = Vec3.ZERO;
    private Vec3 previous = Vec3.ZERO;
    private ClientLevel level;

    public FreecamModule() {
        super("freecam", "Camera tự do", "Bay bằng WASD, phím cách và Shift", Category.OBSERVE, GLFW.GLFW_KEY_R);
    }

    @Override
    public boolean persistEnabled() {
        return false;
    }

    @Override
    protected void onEnable() {
        if (mc.player == null) return;
        level = mc.level;
        pos = previous = mc.player.getEyePosition();
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
        mc.player.input = new ClientInput(); // nhân vật đứng yên
    }

    @Override
    protected void onDisable() {
        if (mc.player != null) mc.player.input = new KeyboardInput(mc.options);
    }

    @Override
    public void onTick() {
        if (mc.level != level || !mc.player.isAlive()) {
            setEnabled(false);
            return;
        }
        previous = pos;
        if (mc.screen != null) return;

        double forward = axis(mc.options.keyUp.isDown(), mc.options.keyDown.isDown());
        double side = axis(mc.options.keyRight.isDown(), mc.options.keyLeft.isDown());
        double up = axis(mc.options.keyJump.isDown(), mc.options.keyShift.isDown());
        double rad = Math.toRadians(yaw);
        double tilt = Math.toRadians(pitch);
        Vec3 look = new Vec3(-Math.sin(rad) * Math.cos(tilt), -Math.sin(tilt), Math.cos(rad) * Math.cos(tilt));
        Vec3 right = new Vec3(-Math.cos(rad), 0, -Math.sin(rad));
        Vec3 move = look.scale(forward).add(right.scale(side)).add(0, up, 0);
        if (move.lengthSqr() < 1.0E-6) return;
        double step = speed.get() / 20.0 * (mc.options.keySprint.isDown() ? 2.5 : 1);
        pos = pos.add(move.normalize().scale(step));
    }

    /** Viền vàng ở block nhân vật đang nhắm (không phải block camera nhìn). */
    @Override
    public void onRenderWorld() {
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            Render.box(new AABB(hit.getBlockPos()).inflate(0.005), 0xFFFFD447, 2.5f);
        }
    }

    private static double axis(boolean positive, boolean negative) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    public void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90, 90);
    }

    public Vec3 position(float partial) {
        return previous.lerp(pos, partial);
    }
}
