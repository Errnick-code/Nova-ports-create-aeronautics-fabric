package dev.ryanhcode.sable.mixin.sublevel_render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.plot.SubLevelContainerHolder;
import dev.ryanhcode.sable.sublevel.render.SubLevelCogwheelRenderPolicy;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerCogwheelMixin {
    @WrapOperation(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
    private RenderShape sable$useDynamicPlotCogwheel(
            final BlockState state,
            final Operation<RenderShape> original,
            @Local(argsOnly = true) final RenderSectionRegion region,
            @Local(argsOnly = true) final SectionPos section,
            @Local(ordinal = 2) final BlockPos blockPos
    ) {
        final RenderShape shape = original.call(state);
        if (shape != RenderShape.MODEL || !SubLevelCogwheelRenderPolicy.isPlainCogwheel(state)) {
            return shape;
        }

        final SubLevelContainer container = ((SubLevelContainerHolder) region).sable$getPlotContainer();
        if (container != null && container.getPlot(section.x(), section.z()) != null
                && SubLevelCogwheelRenderPolicy.hasDynamicRenderer(region.getBlockEntity(blockPos))) {
            // SectionCompiler has already registered the block entity. Skip only
            // the static model, whether vanilla or Fabric is compiling the mesh.
            return RenderShape.INVISIBLE;
        }
        return shape;
    }
}
