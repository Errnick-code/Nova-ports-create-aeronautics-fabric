package dev.ryanhcode.sable.mixin.sublevel_render;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.client.SubLevelBlockEntityRenderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererCogwheelMixin {

    @Inject(method = "tesselateBlock", at = @At("HEAD"), cancellable = true)
    private void sable$skipSubLevelCogwheel(
            final BlockQuadOutput output,
            final float x,
            final float y,
            final float z,
            final BlockAndTintGetter level,
            final BlockPos pos,
            final BlockState state,
            final BlockStateModel model,
            final long seed,
            final CallbackInfo ci
    ) {
        if (!(level instanceof final ClientLevel clientLevel)) {
            return;
        }
        final var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null || !id.getNamespace().equals("create")
                || !(id.getPath().equals("cogwheel") || id.getPath().equals("large_cogwheel"))) {
            return;
        }
        if (Sable.HELPER.getContaining(clientLevel, pos) == null) {
            return;
        }
        final BlockEntity blockEntity = clientLevel.getBlockEntity(pos);
        if (blockEntity != null && SubLevelBlockEntityRenderRegistry.hasRenderer(blockEntity.getType())) {
            ci.cancel();
        }
    }
}
