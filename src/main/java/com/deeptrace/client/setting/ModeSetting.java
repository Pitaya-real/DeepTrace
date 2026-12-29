package com.deeptrace.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;

public class ModeSetting extends Setting {
    public final List<String> modes;
    private int index;

    public ModeSetting(String name, String... modes) {
        super(name);
        this.modes = List.of(modes);
    }

    public String get() {
        return modes.get(index);
    }

    public void cycle() {
        index = (index + 1) % modes.size();
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        int found = modes.indexOf(json.getAsString());
        if (found >= 0) index = found;
    }
}
