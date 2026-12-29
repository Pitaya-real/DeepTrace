package com.deeptrace.client.mixin;

import com.deeptrace.client.module.ModuleManager;
import com.deeptrace.client.modules.FreecamModule;
import com.deeptrace.client.render.Render;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean detached;
    @Shadow private Vec3 position;
    @Shadow @Final private Quaternionf rotation;

    @Shadow protected abstract void setPosition(Vec3 pos);

    @Shadow protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void deeptrace$setup(CallbackInfo ci) {
        FreecamModule freecam = ModuleManager.INSTANCE.freecam;
        if (freecam.isEnabled()) {
            float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
            setRotation(freecam.yaw, freecam.pitch);
            setPosition(freecam.position(partial));
            detached = true; // để vẫn thấy nhân vật của mình
        }
        Render.cameraPos = position;
        Render.cameraRotation.set(rotation);
    }
}
