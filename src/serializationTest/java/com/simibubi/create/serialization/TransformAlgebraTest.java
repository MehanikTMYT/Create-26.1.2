package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * The transform algebra restored onto {@link SuperByteBuffer}, checked as mathematics.
 *
 * Compilation proves only that the names exist. What matters is that a centred rotation pivots on the
 * block centre and not the origin, that radians and degrees do not get swapped, that the order of
 * operations is the order the caller wrote, and that the normal matrix keeps up with the pose - a
 * non-uniform scale that leaves normals untouched produces lighting that is wrong in a way no compiler
 * reports.
 *
 * Every expectation below is derived from a matrix built independently in the test, not from the
 * implementation, so the two have to agree rather than merely be consistent with themselves.
 */
class TransformAlgebraTest {

	private static final float EPS = 1.0e-5f;

	/** The smallest thing that is a SuperByteBuffer: a real PoseStack and nothing else. */
	private static final class Stub implements SuperByteBuffer {
		private final PoseStack stack = new PoseStack();

		@Override
		public PoseStack getTransforms() {
			return stack;
		}

		@Override
		public void renderInto(PoseStack ms, VertexConsumer consumer) {
		}

		@Override
		public boolean isEmpty() {
			return true;
		}

		@SuppressWarnings("unchecked")
		private <Self extends SuperByteBuffer> Self self() {
			return (Self) this;
		}

