package com.deeptrace.client.mixin;

import com.deeptrace.client.module.ModuleManager;
import com.deeptrace.client.modules.PlayerEspModule;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    /** Khi dùng camera tự do, chuột xoay camera chứ không xoay nhân vật. */
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void deeptrace$turn(double dx, double dy, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && ModuleManager.INSTANCE.freecam.isEnabled()) {
            ModuleManager.INSTANCE.freecam.turn(dx, dy);
            ci.cancel();
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void deeptrace$glowColor(CallbackInfoReturnable<Integer> cir) {
        PlayerEspModule esp = ModuleManager.INSTANCE.playerEsp;
        if (esp.glows((Entity) (Object) this)) cir.setReturnValue(esp.color.argb() & 0xFFFFFF);
    }
}
