package dev.simulated_team.simulated.mixin.ponder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zurrtum.create.client.catnip.render.EntityBlockMultipleLayer;
import com.zurrtum.create.client.catnip.render.SuperByteBufferRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Null/bounds guard for the pooled aggregator layer used by every Ponder scene
 * and world SuperByteBuffer render. If this layer is recycled by a nested
 * picture-in-picture prepare while an outer render loop is iterating it, the
 * stock loop keeps calling the (now stale or newly added) entries; entries
 * past the current size can be null, which crashed as a NullPointerException
 * waiting to happen next to the EntityBlockLayer crashes. Stop at the current
 * size/array length and skip null entries instead.
 */
@Mixin(value = EntityBlockMultipleLayer.class, remap = false)
public abstract class EntityBlockMultipleLayerMixin {

    @Shadow
    private SuperByteBufferRenderState[] layers;

    @Shadow
    private int size;

    @Shadow
    private boolean recycle;

    @Shadow
    private static int capacity;

    @Shadow
    private static int index;

    @Shadow
    private static EntityBlockMultipleLayer[] used;

    @Inject(method = "add", at = @At("HEAD"))
    private void simulated$recycleChildrenThroughParent(final SuperByteBufferRenderState layer, final CallbackInfo ci) {
        // The parent recycles its children. Queuing them separately would put
        // the same layer and its arrays into their pools twice.
        if (layer instanceof final AbstractEntityBlockLayerAccessor child) {
            child.simulated$setAutoRecycle(false);
        }
    }

    private void simulated$markRecycle() {
        if (!this.recycle) {
            return;
        }
        if (index == capacity) {
            capacity <<= 1;
            final EntityBlockMultipleLayer[] old = used;
            used = new EntityBlockMultipleLayer[capacity];
            System.arraycopy(old, 0, used, 0, index);
        }
        used[index++] = (EntityBlockMultipleLayer) (Object) this;
        this.recycle = false;
    }

    /**
     * @author Nova ports (crash guard)
     * @reason See class javadoc: pooled aggregator entries can shrink or become
     *         null mid-render when a nested Ponder prepare recycles the layer.
     */
    @Overwrite
    public void renderInto(final PoseStack.Pose pose, final VertexConsumer consumer) {
        this.simulated$markRecycle();

        for (int i = 0; i < this.size && i < this.layers.length; i++) {
            final SuperByteBufferRenderState layer = this.layers[i];
            if (layer != null) {
                layer.renderInto(pose, consumer);
            }
        }
    }

    /**
     * @author Nova ports (crash guard)
     * @reason See renderInto overwrite above.
     */
    @Overwrite
    public void render(final PoseStack.Pose pose, final VertexConsumer buffer) {
        this.simulated$markRecycle();

        for (int i = 0; i < this.size && i < this.layers.length; i++) {
            final SuperByteBufferRenderState layer = this.layers[i];
            if (layer != null) {
                layer.render(pose, buffer);
            }
        }
    }
}
