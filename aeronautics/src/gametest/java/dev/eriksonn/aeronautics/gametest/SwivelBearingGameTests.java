package dev.eriksonn.aeronautics.gametest;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlock;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.simulated_team.simulated.index.SimBlocks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@SuppressWarnings("UnstableApiUsage")
public final class SwivelBearingGameTests {
    @GameTest(maxTicks = 50)
    public void horizontalSwivelKeepsItsPayloadAttached(final GameTestHelper helper) {
        final BlockPos base = new BlockPos(2, 4, 2);
        // Keep the payload clear of the floor: a disconnected plate otherwise
        // looks correct until the player adds a block or moves it with the staff.
        helper.setBlock(base, SimBlocks.SWIVEL_BEARING.getDefaultState()
                .setValue(SwivelBearingBlock.FACING, Direction.EAST));
        helper.setBlock(base.east(), Blocks.OAK_PLANKS);
        final var level = helper.getLevel();
        final var bearing = (SwivelBearingBlockEntity) level.getBlockEntity(helper.absolutePos(base));
        bearing.assemble();
        helper.assertTrue(bearing.isAssembled() && bearing.getPlatePos() != null,
                Component.literal("Swivel bearing did not assemble its plate"));
        final var plot = SubLevelContainer.getContainer(level).getSubLevel(bearing.getSubLevelID());
        helper.assertTrue(plot != null, Component.literal("Swivel did not create an attached plot"));
        final BlockPos plate = bearing.getPlatePos();
        helper.runAfterDelay(15, () -> {
            final Vec3 center = plot.logicalPose().transformPosition(Vec3.atCenterOf(plate));
            final Vec3 anchor = Vec3.atCenterOf(helper.absolutePos(base));
            // The test server can choose X/Z near +/-15 million, where native
            // physics rounds horizontal positions. Measure sag along gravity.
            final double sag = Math.abs(center.y - anchor.y);
            helper.assertTrue(sag < 0.1,
                    Component.literal("Swivel plate fell away from its base: " + sag));
            bearing.disassemble();
            helper.assertBlockPresent(SimBlocks.SWIVEL_BEARING.get(), base);
            helper.assertBlockPresent(Blocks.OAK_PLANKS, base.east());
            helper.assertTrue(!bearing.isAssembled() && bearing.getPlatePos() == null,
                    Component.literal("Swivel did not clear the plate on disassembly"));
            helper.succeed();
        });
    }
}
