package dev.simulated_team.simulated.mixin.lodestone_compat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.simulated_team.simulated.content.navigation_targets.lodestone_compass_compatability.ClientLodestonePositions;
import dev.simulated_team.simulated.index.SimDataComponents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngleState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.UUID;

// PORT-NOTE(mc26.1): CompassItemPropertyFunction is gone; compass angle now lives in
// CompassAngleState.calculate(stack, level, seed, owner). Same behaviour as the old mixin:
// a compass tracking a sub-level points at the sub-level's tracked position.
@Mixin(CompassAngleState.class)
public abstract class CompassAngleStateMixin {

    @Shadow
    protected abstract float getRotationTowardsCompassTarget(ItemOwner owner, long ticks, BlockPos pos);

    @Shadow
    protected abstract float getRandomlySpinningRotation(int seed, long ticks);

    @WrapMethod(method = "calculate")
    private float simulated$prioritizeTracker(final ItemStack stack, final ClientLevel level, final int seed, final ItemOwner owner, final Operation<Float> original) {
        if (stack.has(SimDataComponents.LODESTONE_COMPASS_SUBLEVEL_TRACKER)) {
            final UUID trackerID = stack.get(SimDataComponents.LODESTONE_COMPASS_SUBLEVEL_TRACKER);
            final ClientLodestonePositions positions = ClientLodestonePositions.clientPositions.get(level);

            final Vector3d pos = positions.CLIENT_LODESTONE_MAP.get(trackerID);
            if (pos != null) {
                return this.getRotationTowardsCompassTarget(owner, level.getGameTime(), BlockPos.containing(pos.x, pos.y, pos.z));
            } else {
                return this.getRandomlySpinningRotation(seed, level.getGameTime());
            }
        }

        return original.call(stack, level, seed, owner);
    }
}
