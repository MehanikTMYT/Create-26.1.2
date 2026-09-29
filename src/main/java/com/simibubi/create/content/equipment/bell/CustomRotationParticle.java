package com.simibubi.create.content.equipment.bell;

import org.joml.Quaternionf;

import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.util.ShadersModHelper;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class CustomRotationParticle extends SimpleAnimatedParticle {

	protected boolean mirror;
	protected int loopLength;

	public CustomRotationParticle(ClientLevel worldIn, double x, double y, double z, SpriteSet spriteSet, float yAccel) {
		super(worldIn, x, y, z, spriteSet, yAccel);
	}

	public void selectSpriteLoopingWithAge(SpriteSet sprite) {
		int loopFrame = age % loopLength;
		this.setSprite(sprite.get(loopFrame, loopLength));
	}

	public Quaternionf getCustomRotation(Camera camera, float partialTicks) {
		Quaternionf quaternion = new Quaternionf(camera.rotation());
		if (roll != 0.0F) {
			float angle = Mth.lerp(partialTicks, oRoll, roll);
			quaternion.mul(Axis.ZP.rotation(angle));
		}
		return quaternion;
	}

	/**
	 * PORT(26.1): particles no longer write vertices; they add quads to a {@link QuadParticleRenderState}. The quad
	 * uses {@link #getCustomRotation} instead of the camera-facing rotation. Create's old quad mapped +x to the
	 * sprite's minimum U unless mirrored (the reverse of the vanilla quad), so the U pair is swapped to keep the
	 * sprite orientation.
	 */
	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partialTicks) {
		Vec3 cameraPos = camera.position();
		float originX = (float) (Mth.lerp(partialTicks, xo, x) - cameraPos.x());
		float originY = (float) (Mth.lerp(partialTicks, yo, y) - cameraPos.y());
		float originZ = (float) (Mth.lerp(partialTicks, zo, z) - cameraPos.z());

		Quaternionf rotation = getCustomRotation(camera, partialTicks);
		float u0 = mirror ? getU0() : getU1();
		float u1 = mirror ? getU1() : getU0();
		int brightness = ShadersModHelper.isShaderPackInUse() ? LightCoordsUtil.pack(12, 15) : getLightCoords(partialTicks);
		state.add(getLayer(), originX, originY, originZ, rotation.x, rotation.y, rotation.z, rotation.w,
			getQuadSize(partialTicks), u0, u1, getV0(), getV1(), ARGB.colorFromFloat(alpha, rCol, gCol, bCol), brightness);
	}
}
