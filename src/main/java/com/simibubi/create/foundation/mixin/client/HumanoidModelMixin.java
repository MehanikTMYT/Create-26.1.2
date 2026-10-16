package com.simibubi.create.foundation.mixin.client;

import com.simibubi.create.foundation.utility.CreateClientAccess;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.foundation.render.PlayerSkyhookRenderer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

// PORT(26.1): setupAnim takes the render state. Skyhook poses still need the player (UUID, main arm, held item),
// so the avatar's entity id is resolved in the client level, as before only for client players.
@Mixin(HumanoidModel.class)
public class HumanoidModelMixin {
	@Shadow
	@Final
	public ModelPart body;

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("RETURN"))
	private void create$afterSetupAnim(HumanoidRenderState state, CallbackInfo callbackInfo) {
		AbstractClientPlayer player = create$player(state);
		if (player != null)
			PlayerSkyhookRenderer.afterSetupAnim(player, (HumanoidModel<?>) (Object) this);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("HEAD"))
	private void create$beforeSetupAnim(HumanoidRenderState state, CallbackInfo callbackInfo) {
		AbstractClientPlayer player = create$player(state);
		if (player != null)
			PlayerSkyhookRenderer.beforeSetupAnim(player, (HumanoidModel<?>) (Object) this);
	}

	@Unique
	private static @Nullable AbstractClientPlayer create$player(HumanoidRenderState state) {
		Level level = CreateClientAccess.level();
		if (!(state instanceof AvatarRenderState avatar) || level == null)
			return null;
		return level.getEntity(avatar.id) instanceof AbstractClientPlayer player ? player : null;
	}
}
