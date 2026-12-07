package dev.tasseee.pearlpreview;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public final class PearlPreviewClient implements ClientModInitializer {
    private static final double TRACKING_RANGE = 128.0;
    private static final double GHOST_SMOOTHING = 0.45;
    private static final double MARKER_HALF_SIZE = 0.28;

    private static final Map<UUID, ActivePrediction> PREDICTIONS =
            new ConcurrentHashMap<>();
    private static final Map<UUID, ObservedPearl> OBSERVED_REAL_PEARLS =
            new ConcurrentHashMap<>();
    private static final Map<UUID, TotemRefillStatus> TOTEM_REFILL_STATES =
            new ConcurrentHashMap<>();
    private static final long TOTEM_LABEL_DURATION_TICKS = 60L;
    private static final Map<UUID, EntityRenderState> GHOST_RENDER_STATES =
            new ConcurrentHashMap<>();
    private static final Map<UUID, Vec3> SMOOTHED_GHOST_POSITIONS =
            new ConcurrentHashMap<>();
    private static final Set<EntityRenderState> SUBMITTING_GHOST_STATES =
            Collections.newSetFromMap(new IdentityHashMap<>());

    public static boolean isGhostState(LivingEntityRenderState state) {
        return SUBMITTING_GHOST_STATES.contains(state);
    }

    /**
     * Returns a short-lived label after another player's offhand totem
     * disappears and a new totem is observed in that slot.
     */
    public static String getTotemRefillLabel(Player player) {
        if (player == null || !PearlPreviewConfig.isTotemRefillEnabled()) {
            return null;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return null;
        }

        TotemRefillStatus status = TOTEM_REFILL_STATES.get(player.getUUID());
        if (status == null
                || status.labelExpiresAtTick() < client.level.getGameTime()) {
            return null;
        }

        return String.format(
                Locale.ROOT,
                "Totem: %.1fs",
                status.lastRefillSeconds()
        );
    }

    private static void updateTotemRefillTracking(Minecraft client) {
        long gameTime = client.level.getGameTime();
        Set<UUID> nearbyPlayers = ConcurrentHashMap.newKeySet();

        var trackedPlayers = client.level.getEntities(
                (Entity) null,
                client.player.getBoundingBox().inflate(TRACKING_RANGE),
                entity -> entity instanceof Player
        );

        for (Entity trackedEntity : trackedPlayers) {
            if (!(trackedEntity instanceof Player other)) {
                continue;
            }

            // Include the local player as well: the local inventory updates
            // make our own offhand totem transitions observable too.
            UUID id = other.getUUID();
            nearbyPlayers.add(id);
            boolean hasOffhandTotem = other.getOffhandItem().is(Items.TOTEM_OF_UNDYING);

            TOTEM_REFILL_STATES.compute(id, (ignored, previous) -> {
                if (previous == null) {
                    // Establish a baseline; joining while already holding a
                    // totem must not create a fake refill measurement.
                    return new TotemRefillStatus(hasOffhandTotem, -1L, 0.0, -1L);
                }

                if (previous.hasOffhandTotem() && !hasOffhandTotem) {
                    // The equipped totem disappeared (usually after popping).
                    return new TotemRefillStatus(
                            false,
                            gameTime,
                            previous.lastRefillSeconds(),
                            -1L
                    );
                }

                if (!previous.hasOffhandTotem()
                        && hasOffhandTotem
                        && previous.refillStartedAtTick() >= 0L) {
                    double elapsedSeconds = Math.max(
                            1L,
                            gameTime - previous.refillStartedAtTick()
                    ) / 20.0;
                    return new TotemRefillStatus(
                            true,
                            -1L,
                            elapsedSeconds,
                            gameTime + TOTEM_LABEL_DURATION_TICKS
                    );
                }

                return new TotemRefillStatus(
                        hasOffhandTotem,
                        previous.refillStartedAtTick(),
                        previous.lastRefillSeconds(),
                        previous.labelExpiresAtTick()
                );
            });
        }

        TOTEM_REFILL_STATES.keySet().removeIf(id -> !nearbyPlayers.contains(id));
    }

    @Override
    public void onInitializeClient() {
        PearlPreviewConfig.load();

        KeyMapping openSettingsKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.pearlpreview.open_settings",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_O,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pearlpreview", "main"))
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null || client.player == null) {
                PREDICTIONS.clear();
                GHOST_RENDER_STATES.clear();
                SMOOTHED_GHOST_POSITIONS.clear();
                OBSERVED_REAL_PEARLS.clear();
                TOTEM_REFILL_STATES.clear();
                return;
            }

            updateTotemRefillTracking(client);

            var nearby = client.level.getEntities(
                    (Entity) null,
                    client.player.getBoundingBox().inflate(TRACKING_RANGE),
                    entity -> entity.getType() == EntityType.ENDER_PEARL
            );

            Set<UUID> activePearls = ConcurrentHashMap.newKeySet();
            Map<UUID, ObservedPearl> observedThisTick = new ConcurrentHashMap<>();
            boolean ownPearlInFlight = false;
            for (Entity pearl : nearby) {
                if (!(pearl instanceof Projectile projectile)
                        || !(projectile.getOwner() instanceof Player owner)) {
                    continue;
                }

                boolean ownPearl = owner == client.player;
                if (ownPearl) {
                    // This remains true even when own previews are disabled:
                    // a held preview must not reappear before the real pearl lands.
                    ownPearlInFlight = true;
                }

                PearlTrajectoryPredictor.Prediction prediction =
                        PearlTrajectoryPredictor.predict(client.level, pearl);
                observedThisTick.put(
                        pearl.getUUID(),
                        new ObservedPearl(prediction, pearl.position())
                );

                if ((ownPearl && !PearlPreviewConfig.isOwnPearlsEnabled())
                        || (!ownPearl && !PearlPreviewConfig.isOtherPearlsEnabled())) {
                    continue;
                }

                activePearls.add(pearl.getUUID());
                PREDICTIONS.put(
                        pearl.getUUID(),
                        new ActivePrediction(owner, prediction)
                );
            }

            // A real projectile disappearing close to its predicted block
            // impact is treated as an arrival. A pearl merely leaving the
            // tracking radius is ignored because its last position is not
            // close to the predicted impact point.
            if (PearlPreviewConfig.isArrivalEffectEnabled()) {
                for (var entry : OBSERVED_REAL_PEARLS.entrySet()) {
                    if (observedThisTick.containsKey(entry.getKey())) {
                        continue;
                    }

                    ObservedPearl last = entry.getValue();
                    PearlTrajectoryPredictor.Prediction prediction = last.prediction();
                    boolean confirmedNearbyArrival = prediction.hitBlock()
                            && !prediction.entityUncertain()
                            && last.position().distanceTo(prediction.position()) <= 3.0
                            && client.player.position().distanceTo(last.position()) <= 64.0;
                    if (confirmedNearbyArrival) {
                        spawnArrivalEffect(client.level, prediction.position());
                    }
                }
            }
            OBSERVED_REAL_PEARLS.clear();
            OBSERVED_REAL_PEARLS.putAll(observedThisTick);

            // Add a local, non-spawned projectile estimate while the player
            // holds an ender pearl in either hand. Divergence is zero here:
            // the preview shows the intended center line, while the actual
            // server throw has a tiny randomized spread.
            ItemStack heldPearl = client.player.getMainHandItem().is(Items.ENDER_PEARL)
                    ? client.player.getMainHandItem()
                    : client.player.getOffhandItem().is(Items.ENDER_PEARL)
                            ? client.player.getOffhandItem()
                            : null;

            // After a real throw, keep showing that projectile's preview
            // until it disappears on impact/teleport. Only then resume the
            // held-item preview, so the two previews never compete.
            if (PearlPreviewConfig.isHeldPreviewEnabled()
                    && PearlPreviewConfig.isOwnPearlsEnabled()
                    && heldPearl != null
                    && !ownPearlInFlight) {
                UUID heldPreviewId = UUID.nameUUIDFromBytes(
                        ("pearlpreview:held:" + client.player.getUUID())
                                .getBytes(StandardCharsets.UTF_8)
                );

                // Keep the preview projectile detached from the player's
                // real owned-pearl tracking. The explicit owner is passed to the
                // predictor only for correct owner-hit filtering.
                ThrownEnderpearl simulatedPearl =
                        new ThrownEnderpearl(EntityType.ENDER_PEARL, client.level);
                simulatedPearl.setItem(heldPearl.copy());
                simulatedPearl.setPos(
                        client.player.getX(),
                        client.player.getEyeY() - 0.1,
                        client.player.getZ()
                );
                simulatedPearl.shootFromRotation(
                        client.player,
                        client.player.getXRot(),
                        client.player.getYRot(),
                        0.0F,
                        1.5F,
                        0.0F
                );

                activePearls.add(heldPreviewId);
                PREDICTIONS.put(
                        heldPreviewId,
                        new ActivePrediction(
                                client.player,
                                PearlTrajectoryPredictor.predict(
                                        client.level,
                                        simulatedPearl,
                                        client.player
                                )
                        )
                );
            }

            while (openSettingsKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new PearlPreviewConfigScreen(null));
                }
            }

            PREDICTIONS.keySet().removeIf(id -> !activePearls.contains(id));
            GHOST_RENDER_STATES.keySet().removeIf(id -> !activePearls.contains(id));
            SMOOTHED_GHOST_POSITIONS.keySet().removeIf(id -> !activePearls.contains(id));
        });

        // Build fresh render states during extraction. Each preview uses the
        // thrower's skin and model, while its destination is gently interpolated.
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || client.player == null || PREDICTIONS.isEmpty()
                    || !PearlPreviewConfig.isGhostEnabled()) {
                GHOST_RENDER_STATES.clear();
                SMOOTHED_GHOST_POSITIONS.clear();
                return;
            }

            var dispatcher = client.getEntityRenderDispatcher();
            Map<UUID, EntityRenderState> prepared = new ConcurrentHashMap<>();
            Set<UUID> renderableGhosts = ConcurrentHashMap.newKeySet();

            for (var entry : PREDICTIONS.entrySet()) {
                ActivePrediction active = entry.getValue();
                PearlTrajectoryPredictor.Prediction prediction = active.trajectory();

                // A hard timeout is not a destination. Entity/environment
                // interceptions can still provide a useful approximate point
                // for the countdown, so keep a ghost label with an "~" prefix.
                if (!prediction.hitBlock()
                        && (!prediction.entityUncertain() || prediction.path().size() < 2)) {
                    SMOOTHED_GHOST_POSITIONS.remove(entry.getKey());
                    continue;
                }

                EntityRenderState state = dispatcher.extractEntity(active.owner(), 1.0F);
                if (!(state instanceof LivingEntityRenderState)) {
                    continue;
                }

                Vec3 destination = prediction.position();
                Vec3 displayPosition = SMOOTHED_GHOST_POSITIONS.compute(
                        entry.getKey(),
                        (id, previous) -> previous == null
                                ? destination
                                : previous.lerp(destination, GHOST_SMOOTHING)
                );
                renderableGhosts.add(entry.getKey());

                state.x = displayPosition.x;
                state.y = displayPosition.y;
                state.z = displayPosition.z;
                state.isInvisible = false;
                state.displayFireAnimation = false;
                state.nameTag = PearlPreviewConfig.isCountdownEnabled()
                        ? Component.literal((prediction.entityUncertain() ? "~" : "")
                                + String.format(
                                        Locale.ROOT,
                                        "%.1fs",
                                        Math.max(0.0, prediction.ticks() / 20.0)
                                ))
                        : null;
                state.shadowRadius = 0.0F;
                state.shadowPieces.clear();
                prepared.put(entry.getKey(), state);
            }

            SMOOTHED_GHOST_POSITIONS.keySet().removeIf(id -> !renderableGhosts.contains(id));
            GHOST_RENDER_STATES.clear();
            GHOST_RENDER_STATES.putAll(prepared);
        });

        // Draw the simulated trajectory and impact marker, then submit all
        // player ghosts. Line vertices are camera-relative like entity submits.
        WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
            if (PREDICTIONS.isEmpty() && GHOST_RENDER_STATES.isEmpty()) {
                return;
            }

            var camera = context.worldState().cameraRenderState;
            var cameraPosition = camera.pos;

            if (PearlPreviewConfig.isTrajectoryEnabled() && !PREDICTIONS.isEmpty()) {
                VertexConsumer lines = context.consumers().getBuffer(RenderTypes.linesTranslucent());
                PoseStack.Pose pose = context.matrices().last();

                for (ActivePrediction active : PREDICTIONS.values()) {
                    PearlTrajectoryPredictor.Prediction prediction = active.trajectory();
                    var path = prediction.path();
                    if (path.size() < 2) {
                        continue;
                    }

                    boolean uncertain = prediction.entityUncertain() || !prediction.hitBlock();
                    int red = uncertain ? 255 : 70;
                    int green = uncertain ? 150 : 205;
                    int blue = uncertain ? 65 : 255;
                    int alpha = 220;

                    for (int i = 1; i < path.size(); i++) {
                        addLine(
                                lines,
                                pose,
                                cameraPosition,
                                path.get(i - 1),
                                path.get(i),
                                red,
                                green,
                                blue,
                                alpha
                        );
                    }

                    if (prediction.hitBlock()
                            && !prediction.entityUncertain()
                            && PearlPreviewConfig.isMarkerEnabled()) {
                        drawImpactMarker(lines, pose, cameraPosition, prediction.position());
                    }
                }
            }

            if (GHOST_RENDER_STATES.isEmpty()) {
                return;
            }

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

    private static void spawnArrivalEffect(net.minecraft.world.level.Level level, Vec3 position) {
        // Compact portal-colored burst at the confirmed landing position.
        for (int i = 0; i < 16; i++) {
            double angle = (Math.PI * 2.0 * i) / 16.0;
            double radius = 0.18 + (i % 3) * 0.08;
            double x = position.x + Math.cos(angle) * radius;
            double z = position.z + Math.sin(angle) * radius;
            double y = position.y + 0.12 + (i % 4) * 0.12;

            level.addParticle(
                    ParticleTypes.PORTAL,
                    x, y, z,
                    Math.cos(angle) * 0.025,
                    0.035 + (i % 3) * 0.015,
                    Math.sin(angle) * 0.025
            );
            if (i % 2 == 0) {
                level.addParticle(
                        ParticleTypes.END_ROD,
                        x, y, z,
                        Math.cos(angle) * 0.012,
                        0.045,
                        Math.sin(angle) * 0.012
                );
            }
        }
    }

    private static void drawImpactMarker(
            VertexConsumer lines,
            PoseStack.Pose pose,
            Vec3 cameraPosition,
            Vec3 center
    ) {
        double size = MARKER_HALF_SIZE;
        addLine(
                lines, pose, cameraPosition,
                center.add(-size, 0.0, 0.0), center.add(size, 0.0, 0.0),
                255, 215, 70, 255
        );
        addLine(
                lines, pose, cameraPosition,
                center.add(0.0, -size, 0.0), center.add(0.0, size, 0.0),
                255, 215, 70, 255
        );
        addLine(
                lines, pose, cameraPosition,
                center.add(0.0, 0.0, -size), center.add(0.0, 0.0, size),
                255, 215, 70, 255
        );
    }

    private static void addLine(
            VertexConsumer lines,
            PoseStack.Pose pose,
            Vec3 cameraPosition,
            Vec3 start,
            Vec3 end,
            int red,
            int green,
            int blue,
            int alpha
    ) {
        Vec3 direction = end.subtract(start);
        double length = direction.length();
        if (length < 1.0E-5) {
            return;
        }

        float normalX = (float) (direction.x / length);
        float normalY = (float) (direction.y / length);
        float normalZ = (float) (direction.z / length);

        lines.addVertex(
                        pose,
                        (float) (start.x - cameraPosition.x),
                        (float) (start.y - cameraPosition.y),
                        (float) (start.z - cameraPosition.z)
                )
                .setColor(red, green, blue, alpha)
                .setNormal(pose, normalX, normalY, normalZ)
                .setLineWidth(1.0F);

        lines.addVertex(
                        pose,
                        (float) (end.x - cameraPosition.x),
                        (float) (end.y - cameraPosition.y),
                        (float) (end.z - cameraPosition.z)
                )
                .setColor(red, green, blue, alpha)
                .setNormal(pose, normalX, normalY, normalZ)
                .setLineWidth(1.0F);
    }

    private record ActivePrediction(
            Player owner,
            PearlTrajectoryPredictor.Prediction trajectory
    ) {
    }

    private record ObservedPearl(
            PearlTrajectoryPredictor.Prediction prediction,
            Vec3 position
    ) {
    }

    private record TotemRefillStatus(
            boolean hasOffhandTotem,
            long refillStartedAtTick,
            double lastRefillSeconds,
            long labelExpiresAtTick
    ) {
    }
}
