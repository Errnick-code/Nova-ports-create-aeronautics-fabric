package dev.eriksonn.aeronautics.gametest;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3d;

import java.util.List;

public final class ClientImpactGameTest implements FabricClientGameTest {
    private enum Impact { WALL, FLOOR, SHORT_DROP, HIGH_DROP }

    @Override
    public void runTest(final ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            final var serverContext = world.getServer();
            for (final Impact impact : Impact.values()) {
                final BlockPos base = new BlockPos(8, 118, 8 + impact.ordinal() * 12);
                final var body = serverContext.computeOnServer(server -> {
                    final var level = server.overworld();
                    final var player = server.getPlayerList().getPlayers().getFirst();
                    player.setGameMode(GameType.SPECTATOR);
                    player.teleportTo(4, 120, base.getZ());
                    for (final BlockPos floor : BlockPos.betweenClosed(base.offset(-6, -5, -5), base.offset(10, -5, 5))) {
                        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
                    }
                    for (final BlockPos wall : BlockPos.betweenClosed(base.offset(4, -4, -5), base.offset(4, 8, 5))) {
                        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
                    }
                    final BlockPos start = switch (impact) {
                        case SHORT_DROP -> base.above(82);
                        case HIGH_DROP -> base.above(185);
                        default -> base;
                    };
                    final var blocks = List.of(start.north(), start, start.south());
                    for (final BlockPos pos : blocks) {
                        level.setBlockAndUpdate(pos, Blocks.IRON_BLOCK.defaultBlockState());
                    }
                    return SubLevelAssemblyHelper.assembleBlocks(level, start, blocks, BoundingBox3i.from(blocks));
                });
                context.waitTicks(2);
                final boolean thrown = impact == Impact.WALL || impact == Impact.FLOOR;
                if (thrown) {
                    serverContext.runOnServer(server -> {
                        final var pipeline = SubLevelContainer.getContainer(server.overworld()).physicsSystem().getPipeline();
                        final var velocity = impact == Impact.WALL ? new Vector3d(160, 0, 0) : new Vector3d(0, -200, 0);
                        pipeline.addLinearAndAngularVelocity(body, velocity, new Vector3d());
                    });
                }

                double closest = Double.POSITIVE_INFINITY;
                final int ticks = thrown ? 16 : 160;
                for (int tick = 0; tick < ticks; tick++) {
                    context.waitTicks(1);
                    final double distance = serverContext.computeOnServer(server -> {
                        final var center = body.logicalPose().position();
                        return impact == Impact.WALL ? 12 - center.x() : center.y() - 114;
                    });
                    closest = Math.min(closest, distance);
                }
                // Require both an approach to the surface and a stop on the near side.
                if (!(closest > 0 && closest < 0.8)) {
                    throw new AssertionError(impact + " closest signed center distance " + closest);
                }
                serverContext.runOnServer(server -> body.markRemoved());
            }
        }
    }
}
