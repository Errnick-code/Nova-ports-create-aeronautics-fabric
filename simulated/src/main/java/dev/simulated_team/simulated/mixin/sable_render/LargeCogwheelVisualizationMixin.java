package dev.simulated_team.simulated.mixin.sable_render;

import com.zurrtum.create.AllBlocks;
import com.zurrtum.create.client.flywheel.api.visualization.BlockEntityVisualizer;
import com.zurrtum.create.client.flywheel.lib.visualization.VisualizationHelper;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = VisualizationHelper.class, remap = false)
public abstract class LargeCogwheelVisualizationMixin {
    @Inject(method = "getVisualizer(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lcom/zurrtum/create/client/flywheel/api/visualization/BlockEntityVisualizer;",
            at = @At("HEAD"), cancellable = true)
    private static void simulated$useBufferedLargeCogwheel(
            final BlockEntity blockEntity,
            final CallbackInfoReturnable<BlockEntityVisualizer<?>> cir
    ) {
        if (blockEntity.getLevel() instanceof ClientLevel && blockEntity.getBlockState().is(AllBlocks.LARGE_COGWHEEL)) {
            // Create Fly 6.0.9-4's LargeCogVisual can be invisible while still
            // suppressing its working block-entity renderer. Opt out of both
            // instancing and suppression for this one block in the client world.
            cir.setReturnValue(null);
        }
    }
}
