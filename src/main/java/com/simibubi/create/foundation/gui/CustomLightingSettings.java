package com.simibubi.create.foundation.gui;

import java.nio.ByteBuffer;

import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;

import net.createmod.catnip.api.client.gui.ILightingSettings;

/**
 * A diffuse light pair for Create's own in-GUI 3D renders.
 *
 * <p>26.1 moved diffuse lighting off the immediate pipeline: there is no
 * {@code setShaderLights(Vector3f, Vector3f)} any more, because a shader reads its two light
 * directions out of a uniform buffer. Vanilla's {@link Lighting} fills one such buffer with the five
 * fixed setups it needs and points the pipeline at a slice of it per draw - and both that buffer and
 * the method that writes it are private, so there is no vanilla entry to install an arbitrary pair.
 *
 * <p>What is public is the shape of the thing: {@link Lighting#UBO_SIZE} is the std140 layout of two
 * vec3s, {@link Std140Builder} writes that layout, and {@link RenderSystem#setShaderLights} takes any
 * slice. So Create owns a buffer of its own, in the same format, and points the pipeline at it. This
 * is not reaching into vanilla's buffer; it is building a second one the same way vanilla builds its
 * first, which is the only honest way to keep an arbitrary light pair working.
 */
public class CustomLightingSettings implements ILightingSettings {

	private Vector3f light1;
	private Vector3f light2;

	/**
	 * The uniform buffer holding this pair, created on first use.
	 *
	 * <p>It cannot be built in the constructor: these settings are static finals on classes that load
	 * long before there is a GPU device to allocate from. There is one buffer per settings object and
	 * they live as long as the game does, which is how vanilla treats its own.
	 */
	private @Nullable GpuBuffer buffer;

	protected CustomLightingSettings(float yRot, float xRot) {
		init(yRot, xRot, 0, 0, false);
	}

	protected CustomLightingSettings(float yRot1, float xRot1, float yRot2, float xRot2) {
		init(yRot1, xRot1, yRot2, xRot2, true);
	}

	protected void init(float yRot1, float xRot1, float yRot2, float xRot2, boolean doubleLight) {
		light1 = new Vector3f(0, 0, 1);
		light1.rotate(Axis.YP.rotationDegrees(yRot1));
		light1.rotate(Axis.XN.rotationDegrees(xRot1));

		if (doubleLight) {
			light2 = new Vector3f(0, 0, 1);
			light2.rotate(Axis.YP.rotationDegrees(yRot2));
			light2.rotate(Axis.XN.rotationDegrees(xRot2));
		} else {
			light2 = new Vector3f();
		}
	}

	@Override
	public void apply() {
		RenderSystem.setShaderLights(uniformBuffer().slice(0, Lighting.UBO_SIZE));
	}

	private GpuBuffer uniformBuffer() {
		GpuBuffer current = buffer;
		if (current != null && !current.isClosed())
			return current;

		try (MemoryStack stack = MemoryStack.stackPush()) {
			ByteBuffer contents = Std140Builder.onStack(stack, Lighting.UBO_SIZE)
				.putVec3(light1)
				.putVec3(light2)
				.get();
			current = RenderSystem.getDevice()
				.createBuffer(() -> "Create lighting UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
					contents);
		}

		buffer = current;
		return current;
	}

	public static Builder builder() {
		return new Builder();
	}

	public static class Builder {

		private float yRot1, xRot1;
		private float yRot2, xRot2;
		private boolean doubleLight;

		public Builder firstLightRotation(float yRot, float xRot) {
			yRot1 = yRot;
			xRot1 = xRot;
			return this;
		}

		public Builder secondLightRotation(float yRot, float xRot) {
			yRot2 = yRot;
			xRot2 = xRot;
			doubleLight = true;
			return this;
		}

		public Builder doubleLight() {
			doubleLight = true;
			return this;
		}

		public CustomLightingSettings build() {
			if (doubleLight) {
				return new CustomLightingSettings(yRot1, xRot1, yRot2, xRot2);
			} else {
				return new CustomLightingSettings(yRot1, xRot1);
			}
		}

	}

}
