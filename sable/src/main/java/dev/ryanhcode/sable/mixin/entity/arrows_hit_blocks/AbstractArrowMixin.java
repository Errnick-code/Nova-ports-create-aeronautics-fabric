package dev.ryanhcode.sable.mixin.entity.arrows_hit_blocks;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.mixinhelpers.CanFallAtleastHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fixes the delta movement that arrows get & the direction they face when they hit blocks
 */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin extends Entity {

    @Shadow
    public abstract boolean isInGround();

    public AbstractArrowMixin(final EntityType<?> entityType, final Level level) {
        super(entityType, level);
    }

    @Redirect(method = "onHitBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
    private void sable$setPos(final AbstractArrow arrow,
                              final Vec3 position,
                              @Local(argsOnly = true) final BlockHitResult blockHitResult,
                              @Share("difference") final LocalRef<Vec3> differenceRef) {
        final SubLevel subLevel = Sable.HELPER.getContaining(this.level(), blockHitResult.getLocation());

        if (subLevel == null) {
            arrow.setPos(position);
            return;
        }

        // The arrow may already be in plot coordinates (after a previous tick's
        // transform) while the hit location comes back in world coordinates, or
        // vice versa. Normalize both into plot space before diffing, otherwise
        // the difference is a ~20-million-block vector that teleports the arrow
        // into double-transformed coordinates where it never renders again.
        final Vec3 arrowPos = this.position();
        final Vec3 localPosition = Sable.HELPER.getContaining(this.level(), arrowPos) == subLevel
                ? arrowPos
                : subLevel.logicalPose().transformPositionInverse(arrowPos);
        final Vec3 hitLocation = blockHitResult.getLocation();
        final Vec3 localHit = Sable.HELPER.getContaining(this.level(), hitLocation) == subLevel
                ? hitLocation
                : subLevel.logicalPose().transformPositionInverse(hitLocation);
        final Vec3 diff = localHit.subtract(localPosition);

        if (!this.level().isClientSide() && !this.isInGround()) {
            final Vec3 localImpulse = subLevel.logicalPose().transformNormalInverse(this.getDeltaMovement());
            // A corrupted arrow velocity (e.g. plot/world mixups) must never reach
            // the physics body: a giant or NaN impulse destroys the sub-level pose.
            final double impulseLengthSqr = localImpulse.lengthSqr();
            if (Double.isFinite(impulseLengthSqr) && impulseLengthSqr <= 100.0) {
                RigidBodyHandle.of((ServerSubLevel) subLevel).applyImpulseAtPoint(localPosition, localImpulse);
            } else {
                Sable.LOGGER.warn("Skipping implausible arrow impulse {} from arrow at {}", localImpulse, localPosition);
            }
        }

        differenceRef.set(diff);
        arrow.setPos(localPosition.subtract(diff.normalize().scale(0.05F)));
    }

    @Redirect(method = "onHitBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void sable$setDeltaMovement(final AbstractArrow arrow,
                                        final Vec3 movement,
                                        @Share("difference") final LocalRef<Vec3> differenceRef) {
        final Vec3 difference = differenceRef.get();
        if (difference == null) {
            arrow.setDeltaMovement(movement);
            return;
        }

        // The difference is a small penetration-depth vector (hit point minus
        // arrow-local position). Anything large means the hit location and the
        // arrow position are in different coordinate spaces; feeding that into
        // velocity creates a railgun arrow that corrupts sub-level collision.
        // Clamp it back to a harmless bounce-off.
        final double lenSqr = difference.lengthSqr();
        if (!Double.isFinite(lenSqr) || lenSqr > 1.0) {
            Sable.LOGGER.warn("Clamping implausible arrow difference {} at {}", difference, this.position());
            arrow.setDeltaMovement(lenSqr > 1.0E-8 ? difference.normalize().scale(0.05) : Vec3.ZERO);
        } else {
            arrow.setDeltaMovement(difference);
        }

        final Vec3 vec3 = this.getDeltaMovement();
        final double d = vec3.horizontalDistance();
        this.setXRot((float) (Mth.atan2(vec3.y, d) * 57.2957763671875));
        this.setYRot((float) (Mth.atan2(vec3.x, vec3.z) * 57.2957763671875));

        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Inject(method = "startFalling", at = @At("TAIL"))
    private void sable$startFalling(final CallbackInfo ci) {
        final SubLevel subLevel = Sable.HELPER.getContaining(this);
        
        if (subLevel != null) {
            EntitySubLevelUtil.kickEntity(subLevel, this);
        }
    }

    @Redirect(method = "shouldFall", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean sable$noCollision(final Level level, final AABB aabb) {
        final boolean original = level.noCollision(this, aabb);

        if (!original) return false;

        return CanFallAtleastHelper.canFallAtleastWithSubLevels(level, aabb) == null;
    }
}
