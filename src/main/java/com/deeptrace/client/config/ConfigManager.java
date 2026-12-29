package com.deeptrace.client.config;

import com.deeptrace.client.module.Module;
import com.deeptrace.client.module.ModuleManager;
import com.deeptrace.client.setting.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ConfigManager {
    private static final Logger LOG = LoggerFactory.getLogger("deeptrace");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("deeptrace.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for (Module module : ModuleManager.INSTANCE.modules) {
                JsonObject data = root.getAsJsonObject(module.id);
                if (data == null) continue;
                if (data.has("key")) module.key = data.get("key").getAsInt();
                JsonObject settings = data.getAsJsonObject("settings");
                if (settings != null) {
                    for (Setting setting : module.settings) {
                        if (settings.has(setting.name)) setting.fromJson(settings.get(setting.name));
                    }
                }
                if (module.persistEnabled() && data.has("enabled")) {
                    module.setEnabled(data.get("enabled").getAsBoolean());
                }
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("Không đọc được {}", FILE, e);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Module module : ModuleManager.INSTANCE.modules) {
            JsonObject data = new JsonObject();
            data.addProperty("enabled", module.persistEnabled() && module.isEnabled());
            data.addProperty("key", module.key);
            JsonObject settings = new JsonObject();
            for (Setting setting : module.settings) settings.add(setting.name, setting.toJson());
            data.add("settings", settings);
            root.add(module.id, data);
        }
        try {
            Files.writeString(FILE, GSON.toJson(root));
        } catch (IOException e) {
            LOG.warn("Không ghi được {}", FILE, e);
        }
    }
}
