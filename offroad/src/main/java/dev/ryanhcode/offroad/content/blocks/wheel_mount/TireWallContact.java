package dev.ryanhcode.offroad.content.blocks.wheel_mount;

import dev.ryanhcode.offroad.index.OffroadItems;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Side contact for raycast tire mounts, separate from their vertical suspension. */
final class TireWallContact {
    private static final double SKIN = 1.0 / 64.0;
    private static final double MIN_PLANAR_SPEED = 0.02;
    private static final double MAX_SUBSTEP_LOOKAHEAD = 2.0;
    private static final double MAX_RECOVERY_SPEED = 0.8;
    private Direction lastWall;
    private BlockPos lastWallBlock;

    static double treadHalfWidth(final ItemStack stack) {
        // Width of the rubber tread, excluding the decorative shaft. The built-in
        // roller, cutter and custom tire components retain their existing behavior.
        if (stack.is(OffroadItems.SMALL_TIRE.asItem())) return 5.0 / 16.0;
        if (stack.is(OffroadItems.TIRE.asItem()) || stack.is(OffroadItems.LARGE_TIRE.asItem())
                || stack.is(OffroadItems.MONSTROUS_TIRE.asItem())) return 7.0 / 16.0;
        return 0.0;
    }

    void clear() {
        this.lastWall = null;
        this.lastWallBlock = null;
    }

    void preventWallPenetration(
            final Level level, final Pose3dc pose, final MassData mass, final RigidBodyHandle handle,
            final Vec3 center, final Vector3dc tread, final Vector3dc axle,
            final double radius, final double halfWidth, final double timeStep
    ) {
        if (halfWidth <= 0.0 || !(radius > 0.0 && radius <= 2.0) || !(timeStep > 0.0)) {
            this.clear();
            return;
        }

        final Vector3d localCenter = JOMLConversion.toJOML(center);
        // Keep the contact point intact: the overload without a destination overwrites it.
        final Vector3d velocity = pose.transformNormalInverse(Sable.HELPER.getVelocity(level, localCenter, new Vector3d()));
        final double planarSpeed = Math.hypot(velocity.x(), velocity.z());
        if (!Double.isFinite(planarSpeed)) return;

        final Vec3 worldCenter = pose.transformPosition(center);
        BlockHitResult hit = null;
        if (this.lastWall != null) {
            // Keep checking a touching face when yaw or steering redirects the
            // axle's motion along that face instead of into it.
            final Vec3 previousNormal = Vec3.atLowerCornerOf(this.lastWall.getUnitVec3i());
            final Vector3d localNormal = pose.transformNormalInverse(JOMLConversion.toJOML(previousNormal));
            final double support = support(tread, axle, localNormal, radius, halfWidth);
            final double closing = Math.max(0.0, -velocity.dot(localNormal));
            final Vec3 reach = previousNormal.scale(support + Math.min(closing * timeStep, MAX_SUBSTEP_LOOKAHEAD) + SKIN);
            hit = clipWall(level, worldCenter, worldCenter.subtract(reach));
            if (hit != null && hit.getDirection() != this.lastWall) hit = null;
            if (hit == null && this.lastWallBlock != null) {
                // In a glancing hit the axle can move past a column's edge
                // while the shoulder of the tread is still touching that face.
                // Keep one extra probe toward the last hit block, not three
                // probes on every freely rolling wheel.
                final Vec3 worldAxle = JOMLConversion.toMojang(pose.transformNormal(new Vector3d(axle)));
                final Vec3 tangent = worldAxle.subtract(previousNormal.scale(worldAxle.dot(previousNormal)));
                final Vec3 towardBlock = Vec3.atCenterOf(this.lastWallBlock).subtract(worldCenter);
                final double sign = Math.signum(towardBlock.dot(tangent));
                if (sign != 0.0 && tangent.lengthSqr() > 1e-6) {
                    final Vec3 shoulder = worldCenter.add(tangent.scale(sign * halfWidth * 0.95));
                    hit = clipWall(level, shoulder, shoulder.subtract(reach));
                    if (hit != null && hit.getDirection() != this.lastWall) hit = null;
                }
            }
        }
        if (hit == null && planarSpeed >= MIN_PLANAR_SPEED) {
            final Vector3d travel = new Vector3d(velocity.x() / planarSpeed, 0.0, velocity.z() / planarSpeed);
            final double rolling = Math.abs(travel.dot(tread));
            final double sideways = Math.abs(travel.dot(axle));
            // Intersection with the tread at axle height. Low curbs still use
            // the separate suspension model instead of becoming side walls.
            final double extent = Math.min(rolling > 1e-8 ? radius / rolling : Double.POSITIVE_INFINITY,
                    sideways > 1e-8 ? halfWidth / sideways : Double.POSITIVE_INFINITY);
            final Vec3 worldTravel = JOMLConversion.toMojang(pose.transformNormal(travel));
            hit = clipWall(level, worldCenter, worldCenter.add(
                    worldTravel.scale(extent + Math.min(planarSpeed * timeStep, MAX_SUBSTEP_LOOKAHEAD) + SKIN)));
        }

        if (hit == null) {
            this.clear();
            return;
        }
        this.lastWall = hit.getDirection();
        this.lastWallBlock = hit.getBlockPos();

        final Vec3 wallNormal = Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i());
        final Vector3d localNormal = pose.transformNormalInverse(JOMLConversion.toJOML(wallNormal));
        final double closingSpeed = -velocity.dot(localNormal);
        final double clearance = worldCenter.subtract(hit.getLocation()).dot(wallNormal)
                - support(tread, axle, localNormal, radius, halfWidth);
        final double allowedSpeed = clearance >= 0.0 ? Math.max(0.0, clearance - SKIN) / timeStep
                : -Math.min(MAX_RECOVERY_SPEED, -clearance * 0.25 / timeStep);
        final double inverseMass = mass.getInverseNormalMass(localCenter, localNormal);
        if (closingSpeed > allowedSpeed && Double.isFinite(inverseMass) && inverseMass > 1e-9) {
            // Only the normal impulse changes. Correct shallow overlaps
            // gradually; don't launch the cart or teleport old saved builds.
            handle.applyImpulseAtPoint(localCenter, localNormal.mul((closingSpeed - allowedSpeed) / inverseMass));
        }
    }

    private static double support(final Vector3dc tread, final Vector3dc axle, final Vector3dc normal,
                                  final double radius, final double halfWidth) {
        return radius * Math.hypot(normal.dot(tread), normal.y()) + halfWidth * Math.abs(normal.dot(axle));
    }

    private static BlockHitResult clipWall(final Level level, final Vec3 from, final Vec3 to) {
        final ClipContext clip = new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty());
        // World-space endpoints, terrain only. Other moving plots would need
        // their own equal and opposite response; do not treat them as walls.
        ((ClipContextExtension) clip).sable$setDoNotProject(true);
        final BlockHitResult hit = level.clip(clip);
        return hit.getType() == HitResult.Type.BLOCK && !hit.isInside() && hit.getDirection().getAxis() != Direction.Axis.Y
                ? hit : null;
    }
}
