package dev.tasseee.pearlpreview.mixin;

import dev.tasseee.pearlpreview.PearlPreviewClient;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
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
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void pearlpreview$appendTotemRefillTimer(
            Avatar entity,
            AvatarRenderState state,
            float tickProgress,
            CallbackInfo ci
    ) {
        if (!(entity instanceof Player player)) {
            return;
        }

        String refillLabel = PearlPreviewClient.getTotemRefillLabel(player);
        if (refillLabel != null) {
            Component label = Component.literal(refillLabel);
            state.nameTag = state.nameTag == null
                    ? label
                    : Component.empty()
                            .append(state.nameTag)
                            .append(Component.literal("  "))
                            .append(label);
        }
    }

}
