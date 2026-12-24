package dev.crimson;

import java.util.*;
import net.minecraft.block.entity.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/** Reads only the block entities in chunks the server has already sent to this client. */
public final class Finder {
    private record Found(BlockPos pos, Module type) {}
    private record Cluster(BlockPos pos, int count, int types) {}
    private static List<Found> found = List.of();
    private static List<Cluster> clusters = List.of();
    private static int cooldown;

    static void register() {
        type("ChestESP", 255, 170, 0);
        type("TrappedChestESP", 255, 60, 60);
        type("BarrelESP", 170, 110, 60);
        type("ShulkerESP", 200, 80, 255);
        type("EnderChestESP", 40, 220, 190);
        type("FurnaceESP", 160, 160, 160);
        type("HopperESP", 90, 120, 255);
        type("DispenserESP", 120, 230, 90); // includes droppers
        Modules.add("BaseFinder", Module.Category.STORAGE)
            .setting("Chunks", 8, 1, 32).setting("MinCount", 8, 2, 50)
            .setting("TracerRange", 128, 16, 512).setting("Thickness", 1, 1, 4)
            .setting("Labels", 1, 0, 1);
    }

    private static void type(String name, int r, int g, int b) {
        Modules.add(name, Module.Category.STORAGE)
            .setting("Red", r, 0, 255).setting("Green", g, 0, 255).setting("Blue", b, 0, 255)
            .setting("Tracer", 0, 0, 1);
    }

    private static String typeOf(BlockEntity e) {
        if (e instanceof TrappedChestBlockEntity) return "TrappedChestESP";
        if (e instanceof ChestBlockEntity) return "ChestESP";
        if (e instanceof BarrelBlockEntity) return "BarrelESP";
        if (e instanceof ShulkerBoxBlockEntity) return "ShulkerESP";
        if (e instanceof EnderChestBlockEntity) return "EnderChestESP";
        if (e instanceof AbstractFurnaceBlockEntity) return "FurnaceESP";
        if (e instanceof HopperBlockEntity) return "HopperESP";
        if (e instanceof DispenserBlockEntity) return "DispenserESP";
        return null;
    }

    /** Scans once a second. Block entity lists are small, so no extra thread is needed. */
    static void tick(MinecraftClient c) {
        if (cooldown-- > 0) return;
        cooldown = 20;
        Module base = Modules.find("BaseFinder");
        int radius = (int) base.get("Chunks");
        List<Found> list = new ArrayList<>();
        List<Cluster> groups = new ArrayList<>();
        var center = c.player.getChunkPos();
        for (int x = center.x - radius; x <= center.x + radius; x++) {
            for (int z = center.z - radius; z <= center.z + radius; z++) {
                if (!(c.world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false) instanceof WorldChunk chunk)) continue;
                int count = 0;
                BlockPos first = null;
                Set<String> types = new HashSet<>();
                for (BlockEntity e : chunk.getBlockEntities().values()) {
                    String name = typeOf(e);
                    if (name == null) continue;
                    Module m = Modules.find(name);
                    if (!m.enabled) continue;
                    list.add(new Found(e.getPos(), m));
                    types.add(name);
                    if (first == null) first = e.getPos();
                    count++;
                }
                if (base.enabled && count >= base.get("MinCount")) groups.add(new Cluster(first, count, types.size()));
            }
        }
        Vec3d here = c.player.getEyePos();
        list.sort(Comparator.comparingDouble(f -> here.squaredDistanceTo(Vec3d.ofCenter(f.pos))));
        groups.sort(Comparator.comparingDouble(g -> here.squaredDistanceTo(Vec3d.ofCenter(g.pos))));
        found = list;
        clusters = groups;
    }

    /** Projects a world position to the screen. Returns null if it is behind the camera. */
    private static int[] project(MinecraftClient c, DrawContext g, BlockPos pos, float delta) {
        Vec3d d = Vec3d.ofCenter(pos).subtract(c.player.getCameraPosVec(delta));
        double yaw = Math.toRadians(c.player.getYaw(delta)), pitch = Math.toRadians(c.player.getPitch(delta));
        double right = -d.x * Math.cos(yaw) - d.z * Math.sin(yaw);
        double flat = -d.x * Math.sin(yaw) + d.z * Math.cos(yaw);
        double forward = flat * Math.cos(pitch) - d.y * Math.sin(pitch);
        double up = d.y * Math.cos(pitch) + flat * Math.sin(pitch);
        if (forward < 0.1) return null;
        double scale = g.getScaledWindowHeight() / 2.0 / Math.tan(Math.toRadians(c.options.getFov().getValue()) / 2);
        return new int[] {(int) (g.getScaledWindowWidth() / 2.0 + right / forward * scale),
            (int) (g.getScaledWindowHeight() / 2.0 - up / forward * scale)};
    }

    private static void line(DrawContext g, int[] to, int thickness, int color) {
        float x = g.getScaledWindowWidth() / 2f, y = g.getScaledWindowHeight() / 2f;
        float dx = to[0] - x, dy = to[1] - y;
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().rotate((float) Math.atan2(dy, dx));
        g.fill(0, 0, (int) Math.min(Math.hypot(dx, dy), 4000), thickness, color);
        g.getMatrices().popMatrix();
    }

    static void render(DrawContext g, float delta) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null || c.options.hudHidden) return;
        Module base = Modules.find("BaseFinder");
        int drawn = 0;
        for (Found f : found) {
            if (!f.type.enabled) continue;
            int[] p = project(c, g, f.pos, delta);
            if (p == null) continue;
            int color = 0xFF000000 | f.type.color();
            double dist = Math.sqrt(c.player.squaredDistanceTo(Vec3d.ofCenter(f.pos)));
            if (f.type.get("Tracer") >= 0.5 && dist <= base.get("TracerRange"))
                line(g, p, (int) base.get("Thickness"), color);
            g.fill(p[0] - 3, p[1] - 3, p[0] + 3, p[1] - 2, color);
            g.fill(p[0] - 3, p[1] + 2, p[0] + 3, p[1] + 3, color);
            g.fill(p[0] - 3, p[1] - 2, p[0] - 2, p[1] + 2, color);
            g.fill(p[0] + 2, p[1] - 2, p[0] + 3, p[1] + 2, color);
            if (base.get("Labels") >= 0.5) g.drawTextWithShadow(c.textRenderer, (int) dist + "m", p[0] + 5, p[1] - 4, color);
            if (++drawn >= 200) break; // nearest 200 only, to protect FPS
        }
        if (!base.enabled) return;
        int y = 30;
        g.drawTextWithShadow(c.textRenderer, "Possible bases: " + clusters.size(), 4, y, 0xFF000000 | Modules.gui.color());
        for (Cluster k : clusters.subList(0, Math.min(5, clusters.size()))) {
            y += 10;
            g.drawTextWithShadow(c.textRenderer, k.pos.getX() + " " + k.pos.getY() + " " + k.pos.getZ() + "  "
                + k.count + " containers, " + k.types + " types, "
                + (int) Math.sqrt(c.player.squaredDistanceTo(Vec3d.ofCenter(k.pos))) + "m", 4, y, 0xFFFFFFFF);
        }
    }

    static void clear() { found = List.of(); clusters = List.of(); cooldown = 0; }
}
