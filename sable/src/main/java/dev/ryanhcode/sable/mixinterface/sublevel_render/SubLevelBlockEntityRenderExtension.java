package dev.ryanhcode.sable.mixinterface.sublevel_render;

import dev.ryanhcode.sable.sublevel.render.SubLevelRenderVisibility;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

public interface SubLevelBlockEntityRenderExtension {

    default void sable$extractSubLevelBlockEntities(
            Camera camera, float partialTick, LevelRenderState levelRenderState
    ) {
        this.sable$extractSubLevelBlockEntities(camera, partialTick, levelRenderState, null);
    }

    void sable$extractSubLevelBlockEntities(
            Camera camera,
            float partialTick,
            LevelRenderState levelRenderState,
            @Nullable SubLevelRenderVisibility visibility
    );

    /** Whether the current camera's block-entity pass has already queued this cogwheel. */
    boolean sable$hasQueuedCogwheel(BlockEntity blockEntity);
}