		@Override
		public <Self extends SuperByteBuffer> Self reset() {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self color(int color) {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self color(int r, int g, int b, int a) {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self disableDiffuse() {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self shiftUV(SpriteShiftEntry entry) {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self shiftUVScrolling(SpriteShiftEntry entry, float u, float v) {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self shiftUVtoSheet(SpriteShiftEntry entry, float u, float v, int s) {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self overlay(int overlay) {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self light(int packedLight) {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self useLevelLight(BlockAndLightGetter level) {
			return self();
		}

		@Override
		public <Self extends SuperByteBuffer> Self useLevelLight(BlockAndLightGetter level, Matrix4f lightTransform) {
			return self();
		}
	}

	private static Stub buffer() {
		return new Stub();
	}

	private static Matrix4f pose(SuperByteBuffer buffer) {
		return buffer.getTransforms()
			.last()
			.pose();
	}

	private static void assertMatrix(Matrix4f expected, Matrix4f actual, String what) {
		for (int column = 0; column < 4; column++)
			for (int row = 0; row < 4; row++)
				assertEquals(expected.get(column, row), actual.get(column, row), EPS,
					what + " differs at column " + column + " row " + row);
	}

	private static Vector3f apply(SuperByteBuffer buffer, float x, float y, float z) {
		return pose(buffer).transformPosition(new Vector3f(x, y, z));
	}

	private static void assertPoint(float x, float y, float z, Vector3f actual, String what) {
		assertEquals(x, actual.x, EPS, what + " x");
		assertEquals(y, actual.y, EPS, what + " y");
		assertEquals(z, actual.z, EPS, what + " z");
	}

	@Test
	void identityIsIdentity() {
		assertMatrix(new Matrix4f(), pose(buffer()), "a fresh buffer");
	}

	@Test
	void translateMovesThePoint() {
		assertPoint(1, 2, 3, apply(buffer().translate(1, 2, 3), 0, 0, 0), "translated origin");
		assertMatrix(new Matrix4f().translate(1, 2, 3), pose(buffer().translate(1, 2, 3)), "translation");
	}

	@Test
	void uniformScaleScalesEveryAxis() {
		assertPoint(2, 4, 6, apply(buffer().scale(2), 1, 2, 3), "uniformly scaled point");
	}

	@Test
	void nonUniformScaleScalesEachAxisSeparately() {
		assertPoint(2, 6, 12, apply(buffer().scale(2, 3, 4), 1, 2, 3), "non-uniformly scaled point");
	}

	@Test
	void negativeScaleMirrors() {
		assertPoint(-1, 2, 3, apply(buffer().scale(-1, 1, 1), 1, 2, 3), "mirrored point");
	}

	@Test
	void quarterTurnsMatchAnIndependentlyBuiltMatrix() {
		for (Direction axis : new Direction[] { Direction.EAST, Direction.UP, Direction.SOUTH }) {
			Matrix4f expected = new Matrix4f().rotate(new Quaternionf()
				.setAngleAxis(Mth.HALF_PI, axis.getStepX(), axis.getStepY(), axis.getStepZ()));
			assertMatrix(expected, pose(buffer().rotate(Mth.HALF_PI, axis)), "quarter turn about " + axis);
		}
	}

	@Test
	void degreeVariantsTakeDegreesAndRadianVariantsTakeRadians() {
		// The whole point of keeping both spellings: ninety of one is pi-over-two of the other.
		assertMatrix(pose(buffer().rotateY(Mth.HALF_PI)), pose(buffer().rotateYDegrees(90)),
			"rotateYDegrees(90) against rotateY(pi/2)");
		assertMatrix(pose(buffer().rotateX(Mth.HALF_PI)), pose(buffer().rotateXDegrees(90)), "x");
		assertMatrix(pose(buffer().rotateZ(Mth.HALF_PI)), pose(buffer().rotateZDegrees(90)), "z");
	}

	@Test
	void centredRotationPivotsOnTheBlockCentre() {
		// The concrete case: a point on the block's east face, turned a quarter turn about the vertical
		// axis through the block's middle. Pivoting on the origin instead would send it somewhere else
		// entirely, which is exactly the mistake this restoration had to avoid.
		Vector3f actual = apply(buffer().rotateCentered(Mth.HALF_PI, Direction.UP), 1, 0.5f, 0.5f);

		Matrix4f expected = new Matrix4f().rotateAround(
			new Quaternionf().setAngleAxis(Mth.HALF_PI, 0, 1, 0), 0.5f, 0.5f, 0.5f);
		Vector3f reference = expected.transformPosition(new Vector3f(1, 0.5f, 0.5f));

		assertPoint(reference.x, reference.y, reference.z, actual, "centred quarter turn");
		// And it stays on the block: a centred rotation cannot move a face point off the unit cube.
		assertTrue(actual.x >= -EPS && actual.x <= 1 + EPS, "x stayed within the block: " + actual.x);
		assertTrue(actual.z >= -EPS && actual.z <= 1 + EPS, "z stayed within the block: " + actual.z);
	}

	@Test
	void centreAndUncentreAreInverses() {
		assertMatrix(new Matrix4f(), pose(buffer().center()
			.uncenter()), "centre then uncentre");
		assertMatrix(pose(buffer().rotateCentered(Mth.HALF_PI, Direction.UP)), pose(buffer().center()
			.rotateY(Mth.HALF_PI)
			.uncenter()), "rotateCentered against centre/rotate/uncentre");
	}

	@Test
	void orderOfOperationsIsTheOrderWritten() {
		Vector3f translateThenRotate = apply(buffer().translate(1, 0, 0)
			.rotateY(Mth.HALF_PI), 0, 0, 0);
		Vector3f rotateThenTranslate = apply(buffer().rotateY(Mth.HALF_PI)
			.translate(1, 0, 0), 0, 0, 0);

		assertPoint(1, 0, 0, translateThenRotate, "translate then rotate leaves the origin where it was put");
		assertFalse(Math.abs(rotateThenTranslate.x - 1) < EPS && Math.abs(rotateThenTranslate.z) < EPS,
			"rotate then translate must not land in the same place: " + rotateThenTranslate);
	}

	@Test
	void nestedTransformsCompose() {
		Matrix4f expected = new Matrix4f().translate(1, 2, 3)
			.rotate(new Quaternionf().setAngleAxis(Mth.HALF_PI, 0, 1, 0))
			.scale(2);
		assertMatrix(expected, pose(buffer().translate(1, 2, 3)
			.rotateY(Mth.HALF_PI)
			.scale(2)), "composed transform");
	}

	@Test
	void translateBackUndoesTranslate() {
		assertMatrix(new Matrix4f(), pose(buffer().translate(3, -2, 7)
			.translateBack(3, -2, 7)), "translate then translateBack");
	}

	@Test
	void rotationRotatesTheNormalMatrix() {
		SuperByteBuffer rotated = buffer().rotateY(Mth.HALF_PI);
		Matrix3f normal = rotated.getTransforms()
			.last()
			.normal();
		Matrix3f expected = new Matrix3f().rotate(new Quaternionf().setAngleAxis(Mth.HALF_PI, 0, 1, 0));
		for (int column = 0; column < 3; column++)
			for (int row = 0; row < 3; row++)
				assertEquals(expected.get(column, row), normal.get(column, row), EPS,
					"normal matrix under rotation at " + column + "," + row);
	}

	@Test
	void nonUniformScaleDoesNotLeaveTheNormalMatrixBehind() {
		// A pose scaled unevenly needs its normals rebuilt by inverse-transpose; leaving them as they
		// were is the classic lighting bug, and it is silent.
		SuperByteBuffer scaled = buffer().scale(1, 2, 4);
		Matrix3f normal = scaled.getTransforms()
			.last()
			.normal();

		Matrix3f expected = new Matrix3f(pose(scaled)).invert()
			.transpose();
		for (int column = 0; column < 3; column++)
			for (int row = 0; row < 3; row++)
				assertEquals(expected.get(column, row), normal.get(column, row), EPS,
					"normal matrix under non-uniform scale at " + column + "," + row);
	}

	@Test
	void transformAppliesAnotherStacksPose() {
		PoseStack other = new PoseStack();
		other.translate(1, 2, 3);
		other.mulPose(new Quaternionf().setAngleAxis(Mth.HALF_PI, 0, 1, 0));

		Matrix4f expected = new Matrix4f(other.last()
			.pose());
		assertMatrix(expected, pose(buffer().transform(other)), "transform(PoseStack)");
	}

	@Test
	void nudgeIsTinyAndStableForASeed() {
		Vector3f once = apply(buffer().nudge(1234), 0, 0, 0);
		Vector3f twice = apply(buffer().nudge(1234), 0, 0, 0);
		assertPoint(once.x, once.y, once.z, twice, "same seed, same nudge");
		assertTrue(Math.abs(once.x) < 0.005f && Math.abs(once.y) < 0.005f && Math.abs(once.z) < 0.005f,
			"a nudge is sub-pixel: " + once);
	}
}
