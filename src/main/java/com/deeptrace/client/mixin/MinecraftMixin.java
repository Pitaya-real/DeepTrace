package com.deeptrace.client.mixin;

import com.deeptrace.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void deeptrace$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (ModuleManager.INSTANCE.playerEsp.glows(entity)) cir.setReturnValue(true);
    }

    // Không cho nhân vật đánh/đào/dùng đồ khi đang điều khiển camera tự do
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void deeptrace$startAttack(CallbackInfoReturnable<Boolean> cir) {
        if (ModuleManager.INSTANCE.freecam.isEnabled()) cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void deeptrace$continueAttack(boolean attacking, CallbackInfo ci) {
        if (ModuleManager.INSTANCE.freecam.isEnabled()) ci.cancel();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void deeptrace$startUseItem(CallbackInfo ci) {
        if (ModuleManager.INSTANCE.freecam.isEnabled()) ci.cancel();
    }
}
