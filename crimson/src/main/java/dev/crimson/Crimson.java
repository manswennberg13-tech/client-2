package dev.crimson;

import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class Crimson implements ClientModInitializer {
    private final Set<Integer> held = new HashSet<>();
    private boolean attackWasDown;

    @Override
    public void onInitializeClient() {
        Modules.register();
        Config.load();
        HudElementRegistry.addLast(Identifier.of("crimson", "hud"), (g, counter) -> { Finder.render(g, counter.getTickProgress(false)); Hud.render(g); });

        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (c.player == null || c.world == null) { Finder.clear(); return; }
            Finder.tick(c);
            if (c.currentScreen == null) {
                if (pressed(c, GLFW.GLFW_KEY_RIGHT_SHIFT)) c.setScreen(new ClickGui());
                for (Module m : Modules.ALL) if (m.key >= 0 && pressed(c, m.key)) m.toggle();
                boolean down = c.options.attackKey.isPressed();
                if (down && !attackWasDown) Hud.clicks.add(System.currentTimeMillis());
                attackWasDown = down;
            }
            for (Module m : Modules.ALL) if (m.enabled && c.player != null) m.tick.accept(c);
        });
    }

    /** True only on the tick a key goes down. */
    private boolean pressed(net.minecraft.client.MinecraftClient c, int key) {
        if (!InputUtil.isKeyPressed(c.getWindow(), key)) { held.remove(key); return false; }
        return held.add(key);
    }
}
