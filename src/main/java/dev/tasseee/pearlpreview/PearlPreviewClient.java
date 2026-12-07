package dev.tasseee.pearlpreview;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;

public final class PearlPreviewClient implements ClientModInitializer {
    private static final double TRACKING_RANGE = 128.0;

    private static final Map<UUID, ActivePrediction> PREDICTIONS =
            new ConcurrentHashMap<>();
    private static final Map<UUID, EntityRenderState> GHOST_RENDER_STATES =
            new ConcurrentHashMap<>();
    private static final Set<EntityRenderState> SUBMITTING_GHOST_STATES =
            Collections.newSetFromMap(new IdentityHashMap<>());

    public static boolean isGhostState(LivingEntityRenderState state) {
        return SUBMITTING_GHOST_STATES.contains(state);
    }

    @Override
    public void onInitializeClient() {
        PearlPreviewConfig.load();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null || client.player == null) {
                PREDICTIONS.clear();
                GHOST_RENDER_STATES.clear();
                return;
            }

            var nearby = client.level.getEntities(
                    (Entity) null,
                    client.player.getBoundingBox().inflate(TRACKING_RANGE),
                    entity -> entity.getType() == EntityType.ENDER_PEARL
            );

            Set<UUID> activePearls = ConcurrentHashMap.newKeySet();
            for (Entity pearl : nearby) {
                if (!(pearl instanceof Projectile projectile)
                        || !(projectile.getOwner() instanceof Player owner)) {
                    continue;
                }

                // Deliberately do not filter out client.player here: own pearls
                // and pearls thrown by every other tracked player are included.
                activePearls.add(pearl.getUUID());
                PREDICTIONS.put(
                        pearl.getUUID(),
                        new ActivePrediction(
                                owner,
                                PearlTrajectoryPredictor.predict(client.level, pearl)
                        )
                );
            }
            PREDICTIONS.keySet().removeIf(id -> !activePearls.contains(id));
            GHOST_RENDER_STATES.keySet().removeIf(id -> !activePearls.contains(id));
        });

        // Build a fresh player render state for each pearl during the extraction
        // phase. Every preview therefore keeps the thrower's current skin,
        // model variant, clothing layers and animation state.
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || client.player == null || PREDICTIONS.isEmpty()) {
                GHOST_RENDER_STATES.clear();
                return;
            }

            var dispatcher = client.getEntityRenderDispatcher();
            Map<UUID, EntityRenderState> prepared = new ConcurrentHashMap<>();

            for (var entry : PREDICTIONS.entrySet()) {
                ActivePrediction active = entry.getValue();
                PearlTrajectoryPredictor.Prediction prediction = active.trajectory();

                // Render only confirmed block impacts. Simulation timeouts and
                // uncertain entity/environment collisions must not look exact.
                if (!prediction.hitBlock() || prediction.entityUncertain()) {
                    continue;
                }

                EntityRenderState state = dispatcher.extractEntity(active.owner(), 1.0F);
                if (!(state instanceof LivingEntityRenderState)) {
                    continue;
                }

                var destination = prediction.position();
                state.x = destination.x;
                state.y = destination.y;
                state.z = destination.z;
                state.isInvisible = false;
                state.displayFireAnimation = false;
                state.nameTag = PearlPreviewConfig.isCountdownEnabled()
                        ? Component.literal(String.format(
                                Locale.ROOT,
                                "%.1fs",
                                prediction.ticks() / 20.0
                        ))
                        : null;
                state.shadowRadius = 0.0F;
                state.shadowPieces.clear();
                prepared.put(entry.getKey(), state);
            }

            GHOST_RENDER_STATES.clear();
            GHOST_RENDER_STATES.putAll(prepared);
        });

        // Submit during the entity pass, with camera-relative coordinates.
        WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
            if (GHOST_RENDER_STATES.isEmpty()) {
                return;
            }

            var camera = context.worldState().cameraRenderState;
            var cameraPosition = camera.pos;
            var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();

            for (EntityRenderState state : GHOST_RENDER_STATES.values()) {
                if (!(state instanceof LivingEntityRenderState)) {
                    continue;
                }

                SUBMITTING_GHOST_STATES.add(state);
                try {
                    dispatcher.submit(
                            state,
                            camera,
                            state.x - cameraPosition.x,
                            state.y - cameraPosition.y,
                            state.z - cameraPosition.z,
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

    private record ActivePrediction(
            Player owner,
            PearlTrajectoryPredictor.Prediction trajectory
    ) {
    }
}
