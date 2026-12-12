package dev.simulated_team.simulated.mixin.ponder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zurrtum.create.client.catnip.render.EntityBlockLightLayer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import java.util.concurrent.CompletableFuture;

/**
 * Same pooled-layer guard as {@link EntityBlockLayerMixin}, for the light-only
 * variant used by every Ponder scene and world render that submits
 * SuperByteBuffers: re-check array lengths on every iteration instead of
 * trusting the bound captured from positions.length, so a layer recycled by a
 * nested picture-in-picture prepare (or a template with mismatched array
 * lengths) truncates rendering instead of crashing with
 * {@link ArrayIndexOutOfBoundsException}.
 */
@Mixin(value = EntityBlockLightLayer.class, remap = false)
public abstract class EntityBlockLightLayerMixin {

    @Shadow
    protected static Vector4f pos;

    @Shadow
    protected boolean recycle;

    @Shadow
    public CompletableFuture<Void> future;

    @Shadow
    public Vector4fc[] positions;

    @Shadow
    public int[] colors;

    @Shadow
    public float[] uvs;

    @Shadow
    public int[] lights;

    @Shadow
    private static int capacity;

    @Shadow
    private static int index;

    @Shadow
    private static EntityBlockLightLayer[] used;

    /**
     * @author Nova ports (crash guard)
     * @reason See EntityBlockLayerMixin: pooled layers can be recycled mid-render
     *         by a nested Ponder picture-in-picture prepare, swapping in shorter
     *         arrays than the loop bound captured at render start.
     */
    @Overwrite
    public void render(final PoseStack.Pose pose, final VertexConsumer buffer) {
        if (this.future != null) {
            this.future.join();
            this.future = null;

            if (this.recycle) {
                if (index == capacity) {
                    capacity <<= 1;
                    final EntityBlockLightLayer[] old = used;
                    used = new EntityBlockLightLayer[capacity];
                    System.arraycopy(old, 0, used, 0, index);
                }
                used[index++] = (EntityBlockLightLayer) (Object) this;
            }
        }

        final Matrix4f modelMat = pose.pose();
        final int size = this.positions.length;

        for (int i = 0; i < size; i++) {
            final Vector4fc[] currentPositions = this.positions;
            if (i >= currentPositions.length || i >= this.colors.length
                    || i >= this.lights.length || (i << 1) + 1 >= this.uvs.length) {
                break;
            }

            final Vector4fc position = currentPositions[i];
            if (position == null) {
                continue;
            }

            position.mul(modelMat, pos);
            buffer.addVertex(pos.x(), pos.y(), pos.z(),
                    this.colors[i],
                    this.uvs[i << 1], this.uvs[(i << 1) + 1],
                    0, this.lights[i],
                    0.0f, 0.0f, 0.0f);
        }
    }
}
