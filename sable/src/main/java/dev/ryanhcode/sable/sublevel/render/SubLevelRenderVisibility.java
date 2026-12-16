package dev.ryanhcode.sable.sublevel.render;

import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.platform.SableLoaderPlatform;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4d;

import java.util.Set;

/** Conservative, render-thread-only visibility test for the Sodium fallback. */
public final class SubLevelRenderVisibility {
    // Iris can render terrain from a different camera in the shadow pass. Keep
    // drawing in every pass when Iris is present, even if its API is unavailable.
    private static final boolean IRIS_PRESENT = SableLoaderPlatform.INSTANCE.isModLoaded("iris");

    // Local padding covers block-model overhang and the audited block-entity
    // renderers below (including the moving tip of each small propeller).
    private static final double PADDING = 4.0;

    // Unknown block-entity renderers may draw outside the plot: lasers, ropes,
    // oversized wheels and third-party geometry must keep their old path.
    private static final Set<Identifier> BOUNDED_BLOCK_ENTITIES = Set.of(
            Identifier.fromNamespaceAndPath("aeronautics", "wooden_propeller"),
            Identifier.fromNamespaceAndPath("aeronautics", "andesite_propeller"),
            Identifier.fromNamespaceAndPath("aeronautics", "propeller_bearing"),
            Identifier.fromNamespaceAndPath("aeronautics", "gyroscopic_propeller_bearing"),
            Identifier.fromNamespaceAndPath("simulated", "simple"),
            Identifier.fromNamespaceAndPath("simulated", "throttle_lever"),
            Identifier.fromNamespaceAndPath("simulated", "auger_shaft"),
            Identifier.fromNamespaceAndPath("create", "motor")
    );

    private final BoundingBox3d worldBounds = new BoundingBox3d();
    private final Matrix4d poseMatrix = new Matrix4d();

    public boolean isOutside(final ClientSubLevel subLevel, final Camera camera, final float partialTick) {
        if (IRIS_PRESENT || !camera.isInitialized() || camera.getCapturedFrustum() != null
                || !Float.isFinite(partialTick)) {
            return false;
        }
        final Frustum frustum = camera.getCullFrustum();
        final BoundingBox3ic local = subLevel.getPlot().getBoundingBox();
        if (frustum == null || local == null || BoundingBox3i.EMPTY.equals(local)
                || local.minX() > local.maxX() || local.minY() > local.maxY() || local.minZ() > local.maxZ()) {
            return false;
        }

        // Integer plot bounds identify blocks, so their last block ends at max + 1.
        // Transform before converting to the renderer's AABB; plot positions can
        // exceed the precision of world-space float translations.
        this.worldBounds.set(local.minX() - PADDING, local.minY() - PADDING, local.minZ() - PADDING,
                local.maxX() + 1.0 + PADDING, local.maxY() + 1.0 + PADDING, local.maxZ() + 1.0 + PADDING)
                .transform(subLevel.renderPose(partialTick), this.poseMatrix);
        final AABB bounds = new AABB(this.worldBounds.minX(), this.worldBounds.minY(), this.worldBounds.minZ(),
                this.worldBounds.maxX(), this.worldBounds.maxY(), this.worldBounds.maxZ());
        if (!Double.isFinite(bounds.minX) || !Double.isFinite(bounds.minY) || !Double.isFinite(bounds.minZ)
                || !Double.isFinite(bounds.maxX) || !Double.isFinite(bounds.maxY) || !Double.isFinite(bounds.maxZ)
                || bounds.contains(camera.position())) {
            return false;
        }

        return !frustum.isVisible(bounds);
    }

    public static boolean canSkipBlockEntity(final BlockEntity blockEntity) {
        final Identifier id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType());
        return id != null && BOUNDED_BLOCK_ENTITIES.contains(id);
    }

    public static boolean needsOffscreenBlockEntities(final ClientSubLevel subLevel) {
        for (final PlotChunkHolder holder : subLevel.getPlot().getLoadedChunks()) {
            for (final BlockEntity blockEntity : holder.getChunk().getBlockEntities().values()) {
                if (!blockEntity.isRemoved() && !canSkipBlockEntity(blockEntity)) {
                    return true;
                }
            }
        }
        return false;
    }
}
