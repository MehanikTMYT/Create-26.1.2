package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.content.contraptions.minecart.MinecartPassHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.block.state.BlockState;

/** Restores NeoForge's removed {@code onMinecartPass} rail hook; see {@link MinecartPassHandler}. */
@Mixin(AbstractMinecart.class)
public abstract class AbstractMinecartMixin {

	@Inject(method = "moveAlongTrack", at = @At("HEAD"))
	private void create$onMinecartPass(ServerLevel level, CallbackInfo ci) {
		AbstractMinecart self = (AbstractMinecart) (Object) this;
		BlockPos pos = self.getCurrentBlockPosOrRailBelow();
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof MinecartPassHandler handler)
			handler.onMinecartPass(state, level, pos, self);
	}
}
