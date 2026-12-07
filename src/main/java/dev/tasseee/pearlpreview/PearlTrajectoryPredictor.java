package dev.tasseee.pearlpreview;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Estimates the next ender-pearl collision from the live position and velocity.
 *
 * The simulation starts from the pearl's current synchronized motion, advances
 * one tick at a time, and checks Minecraft collision shapes and nearby entity
 * hitboxes. Environments that need extra vanilla behavior are marked uncertain
 * instead of presenting a guessed destination as exact.
 */
public final class PearlTrajectoryPredictor {
    private static final int MAX_TICKS = 200;
    private static final double GRAVITY = 0.03;
    private static final double AIR_DRAG = 0.99;
    private static final double ENTITY_QUERY_MARGIN = 1.0;
    private static final double ENTITY_HITBOX_INFLATION = 0.3;
    private static final double SAMPLES_PER_BLOCK = 4.0;

    private PearlTrajectoryPredictor() {
    }

    public static Prediction predict(Level level, Entity pearl) {
        Entity owner = pearl instanceof Projectile projectile ? projectile.getOwner() : null;
        return predict(level, pearl, owner);
    }

    /**
     * Simulates a projectile while using an explicit owner for collision
     * filtering. This is useful for client-only previews that must not register
     * themselves as real owned pearls.
     */
    public static Prediction predict(Level level, Entity pearl, Entity owner) {
        Vec3 position = pearl.position();
        Vec3 velocity = pearl.getDeltaMovement();
        List<Vec3> path = new ArrayList<>();
        path.add(position);

        for (int tick = 1; tick <= MAX_TICKS; tick++) {
            // 1.21.11 throwable-projectile motion order: acceleration, drag,
            // then position. This is intentionally applied before the raycast.
            if (!pearl.isNoGravity()) {
                velocity = velocity.add(0.0, -GRAVITY, 0.0);
            }
            velocity = velocity.scale(AIR_DRAG);
            Vec3 next = position.add(velocity);

            BlockHitResult blockHit = level.clip(new ClipContext(
                    position,
                    next,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    pearl
            ));
            Vec3 segmentEnd = blockHit.getType() == HitResult.Type.MISS
                    ? next
                    : blockHit.getLocation();

            path.add(segmentEnd);

            // Water, portals and bubble columns have extra movement/teleport
            // behavior. Stop the estimate rather than inventing their outcome.
            if (crossesSpecialEnvironment(level, position, segmentEnd)) {
                return result(segmentEnd, tick, false, true, path);
            }

            // Follow the pearl's simulated bounding box as it moves away from
            // its real, live position. The owner is ignored only while those
            // boxes still overlap, instead of using an arbitrary tick grace.
            AABB currentPearlBounds = pearl.getBoundingBox()
                    .move(position.subtract(pearl.position()));
            AABB sweptBounds = currentPearlBounds
                    .expandTowards(segmentEnd.subtract(position))
                    .inflate(ENTITY_QUERY_MARGIN);
            boolean ownerStillOverlapping = owner != null
                    && currentPearlBounds.intersects(owner.getBoundingBox());
            final Vec3 segmentStart = position;
            final Vec3 pathEnd = segmentEnd;

            boolean entityMayIntercept = !level.getEntities(
                    pearl,
                    sweptBounds,
                    candidate -> candidate.isPickable()
                            && (candidate != owner || !ownerStillOverlapping)
                            && candidate.getBoundingBox()
                                    .inflate(ENTITY_HITBOX_INFLATION)
                                    .clip(segmentStart, pathEnd)
                                    .isPresent()
            ).isEmpty();

            if (entityMayIntercept) {
                return result(segmentEnd, tick, false, true, path);
            }

            if (blockHit.getType() != HitResult.Type.MISS) {
                return result(blockHit.getLocation(), tick, true, false, path);
            }

            position = next;
        }

        // Reaching the simulation limit is not a confirmed impact. The caller
        // may still draw the estimated path, but must not show a ghost/marker.
        return result(position, MAX_TICKS, false, false, path);
    }

    private static boolean crossesSpecialEnvironment(Level level, Vec3 start, Vec3 end) {
        int samples = Math.max(
                1,
                Math.min(64, (int) Math.ceil(start.distanceTo(end) * SAMPLES_PER_BLOCK))
        );

        for (int i = 0; i <= samples; i++) {
            BlockPos position = BlockPos.containing(start.lerp(end, (double) i / samples));
            if (!level.getFluidState(position).isEmpty()) {
                return true;
            }

            var state = level.getBlockState(position);
            if (state.is(Blocks.NETHER_PORTAL)
                    || state.is(Blocks.END_PORTAL)
                    || state.is(Blocks.END_GATEWAY)
                    || state.is(Blocks.BUBBLE_COLUMN)) {
                return true;
            }
        }

        return false;
    }

    private static Prediction result(
            Vec3 position,
            int ticks,
            boolean hitBlock,
            boolean entityUncertain,
            List<Vec3> path
    ) {
        return new Prediction(position, ticks, hitBlock, entityUncertain, List.copyOf(path));
    }

    public record Prediction(
            Vec3 position,
            int ticks,
            boolean hitBlock,
            boolean entityUncertain,
            List<Vec3> path
    ) {
    }
}
