package dev.ryanhcode.sable.sublevel.render;

import dev.ryanhcode.sable.api.client.SubLevelBlockEntityRenderRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Selects only the two plain Create cogwheels, not encased or third-party variants. */
public final class SubLevelCogwheelRenderPolicy {
    private static final Identifier SMALL = Identifier.fromNamespaceAndPath("create", "cogwheel");
    private static final Identifier LARGE = Identifier.fromNamespaceAndPath("create", "large_cogwheel");

    private SubLevelCogwheelRenderPolicy() {
    }

    public static boolean isPlainCogwheel(final BlockState state) {
        if (!state.hasBlockEntity()) return false;
        final Identifier name = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return SMALL.equals(name) || LARGE.equals(name);
    }

    public static boolean hasDynamicRenderer(final BlockEntity blockEntity) {
        return blockEntity != null && !blockEntity.isRemoved()
                && SubLevelBlockEntityRenderRegistry.hasRenderer(blockEntity.getType());
    }
}
