package dev.crimson.mixin;

import dev.crimson.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class ClientMixin {
    @Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
    private void crimson$esp(Entity e, CallbackInfoReturnable<Boolean> cir) {
        if (Modules.espFor(e) != null) cir.setReturnValue(true);
    }
}
