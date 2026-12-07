package dev.tasseee.pearlpreview.mixin;

import dev.tasseee.pearlpreview.PearlPreviewClient;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "shouldRenderLayers", at = @At("HEAD"), cancellable = true)
    private void pearlpreview$skipOpaqueEquipment(
            AvatarRenderState state,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (PearlPreviewClient.isGhostState(state)) {
            cir.setReturnValue(false);
        }
    }
}
