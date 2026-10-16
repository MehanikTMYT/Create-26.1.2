package com.simibubi.create.content.trains;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.render.RenderTypes;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleGroupsEvent;

public class CubeParticle extends Particle {

	public static final Vec3[] CUBE = {
		// TOP
		new Vec3(1, 1, -1), new Vec3(1, 1, 1), new Vec3(-1, 1, 1), new Vec3(-1, 1, -1),

		// BOTTOM
		new Vec3(-1, -1, -1), new Vec3(-1, -1, 1), new Vec3(1, -1, 1), new Vec3(1, -1, -1),

		// FRONT
		new Vec3(-1, -1, 1), new Vec3(-1, 1, 1), new Vec3(1, 1, 1), new Vec3(1, -1, 1),

		// BACK
		new Vec3(1, -1, -1), new Vec3(1, 1, -1), new Vec3(-1, 1, -1), new Vec3(-1, -1, -1),

		// LEFT
		new Vec3(-1, -1, -1), new Vec3(-1, 1, -1), new Vec3(-1, 1, 1), new Vec3(-1, -1, 1),

		// RIGHT
		new Vec3(1, -1, 1), new Vec3(1, 1, 1), new Vec3(1, 1, -1), new Vec3(1, -1, -1) };

	/**
	 * PORT(26.1): particles are grouped by {@link ParticleRenderType} and each group extracts a render state. Cubes
	 * are not single quads, so they get their own group, registered through {@link RegisterParticleGroupsEvent}, which
	 * submits all cubes as custom geometry with {@link RenderTypes#cubeParticle()}.
	 */
	public static final ParticleRenderType RENDER_TYPE = new ParticleRenderType("create:cube");

	protected float r = 1, g = 1, b = 1, alpha = 1;
	protected float scale;
	protected boolean hot;

	public CubeParticle(ClientLevel world, double x, double y, double z, double motionX, double motionY, double motionZ) {
		super(world, x, y, z);
		this.xd = motionX;
		this.yd = motionY;
		this.zd = motionZ;

		setScale(0.2F);
	}

	public void setScale(float scale) {
		this.scale = scale;
		this.setSize(scale * 0.5f, scale * 0.5f);
	}

	public void averageAge(int age) {
		this.lifetime = (int) (age + (random.nextDouble() * 2D - 1D) * 8);
	}

	public void setColor(float r, float g, float b) {
		this.r = r;
		this.g = g;
		this.b = b;
	}

	public void setHot(boolean hot) {
		this.hot = hot;
	}

	private boolean billowing = false;

	@Override
	public void tick() {
		if (this.hot && this.age > 0) {
			if (this.yo == this.y) {
				billowing = true;
				stoppedByCollision = false; // Prevent motion being ignored due to vertical collision
				if (this.xd == 0 && this.zd == 0) {
					Vec3 diff = Vec3.atLowerCornerOf(BlockPos.containing(x, y, z))
						.add(0.5, 0.5, 0.5)
						.subtract(x, y, z);
					this.xd = -diff.x * 0.1;
					this.zd = -diff.z * 0.1;
				}
				this.xd *= 1.1;
				this.yd *= 0.9;
				this.zd *= 1.1;
			} else if (billowing) {
				this.yd *= 1.2;
			}
		}
		super.tick();
	}

	private CubeState extract(Camera camera, float partialTicks) {
		Vec3 projectedView = camera.position();
		float lerpedX = (float) (Mth.lerp(partialTicks, this.xo, this.x) - projectedView.x());
		float lerpedY = (float) (Mth.lerp(partialTicks, this.yo, this.y) - projectedView.y());
		float lerpedZ = (float) (Mth.lerp(partialTicks, this.zo, this.z) - projectedView.z());
		double ageMultiplier = 1 - Math.pow(Mth.clamp(age + partialTicks, 0, lifetime), 3) / Math.pow(lifetime, 3);
		return new CubeState(lerpedX, lerpedY, lerpedZ, (float) (scale * ageMultiplier), r, g, b, alpha);
	}

	@Override
	public ParticleRenderType getGroup() {
		return RENDER_TYPE;
	}

	private record CubeState(float x, float y, float z, float size, float r, float g, float b, float alpha) {
		void emit(PoseStack.Pose pose, VertexConsumer builder) {
			// int light = getBrightnessForRender(p_225606_3_);
			int light = LightCoordsUtil.FULL_BRIGHT;
			for (int i = 0; i < 6; i++) {
				// 6 faces to a cube
				for (int j = 0; j < 4; j++) {
					Vec3 vec = CUBE[i * 4 + j].scale(-1);
					vec = vec
						/* .rotate(?) */
						.scale(size)
						.add(x, y, z);

					builder.addVertex(pose, (float) vec.x, (float) vec.y, (float) vec.z)
						.setUv((float) j / 2, j % 2)
						.setColor(r, g, b, alpha)
						.setLight(light);
				}
			}
		}
	}

	public static class Group extends ParticleGroup<CubeParticle> {
		public Group(ParticleEngine engine) {
			super(engine);
		}

		@Override
		public ParticleGroupRenderState extractRenderState(Frustum frustum, Camera camera, float partialTicks) {
			List<CubeState> cubes = new ArrayList<>(particles.size());
			for (CubeParticle particle : particles)
				if (frustum.pointInFrustum(particle.x, particle.y, particle.z))
					cubes.add(particle.extract(camera, partialTicks));
			return new GroupState(cubes);
		}
	}

	private record GroupState(List<CubeState> cubes) implements ParticleGroupRenderState {
		@Override
		public void submit(SubmitNodeCollector collector, CameraRenderState camera) {
			if (cubes.isEmpty())
				return;
			collector.submitCustomGeometry(new PoseStack(), RenderTypes.cubeParticle(), (pose, buffer) -> {
				for (CubeState cube : cubes)
					cube.emit(pose, buffer);
			});
		}
	}

	@EventBusSubscriber(value = Dist.CLIENT)
	public static class Registration {
		@SubscribeEvent
		public static void registerGroup(RegisterParticleGroupsEvent event) {
			event.register(RENDER_TYPE, Group::new);
		}
	}

	public static ParticleProvider<CubeParticleData> provider() {
		return new Factory();
	}

	public static class Factory implements ParticleProvider<CubeParticleData> {

		@Override
		public Particle createParticle(CubeParticleData data, ClientLevel world, double x, double y, double z, double motionX,
			double motionY, double motionZ, RandomSource random) {
			CubeParticle particle = new CubeParticle(world, x, y, z, motionX, motionY, motionZ);
			particle.setColor(data.r, data.g, data.b);
			particle.setScale(data.scale);
			particle.averageAge(data.avgAge);
			particle.setHot(data.hot);
			return particle;
		}
	}
}
