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
 * Forward estimate from the pearl's live position and velocity.
 *
 * Blocks are checked with the world's collider shapes. Entity collisions and
 * special blocks/fluids are reported as uncertain because their future state
 * cannot be known reliably on the client.
 */
public final class PearlTrajectoryPredictor {
    private static final int MAX_TICKS = 200;
    private static final double GRAVITY = 0.03;
    private static final double AIR_DRAG = 0.99;
    private static final double ENTITY_HITBOX_INFLATION = 0.3;

    private PearlTrajectoryPredictor() {
    }

    public static Prediction predict(Level level, Entity pearl) {
        Vec3 position = pearl.position();
        Vec3 velocity = pearl.getDeltaMovement();
        Entity owner = pearl instanceof Projectile projectile ? projectile.getOwner() : null;

        for (int tick = 1; tick <= MAX_TICKS; tick++) {
            // Ender pearls apply gravity and drag before advancing next tick.
            velocity = velocity.add(0.0, -GRAVITY, 0.0).scale(AIR_DRAG);
            Vec3 next = position.add(velocity);

            BlockHitResult blockHit = level.clip(new ClipContext(
                    position,
                    next,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    pearl
            ));

            if (blockHit.getType() != HitResult.Type.MISS) {
                return new Prediction(blockHit.getLocation(), tick, true, false);
            }

            BlockPos nextBlock = BlockPos.containing(next);
            if (!level.getFluidState(nextBlock).isEmpty()
                    || level.getBlockState(nextBlock).is(Blocks.NETHER_PORTAL)
                    || level.getBlockState(nextBlock).is(Blocks.END_PORTAL)
                    || level.getBlockState(nextBlock).is(Blocks.END_GATEWAY)
                    || level.getBlockState(nextBlock).is(Blocks.BUBBLE_COLUMN)) {
                return new Prediction(next, tick, false, true);
            }

            AABB sweptBounds = pearl.getBoundingBox()
                    .expandTowards(next.subtract(position))
                    .inflate(ENTITY_HITBOX_INFLATION);
            final int currentTick = tick;
            boolean entityMayIntercept = !level.getEntities(
                    pearl,
                    sweptBounds,
                    candidate -> candidate.isPickable()
                            && (candidate != owner || currentTick > 5)
                            && candidate.getBoundingBox()
                                    .inflate(ENTITY_HITBOX_INFLATION)
                                    .clip(position, next)
                                    .isPresent()
            ).isEmpty();

            if (entityMayIntercept) {
                return new Prediction(next, tick, false, true);
            }

            position = next;
        }

        return new Prediction(position, MAX_TICKS, false, false);
    }

    public record Prediction(Vec3 position, int ticks, boolean hitBlock, boolean entityUncertain) {
    }
}
