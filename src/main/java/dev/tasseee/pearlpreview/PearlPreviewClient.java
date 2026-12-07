package dev.tasseee.pearlpreview;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;

public final class PearlPreviewClient implements ClientModInitializer {
    private static final Map<UUID, PearlTrajectoryPredictor.Prediction> PREDICTIONS =
            new ConcurrentHashMap<>();
    private static final Set<EntityRenderState> SUBMITTING_GHOST_STATES =
            Collections.newSetFromMap(new IdentityHashMap<>());

    public static boolean isGhostState(LivingEntityRenderState state) {
        return SUBMITTING_GHOST_STATES.contains(state);
    }

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null || client.player == null) {
                PREDICTIONS.clear();
                return;
            }

            var nearby = client.level.getEntities(
                    null,
                    client.player.getBoundingBox().inflate(128.0),
                    entity -> entity.getType() == EntityType.ENDER_PEARL
            );

            Set<UUID> activePearls = ConcurrentHashMap.newKeySet();
            for (Entity pearl : nearby) {
                if (pearl instanceof Projectile projectile && projectile.getOwner() == client.player) {
                    activePearls.add(pearl.getUUID());
                    PREDICTIONS.put(
                            pearl.getUUID(),
                            PearlTrajectoryPredictor.predict(client.level, pearl)
                    );
                }
            }
            PREDICTIONS.keySet().removeIf(id -> !activePearls.contains(id));
        });

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || client.player == null || PREDICTIONS.isEmpty()) {
                return;
            }

            var dispatcher = client.getEntityRenderDispatcher();
            for (var entry : PREDICTIONS.entrySet()) {
                PearlTrajectoryPredictor.Prediction prediction = entry.getValue();
                if (prediction.entityUncertain()) {
                    continue;
                }

                EntityRenderState state = dispatcher.extractEntity(client.player, 1.0F);
                if (!(state instanceof LivingEntityRenderState livingState)) {
                    continue;
                }

                var destination = prediction.position();
                state.x = destination.x;
                state.y = destination.y;
                state.z = destination.z;
                state.isInvisible = false;
                state.displayFireAnimation = false;
                state.nameTag = null;
                state.shadowRadius = 0.0F;
                state.shadowPieces.clear();

                SUBMITTING_GHOST_STATES.add(state);
                try {
                    dispatcher.submit(
                            state,
                            context.worldState().cameraRenderState,
                            destination.x,
                            destination.y,
                            destination.z,
                            context.matrices(),
                            context.commandQueue()
                    );
                } finally {
                    SUBMITTING_GHOST_STATES.remove(state);
                }
            }
        });

        PearlPreview.LOGGER.info("Pearl Preview client initialized.");
    }
}
