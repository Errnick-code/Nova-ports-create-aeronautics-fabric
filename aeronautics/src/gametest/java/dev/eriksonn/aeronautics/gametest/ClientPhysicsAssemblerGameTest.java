package dev.eriksonn.aeronautics.gametest;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.zurrtum.create.content.contraptions.glue.SuperGlueEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlock;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerRenderer;
import dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity;
import dev.simulated_team.simulated.events.SimulatedCommonClientEvents;
import dev.simulated_team.simulated.index.SimBlocks;
import dev.simulated_team.simulated.util.click_interactions.InteractCallback;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.lwjgl.glfw.GLFW;

import java.nio.ByteOrder;
import java.util.List;
import java.util.UUID;

@SuppressWarnings("UnstableApiUsage")
public final class ClientPhysicsAssemblerGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        final BlockPos plank = new BlockPos(8, 150, 8);
        final BlockPos assembler = plank.above();
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            final var serverContext = singleplayer.getServer();
            serverContext.runOnServer(server -> {
                final var level = server.overworld();
                final var player = server.getPlayerList().getPlayers().getFirst();
                player.setNoGravity(true);
                player.teleportTo(8.5, 151.0, 11.0);
                level.setBlockAndUpdate(plank, Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(assembler, SimBlocks.PHYSICS_ASSEMBLER.getDefaultState()
                        .setValue(PhysicsAssemblerBlock.FACE, AttachFace.FLOOR));
            });
            context.waitFor(client -> client.player != null && client.level != null
                    && client.level.getBlockState(assembler).is(SimBlocks.PHYSICS_ASSEMBLER.get()));
            context.runOnClient(client -> verifyLeverGeometry((PhysicsAssemblerBlockEntity) client.level.getBlockEntity(assembler)));

            pullLever(context, assembler, -2000.0);

            context.waitFor(client -> client.level != null && client.level.getBlockState(plank).isAir());
            context.waitTicks(35);
            final double bodyY = serverContext.computeOnServer(server ->
                    SubLevelContainer.getContainer(server.overworld()).getAllSubLevels().stream()
                            .mapToDouble(body -> body.logicalPose().position().y()).min().orElse(Double.NaN));
            if (!(bodyY < plank.getY() - 0.2)) {
                throw new AssertionError("The assembled plank did not fall from Y=" + plank.getY() + "; body Y=" + bodyY);
            }

            verifyGluedRoundTrip(context, singleplayer, new BlockPos(25, 150, 8), true);
            verifyGluedRoundTrip(context, singleplayer, new BlockPos(43, 150, 8), false);
            serverContext.runOnServer(server -> verifyWireTransfer(server.overworld(), new BlockPos(43, 158, 8)));
        }
    }

    private static void verifyWireTransfer(final ServerLevel level, final BlockPos start) {
        final BlockPos end = start.east();
        final var positions = List.of(start, end, start.above(), end.above());
        level.setBlockAndUpdate(start, Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(end, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(start.above(), Blocks.REDSTONE_WIRE.defaultBlockState());
        level.setBlockAndUpdate(end.above(), Blocks.REDSTONE_WIRE.defaultBlockState());
        final int before = droppedDust(level);
        for (int cycle = 0; cycle < 3; cycle++) {
            final var body = SubLevelAssemblyHelper.assembleBlocks(level, start, positions, BoundingBox3i.from(positions));
            final var center = body.getPlot().getCenterBlock();
            verifyWires(level, center, before);
            SimAssemblyHelper.disassembleSubLevel(level, body, center, start, Rotation.NONE, false);
            verifyWires(level, start, before);
            if (!body.isRemoved()) body.markRemoved();
        }
    }

    private static int droppedDust(final ServerLevel level) {
        int count = 0;
        for (final var entity : level.getAllEntities()) {
            if (entity instanceof ItemEntity drop && drop.getItem().is(Items.REDSTONE)) {
                count += drop.getItem().getCount();
            }
        }
        return count;
    }

    private static void verifyWires(final ServerLevel level, final BlockPos base, final int before) {
        if (!level.getBlockState(base.above()).is(Blocks.REDSTONE_WIRE)
                || !level.getBlockState(base.east().above()).is(Blocks.REDSTONE_WIRE)
                || droppedDust(level) != before) {
            throw new AssertionError("Wire transfer lost a block or produced extra dust at " + base);
        }
    }

    private static void verifyLeverGeometry(final PhysicsAssemblerBlockEntity assembler) {
        final PoseStack pose = new PoseStack();
        pose.translate(3.0, 5.0, 7.0);
        final VertexFormat format = DefaultVertexFormat.ENTITY;
        try (var storage = new ByteBufferBuilder(4096)) {
            final BufferBuilder buffer = new BufferBuilder(storage, VertexFormat.Mode.QUADS, format);
            PhysicsAssemblerRenderer.renderInSubLevel(assembler, 0.0f, pose, layer -> buffer,
                    LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            try (var mesh = buffer.buildOrThrow()) {
                final var vertices = mesh.vertexBuffer().order(ByteOrder.nativeOrder());
                final int positionOffset = format.getOffset(VertexFormatElement.POSITION);
                for (int vertex = vertices.position(); vertex < vertices.limit(); vertex += format.getVertexSize()) {
                    final int offset = vertex + positionOffset;
                    final float x = vertices.getFloat(offset);
                    final float y = vertices.getFloat(offset + Float.BYTES);
                    final float z = vertices.getFloat(offset + 2 * Float.BYTES);
                    if (!(x > 3 && x < 4 && y > 5 && y < 6.2f && z > 7 && z < 8)) {
                        throw new AssertionError("Assembler handle rendered outside its translated block at " + x + ", " + y + ", " + z);
                    }
                }
            }
        }
    }

    private static void verifyGluedRoundTrip(final ClientGameTestContext context,
                                            final TestSingleplayerContext singleplayer,
                                            final BlockPos first, final boolean honey) {
        final var serverContext = singleplayer.getServer();
        final BlockPos assembler = first.above();
        final List<BlockState> blocks = List.of(Blocks.OAK_PLANKS.defaultBlockState(),
                Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
                Blocks.BIRCH_PLANKS.defaultBlockState());
        final BlockPos destination = first.offset(8, 0, 5);
        final Rotation turn = honey ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90;
        final Direction resultAxis = turn.rotate(Direction.EAST);
        final List<UUID> previousBodies = serverContext.computeOnServer(server -> {
            final ServerLevel level = server.overworld();
            final var player = server.getPlayerList().getPlayers().getFirst();
            player.teleportTo(first.getX() + 0.5, first.getY() + 1.0, first.getZ() + 3.0);
            for (final BlockPos floor : BlockPos.betweenClosed(first.offset(-2, -1, -2), first.offset(4, -1, 2))) {
                level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            }
            for (final BlockPos floor : BlockPos.betweenClosed(destination.offset(-2, -1, -4), destination.offset(2, -1, 4))) {
                level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            }
            for (int i = 0; i < blocks.size(); i++) {
                level.setBlockAndUpdate(first.east(i), blocks.get(i));
            }
            level.setBlockAndUpdate(assembler, SimBlocks.PHYSICS_ASSEMBLER.getDefaultState()
                    .setValue(PhysicsAssemblerBlock.FACE, AttachFace.FLOOR));
            final var glueBounds = SuperGlueEntity.span(first, first.east(blocks.size() - 1));
            level.addFreshEntity(honey ? new HoneyGlueEntity(level, glueBounds) : new SuperGlueEntity(level, glueBounds));
            return SubLevelContainer.getContainer(level).getAllSubLevels().stream().map(body -> body.getUniqueId()).toList();
        });
        context.waitFor(client -> client.level != null && client.level.getBlockState(assembler).is(SimBlocks.PHYSICS_ASSEMBLER.get()));
        runGluedRoundTrip(context, serverContext, first, Direction.EAST, blocks, honey, previousBodies, destination, turn);
        // Check a second assembly using only the glue restored by rotated disassembly.
        runGluedRoundTrip(context, serverContext, destination, resultAxis,
                blocks.stream().map(state -> state.rotate(turn)).toList(), honey, previousBodies, null, Rotation.NONE);
    }

    private static void runGluedRoundTrip(final ClientGameTestContext context, final TestServerContext serverContext,
                                         final BlockPos first, final Direction axis, final List<BlockState> blocks,
                                         final boolean honey, final List<UUID> previousBodies, final BlockPos destination,
                                         final Rotation turn) {
        final BlockPos assembler = first.above();
        pullLever(context, assembler, -2000.0);
        context.waitFor(client -> client.level != null && client.level.getBlockState(assembler).isAir());

        final BlockPos plotAssembler = serverContext.computeOnServer(server -> {
            final ServerLevel level = server.overworld();
            final var container = SubLevelContainer.getContainer(level);
            final var assembled = container.getAllSubLevels().stream()
                    .filter(body -> !previousBodies.contains(body.getUniqueId())).findFirst().orElseThrow();
            final var bounds = assembled.getPlot().getBoundingBox();
            final int plotZ = axis == Direction.NORTH ? bounds.maxZ() : bounds.minZ();
            final BlockPos plotFirst = new BlockPos(bounds.minX(), bounds.minY(), plotZ);
            assertGluedBlocks(level, plotFirst, axis, blocks, honey);
            if (countGlue(level, first, first.relative(axis, blocks.size() - 1), honey) != 0) {
                throw new AssertionError("Assembly left a copy of the glue in the world");
            }
            for (int i = 0; i < blocks.size(); i++) {
                if (!level.getBlockState(first.relative(axis, i)).isAir()) {
                    throw new AssertionError("Assembly left a copy of " + blocks.get(i) + " in the world");
                }
            }
            if (destination != null) {
                final double yaw = turn == Rotation.COUNTERCLOCKWISE_90 ? Math.PI / 2.0 : -Math.PI / 2.0;
                final var orientation = new Quaterniond().rotationY(yaw);
                final Vec3 center = plotFirst.getCenter();
                final var offset = new Vector3d(center.x, center.y, center.z).sub(assembled.logicalPose().rotationPoint());
                final Vec3 target = destination.getCenter();
                final var position = new Vector3d(target.x, target.y, target.z).sub(orientation.transform(offset));
                final var pipeline = container.physicsSystem().getPipeline();
                pipeline.teleport(assembled, position, orientation);
                pipeline.resetVelocity(assembled);
                server.getPlayerList().getPlayers().getFirst().teleportTo(target.x, target.y + 0.5, target.z + 3.0);
            }
            return plotFirst.above();
        });
        context.waitFor(client -> client.level != null && client.level.getBlockState(plotAssembler).is(SimBlocks.PHYSICS_ASSEMBLER.get()));
        context.waitTicks(25);
        pullLever(context, plotAssembler, 2000.0);
        final BlockPos result = destination == null ? first : destination;
        context.waitFor(client -> client.level != null && client.level.getBlockState(result.above()).is(SimBlocks.PHYSICS_ASSEMBLER.get())
                && Sable.HELPER.getContaining(client.level, plotAssembler) == null);
        serverContext.runOnServer(server -> {
            final ServerLevel level = server.overworld();
            if (destination == null) {
                assertGluedBlocks(level, result, axis, blocks, honey);
            } else {
                assertGluedBlocks(level, result, turn.rotate(axis),
                        blocks.stream().map(state -> state.rotate(turn)).toList(), honey);
                if (!level.getBlockState(assembler).isAir()) {
                    throw new AssertionError("Disassembly restored the assembler at its old position");
                }
            }
            if (Sable.HELPER.getContaining(level, plotAssembler) != null) {
                throw new AssertionError("The disassembled blocks still have a sub-level");
            }
        });
    }

    private static void assertGluedBlocks(final ServerLevel level, final BlockPos first, final Direction axis,
                                          final List<BlockState> blocks, final boolean honey) {
        for (int i = 0; i < blocks.size(); i++) {
            final BlockPos pos = first.relative(axis, i);
            if (!level.getBlockState(pos).equals(blocks.get(i))) {
                throw new AssertionError("Expected " + blocks.get(i) + " at " + pos + ", got " + level.getBlockState(pos));
            }
        }
        final int glueCount = countGlue(level, first, first.relative(axis, blocks.size() - 1), honey);
        if (glueCount != 1) {
            throw new AssertionError("Expected one " + (honey ? "Honey Glue" : "Super Glue") + " region, got " + glueCount);
        }
    }

    private static int countGlue(final ServerLevel level, final BlockPos first, final BlockPos last, final boolean honey) {
        final var bounds = SuperGlueEntity.span(first, last);
        return honey
                ? level.getEntitiesOfClass(HoneyGlueEntity.class, bounds, glue -> glue.contains(first) && glue.contains(last)).size()
                : level.getEntitiesOfClass(SuperGlueEntity.class, bounds, glue -> glue.contains(first) && glue.contains(last)).size();
    }

    // Pull and release in the same tick, before the overlay's interpolation catches up.
    private static void pullLever(final ClientGameTestContext context, final BlockPos pos, final double pitch) {
        context.runOnClient(client -> {
            final var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
            client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
            SimulatedCommonClientEvents.onMouseMove(0.0, pitch);
            SimulatedCommonClientEvents.onBeforeMouseInput(
                    InteractCallback.Input.mouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT), 0, GLFW.GLFW_RELEASE);
        });
    }
}
