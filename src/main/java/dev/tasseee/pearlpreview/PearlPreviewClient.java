package dev.tasseee.pearlpreview;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;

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
                PREDICTIONS.put(
                        pearl.getUUID(),
                        PearlTrajectoryPredictor.predict(client.level, pearl)
                );
            }
        });

        PearlPreview.LOGGER.info("Pearl Preview client initialized.");
    }

    static Map<UUID, PearlTrajectoryPredictor.Prediction> getPredictions() {
        return Map.copyOf(PREDICTIONS);
    }
}
