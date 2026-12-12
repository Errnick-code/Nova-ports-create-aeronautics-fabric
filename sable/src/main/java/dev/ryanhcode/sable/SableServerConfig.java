package dev.ryanhcode.sable;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SableServerConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue SUB_LEVEL_SUBSTEPS_PER_TICK;
    public static final ModConfigSpec.BooleanValue SUB_LEVEL_STORAGE_PRUNING;

    static {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        SUB_LEVEL_SUBSTEPS_PER_TICK = builder
                .comment("How many times the physics simulation is stepped in every second. Higher values will be significantly more performance intensive, but will have higher accuracy.")
                .defineInRange("sub_level_substeps_per_tick", 2, 1, 10);

        SUB_LEVEL_STORAGE_PRUNING = builder
                .comment("Prunes and deletes empty sub-level storage files. Experimental.")
                .define("sub_level_storage_pruning", false);

        SPEC = builder.build();
    }

    private static boolean loggedFallback = false;

    private static void logFallbackOnce() {
        if (!loggedFallback) {
            loggedFallback = true;
            Sable.LOGGER.warn("Sable server config is not loaded yet; using default values until it loads");
        }
    }

    // PORT-NOTE(mc26.1): on Fabric the SERVER config is loaded by Forge Config API Port when the server starts.
    // These fall back to the defaults when it is not loaded (yet), so early or client-side reads never throw.
    public static int substepsPerTick() {
        if (SPEC.isLoaded()) {
            return SUB_LEVEL_SUBSTEPS_PER_TICK.getAsInt();
        }
        logFallbackOnce();
        return SUB_LEVEL_SUBSTEPS_PER_TICK.getDefault();
    }

    public static boolean storagePruning() {
        if (SPEC.isLoaded()) {
            return SUB_LEVEL_STORAGE_PRUNING.get();
        }
        logFallbackOnce();
        return SUB_LEVEL_STORAGE_PRUNING.getDefault();
    }
}
