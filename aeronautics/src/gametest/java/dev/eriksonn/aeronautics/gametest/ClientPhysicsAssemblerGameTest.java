package dev.eriksonn.aeronautics.gametest;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlock;
import dev.simulated_team.simulated.events.SimulatedCommonClientEvents;
import dev.simulated_team.simulated.index.SimBlocks;
import dev.simulated_team.simulated.util.click_interactions.InteractCallback;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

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

            context.runOnClient(client -> {
                final var hit = new BlockHitResult(Vec3.atCenterOf(assembler), Direction.SOUTH, assembler, false);
                client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
                // Pull and release in the same tick, before the overlay's interpolation catches up.
                SimulatedCommonClientEvents.onMouseMove(0.0, -2000.0);
                SimulatedCommonClientEvents.onBeforeMouseInput(
                        InteractCallback.Input.mouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT), 0, GLFW.GLFW_RELEASE);
            });

            context.waitFor(client -> client.level != null && client.level.getBlockState(plank).isAir());
            context.waitTicks(35);
            final double bodyY = serverContext.computeOnServer(server ->
                    SubLevelContainer.getContainer(server.overworld()).getAllSubLevels().stream()
                            .mapToDouble(body -> body.logicalPose().position().y()).min().orElse(Double.NaN));
            if (!(bodyY < plank.getY() - 0.2)) {
                throw new AssertionError("The assembled plank did not fall from Y=" + plank.getY() + "; body Y=" + bodyY);
            }
        }
    }
}
