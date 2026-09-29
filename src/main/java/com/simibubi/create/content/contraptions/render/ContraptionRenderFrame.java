package com.simibubi.create.content.contraptions.render;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndLightGetter;

/**
 * The moving frame a contraption's parts are drawn in, captured as values.
 *
 * <p>A contraption is not an entity with an extra transform: its parts live in a local coordinate
 * system that is itself moving, and every actor draws through it. Until 26.1 that system was
 * {@link ContraptionMatrices} - five mutable {@code PoseStack}s and matrices, set up at the top of
 * the entity's render and {@linkplain ContraptionMatrices#clear() cleared} at the bottom, with the
 * actors drawing in between. That works only while drawing is immediate.
 *
 * <p>It is not, any more. A renderer extracts state and the pipeline draws later, by which time the
 * shared matrices have been cleared and re-set-up for a different contraption. Handing an actor the
 * live {@code ContraptionMatrices} would compile and would draw through whatever frame happened to
 * be current at callback time - the classic version of this bug, on geometry that is moving.
 *
 * <p>So the frame is snapshotted once during extraction and travels as values. {@code
 * ContraptionMatrices} keeps its job of <em>building</em> the frame; it just stops being the thing
 * that survives into drawing.
 *
 * @param model          contraption-local space to entity space, copied out of the model stack
 * @param levelLight     where per-vertex light is sampled from - see below
 * @param lightTransform local position to world position, applied before that sampling
 * @param partialTicks   the partial tick this frame was built for
 */
public record ContraptionRenderFrame(PoseStack.Pose model, BlockAndLightGetter levelLight,
	Matrix4f lightTransform, float partialTicks) {

	/**
	 * The light source travels with the frame because {@code useLevelLight} needs it and the transform
	 * together, and both are the same for every actor on a contraption.
	 *
	 * <p>It is typed as {@link BlockAndLightGetter} rather than {@code Level} on purpose. That is the
	 * narrowest interface the operation needs - block states and light levels, read-only - and 26.1
	 * made it the parameter Catnip asks for. Narrowing it here is what keeps a gameplay level out of
	 * the drawing half while still sampling the light the contraption is actually standing in.
	 */

	/**
	 * Copies the frame out of the live matrices.
	 *
	 * <p>Both members are copied, not referenced: {@code getModel()} hands out the mutable stack the
	 * owner is still pushing and popping on, and {@code getWorld()} is re-translated for every
	 * contraption in the frame.
	 */
	public static ContraptionRenderFrame snapshot(ContraptionMatrices matrices, BlockAndLightGetter levelLight,
		float partialTicks) {
		return new ContraptionRenderFrame(matrices.getModel()
			.last()
			.copy(), levelLight, new Matrix4f(matrices.getWorld()), partialTicks);
	}

	/**
	 * The same frame, moved to one actor's block position.
	 *
	 * <p>This is the {@code translate(blockInfo.pos())} the owner used to push onto the shared model
	 * stack before calling each actor and pop afterwards. Returning a new frame is what replaces the
	 * push/pop pair: there is no shared stack to unwind, so an actor cannot leave the frame dirty for
	 * the next one.
	 */
	public ContraptionRenderFrame at(BlockPos localPos) {
		PoseStack.Pose moved = model.copy();
		moved.translate(localPos.getX(), localPos.getY(), localPos.getZ());
		return new ContraptionRenderFrame(moved, levelLight, lightTransform, partialTicks);
	}

	/** A fresh stack carrying this frame, for code that still needs a {@link PoseStack}. */
	public PoseStack toPoseStack() {
		PoseStack stack = new PoseStack();
		stack.last()
			.set(model);
		return stack;
	}

}
