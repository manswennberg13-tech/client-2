package dev.crimson;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;

public class Module {
    public enum Category { COMBAT, MOVEMENT, PLAYER, RENDER, MISC, STORAGE }

    public static final class Setting {
        public final double min, max;
        public double value;
        Setting(double value, double min, double max) { this.value = value; this.min = min; this.max = max; }
        public void set(double v) { value = Math.max(min, Math.min(max, v)); }
    }

    public final String name;
    public final Category category;
    public final Map<String, Setting> settings = new LinkedHashMap<>();
    public boolean enabled;
    public int key = -1;
    Consumer<MinecraftClient> tick = c -> {}, disable = c -> {};

    Module(String name, Category category) { this.name = name; this.category = category; }

    Module setting(String n, double value, double min, double max) {
        settings.put(n, new Setting(value, min, max));
        return this;
    }
    Module onTick(Consumer<MinecraftClient> t) { tick = t; return this; }
    Module onDisable(Consumer<MinecraftClient> d) { disable = d; return this; }

    public double get(String n) { return settings.get(n).value; }
    public int color() { return ((int) get("Red") << 16) | ((int) get("Green") << 8) | (int) get("Blue"); }

    public void toggle() {
        enabled = !enabled;
        MinecraftClient c = MinecraftClient.getInstance();
        if (!enabled && c.player != null) disable.accept(c);
        Hud.notify(name + (enabled ? " enabled" : " disabled"));
        Config.save();
    }
}
