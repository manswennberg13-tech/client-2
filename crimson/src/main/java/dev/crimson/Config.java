package dev.crimson;

import com.google.gson.*;
import java.nio.file.*;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("crimson.json");
    /** Panel positions and widths: category -> {x, y, width}. */
    static final Map<String, int[]> panels = new HashMap<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    static void load() {
        if (!Files.exists(FILE)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for (Module m : Modules.ALL) {
                JsonObject o = root.getAsJsonObject(m.name);
                if (o == null) continue;
                m.enabled = o.get("enabled").getAsBoolean();
                m.key = o.get("key").getAsInt();
                m.settings.forEach((n, s) -> { if (o.has(n)) s.set(o.get(n).getAsDouble()); });
            }
            JsonObject p = root.getAsJsonObject("_panels");
            if (p != null) p.entrySet().forEach(e -> panels.put(e.getKey(), GSON.fromJson(e.getValue(), int[].class)));
        } catch (Exception e) {
            System.err.println("[Crimson] Bad config, using defaults: " + e);
        }
    }

    static void save() {
        JsonObject root = new JsonObject();
        for (Module m : Modules.ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("key", m.key);
            m.settings.forEach((n, s) -> o.addProperty(n, s.value));
            root.add(m.name, o);
        }
        root.add("_panels", GSON.toJsonTree(panels));
        try { Files.writeString(FILE, GSON.toJson(root)); }
        catch (Exception e) { System.err.println("[Crimson] Save failed: " + e); }
    }
}
