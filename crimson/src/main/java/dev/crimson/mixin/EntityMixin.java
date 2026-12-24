package dev.crimson.mixin;

import dev.crimson.Module;
import dev.crimson.Modules;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
    private void crimson$color(CallbackInfoReturnable<Integer> cir) {
        Module m = Modules.espFor((Entity) (Object) this);
        if (m != null) cir.setReturnValue(m.color());
    }
}
