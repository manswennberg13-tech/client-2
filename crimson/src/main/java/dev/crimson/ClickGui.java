package dev.crimson;

import java.util.*;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Left: toggle. Right: settings. Middle: bind key. Drag headers to move, right edge of header to resize. */
public class ClickGui extends Screen {
    private static final int ROW = 15;
    private final Set<Module> open = new HashSet<>();
    private final Map<Module, Float> anim = new HashMap<>();
    private Module binding;
    private String search = "";
    private Module.Setting sliding;
    private int[] dragging, resizing;
    private int sliderX, sliderW, offX, offY;

    ClickGui() { super(Text.literal("Crimson")); }

    private int[] panel(Module.Category cat) {
        return Config.panels.computeIfAbsent(cat.name(), k -> new int[] {10 + (cat.ordinal() % 4) * 105, 30 + (cat.ordinal() / 4) * 130, 100});
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        int accent = 0xFF000000 | Modules.gui.color();
        g.drawTextWithShadow(textRenderer, "Search: " + search + "_", 10, 12, 0xFFFFFFFF);
        for (var cat : Module.Category.values()) {
            int[] p = panel(cat);
            int x = p[0], y = p[1], w = p[2];
            g.fill(x, y, x + w, y + ROW, accent);
            g.drawTextWithShadow(textRenderer, cat.name(), x + 4, y + 4, 0xFFFFFFFF);
            y += ROW;
            for (Module m : Modules.ALL) {
                if (m.category != cat || !m.name.toLowerCase().contains(search)) continue;
                float a = anim.getOrDefault(m, 0f);
                a += ((m.enabled ? 1f : 0f) - a) * Math.min(1f, delta * 0.4f);
                anim.put(m, a);
                boolean hover = mx >= x && mx < x + w && my >= y && my < y + ROW;
                g.fill(x, y, x + w, y + ROW, hover ? 0xF0262020 : 0xF0121010);
                g.fill(x, y, x + 2 + (int) ((w - 2) * a), y + ROW, (accent & 0xFFFFFF) | 0x50000000);
                g.drawTextWithShadow(textRenderer, binding == m ? "Press a key..." : m.name, x + 5, y + 4, 0xFFFFFFFF);
                y += ROW;
                if (!open.contains(m)) continue;
                for (var e : m.settings.entrySet()) {
                    var s = e.getValue();
                    g.fill(x, y, x + w, y + ROW, 0xF00A0909);
                    g.fill(x, y + ROW - 2, x + (int) (w * (s.value - s.min) / (s.max - s.min)), y + ROW, accent);
                    g.drawTextWithShadow(textRenderer, s.max == 1 && s.min == 0 ? e.getKey() + (s.value >= 0.5 ? " ON" : " OFF") : String.format("%s %.1f", e.getKey(), s.value), x + 6, y + 3, 0xFFBBBBBB);
                    y += ROW;
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        for (var cat : Module.Category.values()) {
            int[] p = panel(cat);
            int x = p[0], y = p[1], w = p[2];
            if (mx < x || mx >= x + w) continue;
            if (my >= y && my < y + ROW) {
                if (mx > x + w - 8) resizing = p;
                else { dragging = p; offX = (int) mx - x; offY = (int) my - y; }
                return true;
            }
            y += ROW;
            for (Module m : Modules.ALL) {
                if (m.category != cat || !m.name.toLowerCase().contains(search)) continue;
                if (my >= y && my < y + ROW) {
                    if (click.button() == 1) { if (!open.remove(m)) open.add(m); }
                    else if (click.button() == 2) binding = m;
                    else m.toggle();
                    return true;
                }
                y += ROW;
                if (!open.contains(m)) continue;
                for (var s : m.settings.values()) {
                    if (my >= y && my < y + ROW) {
                        if (s.max == 1 && s.min == 0) s.set(s.value >= 0.5 ? 0 : 1);
                        else { sliding = s; sliderX = x; sliderW = w; slide(mx); }
                        return true;
                    }
                    y += ROW;
                }
            }
        }
        return false;
    }

    private void slide(double mx) {
        sliding.set(sliding.min + (mx - sliderX) / sliderW * (sliding.max - sliding.min));
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (sliding != null) slide(click.x());
        if (dragging != null) {
            dragging[0] = Math.max(0, Math.min(width - dragging[2], (int) click.x() - offX));
            dragging[1] = Math.max(0, Math.min(height - ROW, (int) click.y() - offY));
        }
        if (resizing != null) resizing[2] = Math.max(80, Math.min(180, (int) click.x() - resizing[0]));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        sliding = null; dragging = null; resizing = null;
        Config.save();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (binding != null) {
            binding.key = input.key() == GLFW.GLFW_KEY_ESCAPE ? -1 : input.key();
            binding = null;
            Config.save();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (binding == null) search += input.asString().toLowerCase();
        return true;
    }

    @Override public void removed() { Config.save(); }
    @Override public boolean shouldPause() { return false; }
}
