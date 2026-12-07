package dev.tasseee.pearlpreview.mixin;

import dev.tasseee.pearlpreview.PearlPreviewClient;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Shadow
    public abstract Identifier getTextureLocation(LivingEntityRenderState state);

    @Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true)
    private void pearlpreview$useTranslucentSkin(
            LivingEntityRenderState state,
            boolean showBody,
            boolean translucent,
            boolean showOutline,
            CallbackInfoReturnable<RenderType> cir
    ) {
        if (PearlPreviewClient.isGhostState(state) && showBody && !showOutline) {
            cir.setReturnValue(RenderTypes.entityTranslucent(getTextureLocation(state)));
        }
    }

    @Inject(method = "getModelTint", at = @At("HEAD"), cancellable = true)
    private void pearlpreview$applyGhostAlpha(
            LivingEntityRenderState state,
            CallbackInfoReturnable<Integer> cir
    ) {
        if (PearlPreviewClient.isGhostState(state)) {
            // Keep RGB white so the original skin colors are unchanged;
            // only the alpha channel is reduced to 50%.
            cir.setReturnValue(0x80FFFFFF);
        }
    }
}
