package com.deeptrace.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Màu dạng #RRGGBBAA. */
public class ColorSetting extends Setting {
    private String hex;

    public ColorSetting(String name, String hex) {
        super(name);
        this.hex = hex;
    }

    public String hex() {
        return hex;
    }

    public boolean set(String text) {
        if (text == null || !text.matches("#?[0-9a-fA-F]{8}")) return false;
        hex = (text.startsWith("#") ? text : "#" + text).toUpperCase();
        return true;
    }

    public int argb() {
        long rgba = Long.parseLong(hex.substring(1), 16);
        return (int) (((rgba & 0xFF) << 24) | (rgba >>> 8));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(hex);
    }

    @Override
    public void fromJson(JsonElement json) {
        set(json.getAsString());
    }
}
