package cat.client.mixin;

import cat.client.CatClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class LookMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void freelook(double dx, double dy, CallbackInfo ci) {
        if (CatClient.looking && (Object) this == MinecraftClient.getInstance().player) {
            CatClient.lookYaw += (float) dx * 0.15f;
            CatClient.lookPitch = Math.max(-90, Math.min(90, CatClient.lookPitch + (float) dy * 0.15f));
            ci.cancel();
        }
    }
}
