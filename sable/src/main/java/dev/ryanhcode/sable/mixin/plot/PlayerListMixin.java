package dev.ryanhcode.sable.mixin.plot;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.Sable;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PlayerList.class, priority = 900)
public abstract class PlayerListMixin {

    @Shadow
    public abstract MinecraftServer getServer();

    @WrapMethod(method = "broadcast")
    private void sable$projectBroadcastOrigin(
            final Player excluded,
            final double x,
            final double y,
            final double z,
            final double radius,
            final ResourceKey<Level> dimension,
            final Packet<?> packet,
            final Operation<Void> original
    ) {
        final ServerLevel level = this.getServer().getLevel(dimension);
        if (level != null && Sable.HELPER.getContaining(level, x, z) != null) {
            final Vec3 world = Sable.HELPER.projectOutOfSubLevel(level, new Vec3(x, y, z));
            // Only project the center of the range check. The packet keeps its original
            // coordinates, and the wrapped vanilla method still runs other mods' hooks.
            original.call(excluded, world.x, world.y, world.z, radius, dimension, packet);
            return;
        }
        original.call(excluded, x, y, z, radius, dimension, packet);
    }

    @WrapOperation(method = "broadcast", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getX()D"))
    private double sable$projectedX(final ServerPlayer entity, final Operation<Double> original) {
        return Sable.HELPER.projectOutOfSubLevel(entity.level(), entity.position()).x;
    }

    @WrapOperation(method = "broadcast", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getY()D"))
    private double sable$projectedY(final ServerPlayer entity, final Operation<Double> original) {
        return Sable.HELPER.projectOutOfSubLevel(entity.level(), entity.position()).y;
    }

    @WrapOperation(method = "broadcast", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getZ()D"))
    private double sable$projectedZ(final ServerPlayer entity, final Operation<Double> original) {
        return Sable.HELPER.projectOutOfSubLevel(entity.level(), entity.position()).z;
    }
}
