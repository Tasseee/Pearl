package dev.tasseee.pearlpreview;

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
 * Block hits use Minecraft's collision-shape ray trace. Entity and special
 * environment interactions are marked uncertain rather than guessed.
 */
public final class PearlTrajectoryPredictor {
    private static final int MAX_TICKS = 200;
    private static final double GRAVITY = 0.03;
    private static final double AIR_DRAG = 0.99;
    private static final double ENTITY_QUERY_MARGIN = 1.0;
    private static final double ENTITY_HITBOX_INFLATION = 0.3;

    private PearlTrajectoryPredictor() {
    }

    public static Prediction predict(Level level, Entity pearl) {
        Vec3 position = pearl.position();
        Vec3 velocity = pearl.getDeltaMovement();
        Entity owner = pearl instanceof Projectile projectile ? projectile.getOwner() : null;

        for (int tick = 1; tick <= MAX_TICKS; tick++) {
            // Vanilla pearl motion applies gravity, then drag, then position.
            velocity = velocity.add(0.0, -GRAVITY, 0.0).scale(AIR_DRAG);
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

            BlockPos nextBlock = BlockPos.containing(segmentEnd);
            if (!level.getFluidState(nextBlock).isEmpty()
                    || level.getBlockState(nextBlock).is(Blocks.NETHER_PORTAL)
                    || level.getBlockState(nextBlock).is(Blocks.END_PORTAL)
                    || level.getBlockState(nextBlock).is(Blocks.END_GATEWAY)
                    || level.getBlockState(nextBlock).is(Blocks.BUBBLE_COLUMN)) {
                return new Prediction(segmentEnd, tick, false, true);
            }

            final Vec3 segmentStart = position;
            final Vec3 pathEnd = segmentEnd;
            AABB sweptBounds = pearl.getBoundingBox()
                    .expandTowards(segmentEnd.subtract(position))
                    .inflate(ENTITY_QUERY_MARGIN);
            final int currentTick = tick;
            boolean entityMayIntercept = !level.getEntities(
                    pearl,
                    sweptBounds,
                    candidate -> candidate.isPickable()
                            && (candidate != owner || currentTick > 5)
                            && candidate.getBoundingBox()
                                    .inflate(ENTITY_HITBOX_INFLATION)
                                    .clip(segmentStart, pathEnd)
                                    .isPresent()
            ).isEmpty();

            if (entityMayIntercept) {
                return new Prediction(segmentEnd, tick, false, true);
            }

            if (blockHit.getType() != HitResult.Type.MISS) {
                return new Prediction(blockHit.getLocation(), tick, true, false);
            }

            position = next;
        }

        // Reaching the simulation limit is not a confirmed impact. The caller
        // must not render a ghost at this fallback position.
        return new Prediction(position, MAX_TICKS, false, false);
    }

    public record Prediction(Vec3 position, int ticks, boolean hitBlock, boolean entityUncertain) {
    }
}
