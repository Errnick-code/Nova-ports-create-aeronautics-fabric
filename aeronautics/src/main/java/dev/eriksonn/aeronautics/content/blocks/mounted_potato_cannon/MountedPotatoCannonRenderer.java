package dev.eriksonn.aeronautics.content.blocks.mounted_potato_cannon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zurrtum.create.content.kinetics.base.DirectionalAxisKineticBlock;
import dev.simulated_team.simulated.compat.create.KineticBlockEntityRenderer;
import dev.simulated_team.simulated.compat.create.FilteringRenderer;
import dev.simulated_team.simulated.compat.create.SafeBlockEntityRenderer;
import com.zurrtum.create.client.flywheel.api.visualization.VisualizationManager;
import com.zurrtum.create.client.flywheel.lib.transform.PoseTransformStack;
import com.zurrtum.create.client.flywheel.lib.transform.TransformStack;
import dev.eriksonn.aeronautics.index.AeroPartialModels;
import com.zurrtum.create.client.catnip.animation.AnimationTickHolder;
import com.zurrtum.create.catnip.math.AngleHelper;
import com.zurrtum.create.client.catnip.render.CachedBuffers;
import com.zurrtum.create.client.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.List;

public class MountedPotatoCannonRenderer extends SafeBlockEntityRenderer<MountedPotatoCannonBlockEntity> {

