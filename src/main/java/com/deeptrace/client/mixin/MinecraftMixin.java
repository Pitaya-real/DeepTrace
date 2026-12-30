package com.deeptrace.client.mixin;

import com.deeptrace.client.module.ModuleManager;
import com.deeptrace.client.modules.FreecamModule;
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

    // Đào và đánh vẫn chạy theo hướng nhìn của nhân vật; chỉ chặn dùng đồ nếu người chơi tắt
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void deeptrace$startUseItem(CallbackInfo ci) {
        FreecamModule freecam = ModuleManager.INSTANCE.freecam;
        if (freecam.isEnabled() && !freecam.allowUse.value) ci.cancel();
    }
}
