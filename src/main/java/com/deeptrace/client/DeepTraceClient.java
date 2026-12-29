package com.deeptrace.client;

import com.deeptrace.client.config.ConfigManager;
import com.deeptrace.client.gui.ToastManager;
import com.deeptrace.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.resources.Identifier;

public class DeepTraceClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModuleManager modules = ModuleManager.INSTANCE;
        ConfigManager.load();

        ClientTickEvents.END_CLIENT_TICK.register(modules::tick);
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> modules.trace.onEntityLoad(entity));
        WorldRenderEvents.END_EXTRACTION.register(context -> modules.renderWorld());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("deeptrace", "hud"), (graphics, delta) -> {
            modules.renderHud(graphics);
            ToastManager.render(graphics);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ConfigManager.save());
    }
}
