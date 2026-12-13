package dev.simulated_team.simulated.mixin.ponder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zurrtum.create.client.catnip.render.AbstractEntityBlockLayer;
import com.zurrtum.create.client.catnip.render.EntityBlockLayer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Guards Create Fly's {@code EntityBlockLayer.render} against the array-length
 * races that crash the client with {@link ArrayIndexOutOfBoundsException}:
 * <ul>
 *   <li>in the world, the hot-air burner indicator template renders with a
 *       normals array shorter than its positions array (index 16 of 16), and</li>
 *   <li>in Ponder picture-in-picture previews, a nested prepare can recycle the
 *       pooled layer and swap its arrays for shorter ones while an outer render
 *       loop is still iterating them (index 960 of 960).</li>
 * </ul>
 * The overwritten loop re-reads the current array lengths on every iteration
 * and stops when any of them is exhausted, instead of trusting the length
 * captured before the loop.
 */
@Mixin(value = EntityBlockLayer.class, remap = false)
public abstract class EntityBlockLayerMixin extends AbstractEntityBlockLayer {

    @Shadow @Final
    private PoseStack.Pose pose;

    @Shadow
    private int overlay;

    @Shadow
    private Vector3fc[] normals;

    @Shadow
    private static int capacity;

    @Shadow
    private static int index;

    @Shadow
    private static EntityBlockLayer[] used;

    // Create Fly 6.0.9-4 accidentally passes the caller's pose twice here.
    @ModifyArg(method = "renderInto", at = @At(value = "INVOKE", target =
            "Lcom/zurrtum/create/client/catnip/render/SuperByteBuffer;mul(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/PoseStack$Pose;)V"), index = 1)
    private PoseStack.Pose simulated$applyModelPose(final PoseStack.Pose callerPose) {
        return this.pose;
    }

    /**
     * @author Nova ports (crash guard)
     * @reason Create Fly's loop indexes positions/normals/colors/uvs/lights with a
     *         bound captured from positions.length, which goes out of bounds when a
     *         template's arrays disagree in length or the pooled layer is recycled
     *         mid-render by a nested Ponder prepare.
     */
    @Overwrite
    public void render(final PoseStack.Pose pose, final VertexConsumer buffer) {
        if (this.future != null) {
            this.future.join();
            this.future = null;

            if (this.recycle) {
                if (index == capacity) {
                    capacity <<= 1;
                    final EntityBlockLayer[] old = used;
                    used = new EntityBlockLayer[capacity];
                    System.arraycopy(old, 0, used, 0, index);
                }
                used[index++] = (EntityBlockLayer) (Object) this;
            }
        }

        final Matrix4f modelMat = pose.pose();
        final int size = this.positions.length;

        for (int i = 0; i < size; i++) {
            // Re-read the fields every iteration: a nested picture-in-picture
            // prepare can recycle this pooled layer and replace its arrays
            // while this loop is running.
            final Vector4fc[] currentPositions = this.positions;
            final Vector3fc[] currentNormals = this.normals;
            if (i >= currentPositions.length || i >= currentNormals.length
                    || i >= this.colors.length || i >= this.lights.length
                    || (i << 1) + 1 >= this.uvs.length) {
                break;
            }

            final Vector4fc position = currentPositions[i];
            final Vector3fc normalVec = currentNormals[i];
            if (position == null || normalVec == null) {
                continue;
            }

            position.mul(modelMat, pos);
            pose.transformNormal(normalVec, normal);
            buffer.addVertex(pos.x(), pos.y(), pos.z(),
                    this.colors[i],
                    this.uvs[i << 1], this.uvs[(i << 1) + 1],
                    this.overlay, this.lights[i],
                    normal.x(), normal.y(), normal.z());
        }
    }
}
