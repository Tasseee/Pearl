package dev.tasseee.pearlpreview;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;

public final class PearlPreviewClient implements ClientModInitializer {
    private static final Map<UUID, PearlTrajectoryPredictor.Prediction> PREDICTIONS =
            new ConcurrentHashMap<>();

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

            PREDICTIONS.keySet().removeIf(id ->
                    nearby.stream().noneMatch(entity -> entity.getUUID().equals(id))
            );

            for (Entity pearl : nearby) {
                if (pearl instanceof Projectile projectile && projectile.getOwner() == client.player) {
                    PREDICTIONS.put(
                            pearl.getUUID(),
                            PearlTrajectoryPredictor.predict(client.level, pearl)
                    );
                }
            }
        });

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || client.player == null || PREDICTIONS.isEmpty()) {
                return;
            }

            var dispatcher = client.getEntityRenderDispatcher();
            EntityRenderState ghostState = dispatcher.extractEntity(client.player, 1.0F);

            for (var entry : PREDICTIONS.entrySet()) {
                Entity pearl = client.level.getEntity(entry.getKey());
                if (!(pearl instanceof Projectile projectile)
                        || projectile.getOwner() != client.player) {
                    continue;
                }

                var destination = entry.getValue().position();
                ghostState.x = destination.x;
                ghostState.y = destination.y;
                ghostState.z = destination.z;

                context.matrices().pushPose();
                dispatcher.submit(
                        ghostState,
                        context.worldState().cameraRenderState,
                        destination.x,
                        destination.y,
                        destination.z,
                        context.matrices(),
                        context.commandQueue()
                );
                context.matrices().popPose();
            }
        });

        PearlPreview.LOGGER.info("Pearl Preview client initialized.");
    }
}
