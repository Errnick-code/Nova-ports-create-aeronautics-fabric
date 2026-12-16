package dev.ryanhcode.sable.mixin.plot;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.Sable;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PlayerList.class, priority = 900)
public class PlayerListMixin {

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
