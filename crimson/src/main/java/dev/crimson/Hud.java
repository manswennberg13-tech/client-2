package dev.crimson;

import java.util.ArrayDeque;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class Hud {
    private record Note(String text, long until) {}
    private static final ArrayDeque<Note> notes = new ArrayDeque<>();
    static final ArrayDeque<Long> clicks = new ArrayDeque<>();

    static void notify(String text) {
        notes.addLast(new Note(text, System.currentTimeMillis() + 2000));
        while (notes.size() > 5) notes.removeFirst();
    }

    static void render(DrawContext g) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.options.hudHidden || !Modules.hud.enabled) return;
        var font = c.textRenderer;
        int accent = 0xFF000000 | Modules.gui.color();
        long now = System.currentTimeMillis();
        clicks.removeIf(t -> now - t > 1000);
        notes.removeIf(n -> n.until < now);

        var entry = c.getNetworkHandler() == null ? null : c.getNetworkHandler().getPlayerListEntry(c.player.getUuid());
        g.drawTextWithShadow(font, "CRIMSON", 4, 4, accent);
        g.drawTextWithShadow(font, "FPS " + c.getCurrentFps() + "  Ping " + (entry == null ? 0 : entry.getLatency())
            + "ms  CPS " + clicks.size(), 4, 15, 0xFFFFFFFF);

        int y = 4;
        for (Module m : Modules.ALL) {
            if (!m.enabled || m == Modules.hud || m == Modules.gui) continue;
            g.drawTextWithShadow(font, m.name, g.getScaledWindowWidth() - font.getWidth(m.name) - 4, y, accent);
            y += 10;
        }
        y = g.getScaledWindowHeight() - 16;
        for (Note n : notes) {
            int x = g.getScaledWindowWidth() - font.getWidth(n.text) - 12;
            g.fill(x, y, g.getScaledWindowWidth() - 4, y + 13, 0xD0101010);
            g.fill(x, y, x + 2, y + 13, accent);
            g.drawTextWithShadow(font, n.text, x + 5, y + 3, 0xFFFFFFFF);
            y -= 15;
        }
        var t = Modules.target;
        if (Modules.find("TargetHUD").enabled && t != null && t.isAlive() && c.player.squaredDistanceTo(t) < 64) {
            int x = g.getScaledWindowWidth() / 2 + 20, ty = g.getScaledWindowHeight() / 2 + 20;
            g.fill(x, ty, x + 120, ty + 30, 0xD0101010);
            g.drawTextWithShadow(font, t.getName(), x + 4, ty + 4, 0xFFFFFFFF);
            g.drawTextWithShadow(font, String.format("%.1fm  %.1f HP", c.player.distanceTo(t), t.getHealth()), x + 4, ty + 15, 0xFFBBBBBB);
            g.fill(x + 4, ty + 26, x + 4 + (int) (112 * Math.min(1f, t.getHealth() / t.getMaxHealth())), ty + 28, accent);
        }
    }
}
