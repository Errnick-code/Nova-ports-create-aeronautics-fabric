package dev.ryanhcode.sable.mixinterface.sublevel_render;

import dev.ryanhcode.sable.sublevel.render.SubLevelRenderVisibility;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.LevelRenderState;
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
}
