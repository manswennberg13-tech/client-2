package dev.crimson;

import dev.crimson.Module.Category;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    public static LivingEntity target;
    private static long nextClick;
    private static int stealDelay;

    static Module gui, hud, playerEsp, itemEsp, entityEsp;

    static Module add(String n, Category c) {
        Module m = new Module(n, c);
        ALL.add(m);
        return m;
    }

    private static Module esp(String n, int r, int g, int b) {
        return add(n, Category.RENDER).setting("Range", 64, 8, 256)
            .setting("Red", r, 0, 255).setting("Green", g, 0, 255).setting("Blue", b, 0, 255);
    }

    public static Module espFor(Entity e) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || e == c.player) return null;
        Module m = e instanceof PlayerEntity ? playerEsp
            : e instanceof ItemEntity ? itemEsp
            : e instanceof MobEntity ? entityEsp : null;
        if (m == null || !m.enabled) return null;
        double r = m.get("Range");
        return c.player.squaredDistanceTo(e) <= r * r ? m : null;
    }

    private static LivingEntity nearest(MinecraftClient c, double range) {
        LivingEntity best = null;
        double bestSq = range * range;
        for (Entity e : c.world.getEntities()) {
            if (!(e instanceof LivingEntity l) || e == c.player || !l.isAlive()
                || e instanceof ArmorStandEntity || !c.player.canSee(e)) continue;
            double d = c.player.squaredDistanceTo(e);
            if (d <= bestSq) { best = l; bestSq = d; }
        }
        return best;
    }

    private static void face(MinecraftClient c, Entity e, float maxStep) {
        Vec3d d = e.getBoundingBox().getCenter().subtract(c.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        float dy = MathHelper.wrapDegrees(yaw - c.player.getYaw());
        float dp = pitch - c.player.getPitch();
        c.player.setYaw(c.player.getYaw() + MathHelper.clamp(dy, -maxStep, maxStep));
        c.player.setPitch(c.player.getPitch() + MathHelper.clamp(dp, -maxStep, maxStep));
    }

    private static void attack(MinecraftClient c, Entity e) {
        c.interactionManager.attackEntity(c.player, e);
        c.player.swingHand(Hand.MAIN_HAND);
    }

    static void register() {
        add("KillAura", Category.COMBAT).setting("Range", 3, 1, 3).setting("Rotate", 30, 0, 180).onTick(c -> {
            if (c.currentScreen != null) return;
            LivingEntity t = nearest(c, Modules.find("KillAura").get("Range"));
            if (t == null) return;
            target = t;
            face(c, t, (float) Modules.find("KillAura").get("Rotate"));
            if (c.player.getAttackCooldownProgress(0.5f) >= 1f) attack(c, t);
        });
        add("AimAssist", Category.COMBAT).setting("Range", 4, 1, 6).setting("Speed", 4, 1, 20).onTick(c -> {
            if (c.currentScreen != null || !c.options.attackKey.isPressed()) return;
            LivingEntity t = nearest(c, find("AimAssist").get("Range"));
            if (t != null) { target = t; face(c, t, (float) find("AimAssist").get("Speed")); }
        });
        add("AutoClicker", Category.COMBAT).setting("CPS", 10, 1, 20).onTick(c -> {
            if (c.currentScreen != null || !c.options.attackKey.isPressed()) return;
            long now = System.currentTimeMillis();
            if (now >= nextClick && c.crosshairTarget instanceof EntityHitResult hit) {
                attack(c, hit.getEntity());
                nextClick = now + (long) (1000 / find("AutoClicker").get("CPS"));
            }
        });

        add("Sprint", Category.MOVEMENT).onTick(c -> {
            if (c.options.forwardKey.isPressed() && !c.player.horizontalCollision) c.player.setSprinting(true);
        });
        add("Fly", Category.MOVEMENT).setting("Speed", 0.5, 0.1, 2).onTick(c -> {
            double s = find("Fly").get("Speed");
            var in = c.player.input.playerInput;
            double f = (in.forward() ? 1 : 0) - (in.backward() ? 1 : 0);
            double side = (in.left() ? 1 : 0) - (in.right() ? 1 : 0);
            double yaw = Math.toRadians(c.player.getYaw());
            double y = (in.jump() ? s : 0) - (in.sneak() ? s : 0);
            c.player.setVelocity((-Math.sin(yaw) * f + Math.cos(yaw) * side) * s, y,
                (Math.cos(yaw) * f + Math.sin(yaw) * side) * s);
        });
        add("Spider", Category.MOVEMENT).onTick(c -> {
            if (!c.player.horizontalCollision) return;
            Vec3d v = c.player.getVelocity();
            c.player.setVelocity(v.x, 0.2, v.z);
        });
        add("Step", Category.MOVEMENT).setting("Height", 1, 0.6, 2)
            .onTick(c -> c.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT).setBaseValue(find("Step").get("Height")))
            .onDisable(c -> c.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT).setBaseValue(0.6));

        add("AutoTool", Category.PLAYER).onTick(c -> {
            if (!c.options.attackKey.isPressed() || !(c.crosshairTarget instanceof BlockHitResult hit)) return;
            var state = c.world.getBlockState(hit.getBlockPos());
            if (state.isAir()) return;
            var inv = c.player.getInventory();
            int best = inv.getSelectedSlot();
            for (int i = 0; i < 9; i++)
                if (inv.getStack(i).getMiningSpeedMultiplier(state) > inv.getStack(best).getMiningSpeedMultiplier(state)) best = i;
            inv.setSelectedSlot(best);
        });
        add("ChestStealer", Category.PLAYER).setting("Delay", 3, 1, 20).onTick(c -> {
            if (!(c.currentScreen instanceof GenericContainerScreen screen) || stealDelay-- > 0) return;
            var h = screen.getScreenHandler();
            for (int i = 0; i < h.getRows() * 9; i++) {
                if (!h.getSlot(i).hasStack()) continue;
                c.interactionManager.clickSlot(h.syncId, i, 0, SlotActionType.QUICK_MOVE, c.player);
                stealDelay = (int) find("ChestStealer").get("Delay");
                return;
            }
        });

        playerEsp = esp("PlayerESP", 220, 30, 45);
        entityEsp = esp("EntityESP", 255, 150, 0);
        itemEsp = esp("ItemESP", 80, 200, 255);
        add("FullBright", Category.RENDER)
            .onTick(c -> c.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false)))
            .onDisable(c -> c.player.removeStatusEffect(StatusEffects.NIGHT_VISION));

        hud = add("HUD", Category.MISC);
        hud.enabled = true;
        add("TargetHUD", Category.MISC);
        Finder.register();
        gui = add("Theme", Category.MISC).setting("Red", 165, 0, 255).setting("Green", 20, 0, 255).setting("Blue", 35, 0, 255);
    }

    public static Module find(String name) {
        for (Module m : ALL) if (m.name.equals(name)) return m;
        throw new IllegalArgumentException(name);
    }
}