	public MountedPotatoCannonRenderer(final BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void renderSafe(final MountedPotatoCannonBlockEntity be, final float partialTicks, final PoseStack ms, final MultiBufferSource buffer, final int light, final int overlay) {
		FilteringRenderer.renderOnBlockEntity(be, partialTicks, ms, buffer, light, overlay);
		this.renderComponents(be, partialTicks, ms, buffer, light, overlay);
		this.renderItem(be, partialTicks, ms, buffer, light, overlay);
	}

	public void renderItem(final MountedPotatoCannonBlockEntity be, final float partialTicks, final PoseStack ms, final MultiBufferSource buffer, final int light, final int overlay) {
		if (be.getInventory().slot.isEmpty()) {
			return;
		}

		final TransformStack<PoseTransformStack> msr = TransformStack.of(ms);
		ms.pushPose();
		msr.center();

		final Direction facing = be.getBlockState().getValue(BlockStateProperties.FACING);
		final Vec3i facingVec = facing.getUnitVec3i();

		final float itemScale = 0.35f;
		final float normalizedTimer = be.getItemTime(partialTicks);
		float itemPosition = !be.isBlocked() ? 1 - (float) Math.exp(-0.25f * normalizedTimer) : 0;

		itemPosition *= 0.8f;
		ms.translate(facingVec.getX() * itemPosition, facing.getStepY() * itemPosition, facingVec.getZ() * itemPosition);
		ms.scale(itemScale, itemScale, itemScale);
		final int itemRotationId = be.getItemRotationId();
		final Quaternionf Q = new Quaternionf((float) Math.sin(itemRotationId * 0.4f), (float) Math.cos(itemRotationId * 1.4f), (float) Math.sin(itemRotationId * 3.0f), (float) Math.cos(itemRotationId * 5.0f));
		Q.normalize();
		msr.rotate(Q);

		// PORT-NOTE(mc26.1): ItemRenderer.renderStatic is gone; resolve the item model
		// into a render state and submit its quads through a collecting adapter over
		// this renderer's MultiBufferSource (the RenderBridge replay passes discard
		// layers that are not active, so this composes with the legacy shim).
		final ItemStackRenderState itemState = new ItemStackRenderState();
		Minecraft.getInstance().getItemModelResolver().updateForTopItem(
				itemState, be.getInventory().slot.getStack(), ItemDisplayContext.FIXED, be.getLevel(), null, 0);
		itemState.submit(ms, new ItemCollector(buffer), light, overlay, 0);
		ms.popPose();
	}

	private static final class ItemCollector implements SubmitNodeCollector {
		private final QuadInstance quadInstance = new QuadInstance();
		private final MultiBufferSource bufferSource;

		private ItemCollector(final MultiBufferSource bufferSource) {
			this.bufferSource = bufferSource;
		}

		@Override
		public OrderedSubmitNodeCollector order(final int order) {
			return this;
		}

		@Override
		public void submitCustomGeometry(final PoseStack poseStack, final RenderType renderType,
										 final CustomGeometryRenderer renderer) {
			renderer.render(poseStack.last(), this.bufferSource.getBuffer(renderType));
		}

		@Override
		public void submitItem(final PoseStack poseStack, final ItemDisplayContext displayContext,
							   final int light, final int overlay, final int outlineColor,
							   final int[] tintLayers, final List<BakedQuad> quads,
							   final ItemStackRenderState.FoilType foilType) {
			final PoseStack.Pose pose = poseStack.last();
			this.quadInstance.setLightCoords(light);
			this.quadInstance.setOverlayCoords(overlay);
			for (final BakedQuad quad : quads) {
				final BakedQuad.MaterialInfo material = quad.materialInfo();
				this.quadInstance.setColor(tintColor(tintLayers, material.tintIndex()));
				ItemFeatureRenderer.getFoilBuffer(this.bufferSource, material.itemRenderType(), true,
								foilType != ItemStackRenderState.FoilType.NONE)
						.putBakedQuad(pose, quad, this.quadInstance);
			}
		}

		@Override
		public <S> void submitModel(final Model<? super S> model, final S renderState, final PoseStack poseStack,
									final RenderType renderType, final int light, final int overlay, final int color,
									final TextureAtlasSprite sprite, final int outlineColor,
									final ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
			model.setupAnim(renderState);
			VertexConsumer consumer = this.bufferSource.getBuffer(renderType);
			if (sprite != null) {
				consumer = sprite.wrap(consumer);
			}
			model.renderToBuffer(poseStack, consumer, light, overlay, color);
		}

		@Override
		public void submitModelPart(final ModelPart modelPart, final PoseStack poseStack, final RenderType renderType,
									final int light, final int overlay, final TextureAtlasSprite sprite,
									final boolean sheeted, final boolean hasFoil, final int tintedColor,
									final ModelFeatureRenderer.CrumblingOverlay crumblingOverlay,
									final int outlineColor) {
			VertexConsumer consumer = ItemFeatureRenderer.getFoilBuffer(this.bufferSource, renderType, sheeted, hasFoil);
			if (sprite != null) {
				consumer = sprite.wrap(consumer);
			}
			modelPart.render(poseStack, consumer, light, overlay, tintedColor);
		}

		@Override
		public void submitMovingBlock(final PoseStack poseStack, final MovingBlockRenderState renderState) {
		}

		@Override
		public void submitBlockModel(final PoseStack poseStack, final RenderType renderType,
									 final List<BlockStateModelPart> parts, final int[] tintLayers,
									 final int light, final int overlay, final int outlineColor) {
		}

		@Override
		public void submitBreakingBlockModel(final PoseStack poseStack, final BlockStateModel model,
											 final long seed, final int progress) {
		}

		@Override
		public void submitShadow(final PoseStack poseStack, final float opacity,
								 final List<EntityRenderState.ShadowPiece> pieces) {
		}

		@Override
		public void submitNameTag(final PoseStack poseStack, final Vec3 offset, final int yOffset,
								  final Component text, final boolean discrete, final int light,
								  final double distanceToCameraSq, final CameraRenderState cameraState) {
		}

		@Override
		public void submitText(final PoseStack poseStack, final float x, final float y,
							   final FormattedCharSequence text, final boolean dropShadow,
							   final Font.DisplayMode displayMode, final int light, final int color,
							   final int backgroundColor, final int outlineColor) {
		}

		@Override
		public void submitFlame(final PoseStack poseStack, final EntityRenderState entityState,
								final Quaternionf cameraOrientation) {
		}

		@Override
		public void submitLeash(final PoseStack poseStack, final EntityRenderState.LeashState leashState) {
		}

		@Override
		public void submitParticleGroup(final ParticleGroupRenderer particleGroup) {
		}

		private static int tintColor(final int[] tintLayers, final int tintIndex) {
			return tintIndex >= 0 && tintIndex < tintLayers.length ? tintLayers[tintIndex] : -1;
		}
	}

	private void renderComponents(final MountedPotatoCannonBlockEntity be, final float partialTicks, final PoseStack ms, final MultiBufferSource buffer, final int light, final int overlay) {
		final VertexConsumer vb = buffer.getBuffer(RenderTypes.cutoutMovingBlock());

		final boolean drawParts = isRenderingInSubLevel() || !VisualizationManager.supportsVisualization(be.getLevel());
		if (drawParts) {
			KineticBlockEntityRenderer.renderRotatingKineticBlock(be, this.getRenderedBlockState(be), ms, vb, light);
		}

		final BlockState blockState = be.getBlockState();

		//TODO Don't make this jank
		final float barrelOffset = !be.isBlocked() ? be.getBarrelDistance(partialTicks) : (float) -(be.getBlockedLength() / 2);
		final float bellowOffset = -be.getBellowDistance(partialTicks);

		final SuperByteBuffer barrel = CachedBuffers.partial(AeroPartialModels.CANNON_BARREL, blockState);
		transform(barrel, blockState, true)
				.translate(0, 0, barrelOffset)
				.light(light)
				.renderInto(ms.last(), vb);

		final SuperByteBuffer bellow = CachedBuffers.partial(AeroPartialModels.CANNON_BELLOW, blockState);
		transform(bellow, blockState, true)
				.translate(0, bellowOffset, 0)
				.light(light)
				.renderInto(ms.last(), vb);

		transform(bellow, blockState, true)
				.rotateCentered((float) (Math.PI), Direction.SOUTH)
				.light(light)
				.translate(0, bellowOffset, 0).renderInto(ms.last(), vb);

		if (drawParts) {
			final SuperByteBuffer cogwheel = CachedBuffers.partial(AeroPartialModels.CANNON_COG, blockState);
			final float angle = be.getCogwheelAngle(partialTicks);
			transform(cogwheel, blockState, true)
					.rotateCentered(Mth.DEG_TO_RAD * (angle % 360), Direction.SOUTH)
					.light(light)
					.renderInto(ms.last(), vb);
		}
	}

	private static SuperByteBuffer transform(final SuperByteBuffer buffer, final BlockState state, final boolean axisDirectionMatters) {
		final Direction facing = state.getValue(BlockStateProperties.FACING);

		final float zRotLast = axisDirectionMatters && (state.getValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE) ^ facing.getAxis() == Direction.Axis.Z) ? 90 : 0;
		final float yRot = AngleHelper.horizontalAngle(facing);
		final float zRot = facing == Direction.UP ? (float) 90 : facing == Direction.DOWN ? 90 : 0;
		final float zRotSecondLast = facing == Direction.UP ? (float) 180 : 0;

		buffer.rotateCentered((float) ((zRot) / 180 * Math.PI), Direction.SOUTH);
		buffer.rotateCentered((float) ((zRot) / 180 * Math.PI), Direction.DOWN);
		buffer.rotateCentered((float) ((yRot) / 180 * Math.PI), Direction.UP);
		buffer.rotateCentered((float) ((zRotLast) / 180 * Math.PI), Direction.SOUTH);
		buffer.rotateCentered((float) ((zRotSecondLast) / 180 * Math.PI), Direction.UP);

		return buffer;
	}

	private BlockState getRenderedBlockState(final MountedPotatoCannonBlockEntity te) {
		return KineticBlockEntityRenderer.shaft(KineticBlockEntityRenderer.getRotationAxisOf(te));
	}

}
