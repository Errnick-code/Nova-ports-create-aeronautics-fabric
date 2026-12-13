package dev.eriksonn.aeronautics.gametest;

import com.zurrtum.create.content.contraptions.glue.SuperGlueEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlock;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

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
        }
    }

    private static void verifyGluedRoundTrip(final ClientGameTestContext context,
                                            final TestSingleplayerContext singleplayer,
                                            final BlockPos first, final boolean honey) {
        final var serverContext = singleplayer.getServer();
        final BlockPos assembler = first.above();
        final List<Block> blocks = List.of(Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.BIRCH_PLANKS);
        final List<UUID> previousBodies = serverContext.computeOnServer(server -> {
            final ServerLevel level = server.overworld();
            final var player = server.getPlayerList().getPlayers().getFirst();
            player.teleportTo(first.getX() + 0.5, first.getY() + 1.0, first.getZ() + 3.0);
            for (final BlockPos floor : BlockPos.betweenClosed(first.offset(-2, -1, -2), first.offset(4, -1, 2))) {
                level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            }
            for (int i = 0; i < blocks.size(); i++) {
                level.setBlockAndUpdate(first.east(i), blocks.get(i).defaultBlockState());
            }
            level.setBlockAndUpdate(assembler, SimBlocks.PHYSICS_ASSEMBLER.getDefaultState()
                    .setValue(PhysicsAssemblerBlock.FACE, AttachFace.FLOOR));
            final var glueBounds = SuperGlueEntity.span(first, first.east(blocks.size() - 1));
            level.addFreshEntity(honey ? new HoneyGlueEntity(level, glueBounds) : new SuperGlueEntity(level, glueBounds));
            return SubLevelContainer.getContainer(level).getAllSubLevels().stream().map(body -> body.getUniqueId()).toList();
        });
        context.waitFor(client -> client.level != null && client.level.getBlockState(assembler).is(SimBlocks.PHYSICS_ASSEMBLER.get()));
        // The second pass uses only the glue restored by disassembly.
        runGluedRoundTrip(context, serverContext, first, blocks, honey, previousBodies);
        runGluedRoundTrip(context, serverContext, first, blocks, honey, previousBodies);
    }

    private static void runGluedRoundTrip(final ClientGameTestContext context, final TestServerContext serverContext,
                                         final BlockPos first, final List<Block> blocks, final boolean honey,
                                         final List<UUID> previousBodies) {
        final BlockPos assembler = first.above();
        pullLever(context, assembler, -2000.0);
        context.waitFor(client -> client.level != null && client.level.getBlockState(assembler).isAir());

        final BlockPos plotAssembler = serverContext.computeOnServer(server -> {
            final ServerLevel level = server.overworld();
            final var assembled = SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                    .filter(body -> !previousBodies.contains(body.getUniqueId())).findFirst().orElseThrow();
            final var bounds = assembled.getPlot().getBoundingBox();
            final BlockPos plotFirst = new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ());
            assertGluedBlocks(level, plotFirst, blocks, honey);
            if (countGlue(level, first, first.east(blocks.size() - 1), honey) != 0) {
                throw new AssertionError("Assembly left a copy of the glue in the world");
            }
            for (int i = 0; i < blocks.size(); i++) {
                if (!level.getBlockState(first.east(i)).isAir()) {
                    throw new AssertionError("Assembly left a copy of " + blocks.get(i) + " in the world");
                }
            }
            return plotFirst.above();
        });
        context.waitFor(client -> client.level != null && client.level.getBlockState(plotAssembler).is(SimBlocks.PHYSICS_ASSEMBLER.get()));
        context.waitTicks(25);
        pullLever(context, plotAssembler, 2000.0);
        context.waitFor(client -> client.level != null && client.level.getBlockState(assembler).is(SimBlocks.PHYSICS_ASSEMBLER.get())
                && Sable.HELPER.getContaining(client.level, plotAssembler) == null);
        serverContext.runOnServer(server -> {
            final ServerLevel level = server.overworld();
            assertGluedBlocks(level, first, blocks, honey);
            if (Sable.HELPER.getContaining(level, plotAssembler) != null) {
                throw new AssertionError("The disassembled blocks still have a sub-level");
            }
        });
    }

    private static void assertGluedBlocks(final ServerLevel level, final BlockPos first,
                                          final List<Block> blocks, final boolean honey) {
        for (int i = 0; i < blocks.size(); i++) {
            if (!level.getBlockState(first.east(i)).is(blocks.get(i))) {
                throw new AssertionError("Expected " + blocks.get(i) + " at " + first.east(i));
            }
        }
        final int glueCount = countGlue(level, first, first.east(blocks.size() - 1), honey);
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
