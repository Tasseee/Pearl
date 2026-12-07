package dev.tasseee.pearlpreview;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side estimate based on the live projectile velocity and vanilla's
 * block collider ray trace. Entity intersections are reported as uncertain.
 */
public final class PearlTrajectoryPredictor {
    private static final int MAX_TICKS = 200;
    private static final double GRAVITY = 0.03;
    private static final double AIR_DRAG = 0.99;

    private PearlTrajectoryPredictor() {
    }

    public static Prediction predict(Level level, Entity pearl) {
        Vec3 position = pearl.position();
        Vec3 velocity = pearl.getDeltaMovement();

        for (int tick = 1; tick <= MAX_TICKS; tick++) {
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

            AABB sweptBounds = pearl.getBoundingBox()
                    .expandTowards(velocity)
                    .inflate(0.15);
            boolean entityMayIntercept = !level.getEntities(
                    pearl,
                    sweptBounds,
                    candidate -> candidate.isPickable()
            ).isEmpty();

            if (entityMayIntercept) {
                return new Prediction(next, tick, false, true);
            }

            position = next;
            velocity = velocity.scale(AIR_DRAG).add(0.0, -GRAVITY, 0.0);
        }

        return new Prediction(position, MAX_TICKS, false, false);
    }

    public record Prediction(Vec3 position, int ticks, boolean hitBlock, boolean entityUncertain) {
    }
}
