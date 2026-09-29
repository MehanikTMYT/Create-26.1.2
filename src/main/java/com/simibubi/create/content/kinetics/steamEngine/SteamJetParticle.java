package com.simibubi.create.content.kinetics.steamEngine;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.math.Axis;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public class SteamJetParticle extends SimpleAnimatedParticle {

	private float yaw, pitch;

	protected SteamJetParticle(ClientLevel world, SteamJetParticleData data, double x, double y, double z, double dx,
		double dy, double dz, SpriteSet sprite) {
		super(world, x, y, z, sprite, world.getRandom().nextFloat() * .5f);
		xd = 0;
		yd = 0;
		zd = 0;
		gravity = 0;
		quadSize = .375f;
		setLifetime(21);
		setPos(x, y, z);
		roll = oRoll = world.getRandom().nextFloat() * Mth.PI;
		yaw = (float) Mth.atan2(dx, dz) - Mth.PI;
		pitch = (float) Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) - Mth.PI / 2;
		this.setSpriteFromAge(sprite);
	}

	@Override
	public Layer getLayer() {
		return Layer.OPAQUE;
	}

	/**
	 * PORT(26.1): emitted through {@link QuadParticleRenderState}. Each of the four quads was built from the unit quad
	 * shifted by +1 in local y, then rotated and scaled; that equals the unshifted quad centred on the rotated,
	 * scaled offset. The old quad also mapped -x to the sprite's maximum U, so the U pair is swapped.
	 */
	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partialTicks) {
		Vec3 cameraPos = camera.position();
		float originX = (float) (x - cameraPos.x);
		float originY = (float) (y - cameraPos.y);
		float originZ = (float) (z - cameraPos.z);
		float spin = Mth.lerp(partialTicks, this.oRoll, this.roll);
		float size = this.getQuadSize(partialTicks);
		int light = this.getLightCoords(partialTicks);
		int color = ARGB.colorFromFloat(this.alpha, this.rCol, this.gCol, this.bCol);

		for (int i = 0; i < 4; i++) {
			Quaternionf quaternion = Axis.YP.rotation(yaw);
			quaternion.mul(Axis.XP.rotation(pitch));
			quaternion.mul(Axis.YP.rotation(spin + Mth.PI / 2 * i + roll));
			Vector3f centre = new Vector3f(0, 1, 0).rotate(quaternion)
				.mul(size)
				.add(originX, originY, originZ);
			state.add(getLayer(), centre.x(), centre.y(), centre.z(), quaternion.x, quaternion.y, quaternion.z,
				quaternion.w, size, getU1(), getU0(), getV0(), getV1(), color, light);
		}
	}

	@Override
	public int getLightCoords(float partialTick) {
		BlockPos blockpos = BlockPos.containing(this.x, this.y, this.z);
		return this.level.isLoaded(blockpos) ? LevelRenderer.getLightCoords(level, blockpos) : 0;
	}

	public static class Factory implements ParticleProvider<SteamJetParticleData> {
		private final SpriteSet spriteSet;

		public Factory(SpriteSet animatedSprite) {
			this.spriteSet = animatedSprite;
		}

		@Override
		public Particle createParticle(SteamJetParticleData data, ClientLevel worldIn, double x, double y, double z,
			double xSpeed, double ySpeed, double zSpeed, RandomSource random) {
			return new SteamJetParticle(worldIn, data, x, y, z, xSpeed, ySpeed, zSpeed, this.spriteSet);
		}
	}

}
