package dev.simulated_team.simulated.mixin.ponder;

import com.zurrtum.create.client.catnip.render.AbstractEntityBlockLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = AbstractEntityBlockLayer.class, remap = false)
public interface AbstractEntityBlockLayerAccessor {
    @Accessor("recycle")
    void simulated$setAutoRecycle(boolean recycle);
}
