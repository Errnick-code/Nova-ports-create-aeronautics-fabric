package dev.simulated_team.simulated.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zurrtum.create.client.catnip.outliner.AABBOutline;
import com.zurrtum.create.client.catnip.outliner.ChasingAABBOutline;
import com.zurrtum.create.client.catnip.outliner.Outline.OutlineParams;
import com.zurrtum.create.client.catnip.outliner.Outliner;
import com.zurrtum.create.client.catnip.render.SuperRenderTypeBuffer;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3dc;

/**
 * An outliner AABB expressed in parent-world or Sable plot coordinates.
 * Plot-space boxes are rendered using their sublevel's interpolated pose.
 */
public class SubLevelAABBOutline extends AABBOutline {
    private final Quaternionf orientation = new Quaternionf();

    public SubLevelAABBOutline(final AABB bounds) {
        super(bounds);
    }

    public static OutlineParams show(final Object slot, final AABB bounds) {
        final Outliner outliner = Outliner.getInstance();
        final Outliner.OutlineEntry entry = outliner.getOutlines().get(slot);
        if (entry != null && entry.getOutline() instanceof final SubLevelAABBOutline outline) {
            outline.setBounds(bounds);
            outliner.keep(slot);
            return outline.getParams();
        }
        return outliner.showOutline(slot, new SubLevelAABBOutline(bounds));
    }

    public static OutlineParams chase(final Object slot, final AABB bounds) {
        final Outliner outliner = Outliner.getInstance();
        final Outliner.OutlineEntry entry = outliner.getOutlines().get(slot);
        if (entry != null && entry.getOutline() instanceof final Chasing outline) {
            outline.target(bounds);
            outliner.keep(slot);
            return outline.getParams();
        }
        return outliner.showOutline(slot, new Chasing(bounds));
    }

    @Override
    public void render(final Minecraft minecraft, final PoseStack poseStack, final SuperRenderTypeBuffer buffer,
                       final Vec3 camera, final float partialTick) {
        final ClientSubLevel subLevel = Sable.HELPER.getContainingClient(this.bb.getCenter());
        if (subLevel == null) {
            super.render(minecraft, poseStack, buffer, camera, partialTick);
            return;
        }

        poseStack.pushPose();
        try {
            super.render(minecraft, poseStack, buffer,
                    applyPlotTransform(poseStack, subLevel.renderPose(partialTick), camera, this.orientation), partialTick);
        } finally {
            poseStack.popPose();
        }
    }

    private static Vec3 applyPlotTransform(final PoseStack poseStack, final Pose3dc pose,
                                           final Vec3 camera, final Quaternionf orientation) {
        final Vec3 localCamera = pose.transformPositionInverse(camera);
        final Vector3dc position = pose.position();
        final Vector3dc rotationPoint = pose.rotationPoint();
        final Vector3dc scale = pose.scale();

        poseStack.translate(position.x() - camera.x, position.y() - camera.y, position.z() - camera.z);
        poseStack.mulPose(orientation.set(pose.orientation()));
        poseStack.translate(
                -(rotationPoint.x() - localCamera.x),
                -(rotationPoint.y() - localCamera.y),
                -(rotationPoint.z() - localCamera.z)
        );
        poseStack.scale((float) scale.x(), (float) scale.y(), (float) scale.z());
        return localCamera;
    }

    private static class Chasing extends ChasingAABBOutline {
        private final Quaternionf orientation = new Quaternionf();

        private Chasing(final AABB bounds) {
            super(bounds);
        }

        @Override
        public void render(final Minecraft minecraft, final PoseStack poseStack, final SuperRenderTypeBuffer buffer,
                           final Vec3 camera, final float partialTick) {
            final ClientSubLevel subLevel = Sable.HELPER.getContainingClient(this.bb.getCenter());
            if (subLevel == null) {
                super.render(minecraft, poseStack, buffer, camera, partialTick);
                return;
            }

            // Keep Create's interpolation for resizing in plot space and move
            // the entire outline with Sable's interpolated render pose.
            poseStack.pushPose();
            try {
                super.render(minecraft, poseStack, buffer,
                        applyPlotTransform(poseStack, subLevel.renderPose(partialTick), camera, this.orientation), partialTick);
            } finally {
                poseStack.popPose();
            }
        }
    }
}
