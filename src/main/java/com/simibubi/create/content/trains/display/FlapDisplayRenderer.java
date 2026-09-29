package com.simibubi.create.content.trains.display;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.render.CachedBuffers;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Flap displays are not static text: every character can independently be mid-spin, substituting a
 * different glyph each frame while it settles (font used both for final world-space drawing and for
 * glyph-layout that drives the animation itself). That substitution logic reads
 * {@link AnimationTime} and the block entity's live layout ({@code FlapDisplaySection}), so it runs
 * in {@link #extractSafe}; everything it produces is values (codepoints, positions, colours), never a
 * retained {@code BakedGlyph} or {@code FontSet} - those are looked up fresh in {@link #submitSafe},
 * the same lifecycle vanilla's own {@code Font} uses every frame for the same objects.
 */
public class FlapDisplayRenderer extends KineticBlockEntityRenderer<FlapDisplayBlockEntity, FlapDisplayRenderer.State> {

	public FlapDisplayRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	/** One resolved character: which codepoint, where (line-local x, y is fixed per line), and colour. */
	record GlyphDraw(int codepoint, float x, int color) {}

	record LineDraw(List<GlyphDraw> glyphs) {}

	public static class State extends KineticBlockEntityRenderState {
		boolean isController;
		Direction facing = Direction.NORTH;
		List<LineDraw> lines = List.of();
	}

	@Override
	protected void extractSafe(FlapDisplayBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.isController = be.isController;
		if (!be.isController)
			return;

		state.facing = be.getBlockState()
			.getValue(FlapDisplayBlock.HORIZONTAL_FACING);

		List<FlapDisplayLayout> lines = be.getLines();
		List<LineDraw> lineDraws = new ArrayList<>(lines.size());
		for (int j = 0; j < lines.size(); j++) {
			List<FlapDisplaySection> sections = lines.get(j)
				.getSections();
			int color = be.getLineColor(j);
			boolean paused = !be.isSpeedRequirementFulfilled();
			boolean glowing = be.isLineGlowing(j);
			lineDraws.add(extractLine(be, sections, color, paused, glowing, j));
		}
		state.lines = lineDraws;
	}

	/**
	 * One line's worth of glyphs, in line-local coordinates. Mirrors the section loop's old matrix
	 * bookkeeping ({@code ms.translate(section.size + gap, 0, 0)} between sections, an {@code x}
	 * float local to each section in between) as a single running float accumulator instead - both
	 * were always a pure X-axis shift, so nothing is lost collapsing them into one number per glyph.
	 */
	private static LineDraw extractLine(FlapDisplayBlockEntity be, List<FlapDisplaySection> sections, int color,
		boolean paused, boolean glowing, int lineIndex) {
		float a = glowing ? .975f : .85f;
		float r = (color >> 16 & 255) / 255f;
		float g = (color >> 8 & 255) / 255f;
		float b = (color & 255) / 255f;

		Level level = be.getLevel();
		int ticks = paused ? 0 : AnimationTime.getTicks(level);
		float time = paused ? 0 : AnimationTime.getRenderTime(level);

		List<GlyphDraw> glyphs = new ArrayList<>();
		float sectionStartX = 0;

		for (int i = 0; i < sections.size(); i++) {
			FlapDisplaySection section = sections.get(i);
			String text = section.renderCharsIndividually() || !section.spinning[0] ? section.text
				: section.cyclingOptions[((ticks / 3) + i * 13) % section.cyclingOptions.length];

			GlyphExtractor extractor =
				new GlyphExtractor(section, r, g, b, a, ticks, time, paused, lineIndex, sectionStartX, glyphs);
			StringDecomposer.iterateFormatted(text, Style.EMPTY, extractor);
			sectionStartX += section.size + (section.hasGap ? 8 : 1);
		}

		return new LineDraw(glyphs);
	}

	/**
	 * Extraction-time equivalent of the old {@code FlapDisplayRenderOutput}: same per-character
	 * substitution logic (spinning glyphs cycling through {@code cyclingOptions}, the settling
	 * {@code '_'}/{@code '-'} flaps), but it resolves a codepoint and a position instead of drawing -
	 * the actual {@code BakedGlyph} lookup happens later, in {@link #submitSafe}.
	 */
	private static class GlyphExtractor implements FormattedCharSink {
		final FlapDisplaySection section;
		final float r, g, b, a;
		final int ticks;
		final float time;
		final boolean paused;
		final int lineIndex;
		final List<GlyphDraw> glyphs;
		float x;

		GlyphExtractor(FlapDisplaySection section, float r, float g, float b, float a, int ticks, float time,
			boolean paused, int lineIndex, float startX, List<GlyphDraw> glyphs) {
			this.section = section;
			this.r = r;
			this.g = g;
			this.b = b;
			this.a = a;
			this.ticks = ticks;
			this.time = time;
			this.paused = paused;
			this.lineIndex = lineIndex;
			this.x = startX;
			this.glyphs = glyphs;
		}

		@Override
		public boolean accept(int charIndex, Style style, int glyph) {
			float dim = 1;

			if (section.renderCharsIndividually() && section.spinning[Math.min(charIndex, section.spinning.length)]) {
				float speed = section.spinningTicks > 5 && section.spinningTicks < 20 ? 1.75f : 2.5f;
				float cycle = (time / speed) + charIndex * 16.83f + lineIndex * 0.75f;
				float partial = cycle % 1;
				char cyclingGlyph = section.cyclingOptions[((int) cycle) % section.cyclingOptions.length].charAt(0);
				glyph = paused ? cyclingGlyph : partial > 1 / 2f ? partial > 3 / 4f ? '_' : '-' : cyclingGlyph;
				dim = 0.75f;
			}

			GlyphSource glyphSource = fontGlyphSource();
			// Width is deliberately read once, from the pre-substitution glyph, and never refreshed
			// below - the original did the same: the '-'/'_' placeholders are chosen by matching this
			// same width (6 -> wide flap, 1 -> narrow), so cursor advancement stays keyed to the real
			// character's width even while a different glyph is drawn in its place.
			float glyphWidth = glyphSource.getGlyph(glyph)
				.info()
				.getAdvance(false);

			if (!section.renderCharsIndividually() && section.spinning[0]) {
				glyph = ticks % 3 == 0 ? glyphWidth == 6 ? '-' : glyphWidth == 1 ? '\'' : glyph : glyph;
				glyph = ticks % 3 == 2 ? glyphWidth == 6 ? '_' : glyphWidth == 1 ? '.' : glyph : glyph;
				if (ticks % 3 != 1)
					dim = 0.75f;
			}

			float red = this.r * dim;
			float green = this.g * dim;
			float blue = this.b * dim;
			// style.getColor()/isObfuscated()/isItalic() are always default here - every caller of
			// StringDecomposer.iterateFormatted in this file passes Style.EMPTY, never rich text.

			float standardWidth = section.wideFlaps ? FlapDisplaySection.WIDE_MONOSPACE : FlapDisplaySection.MONOSPACE;

			if (section.renderCharsIndividually())
				x += (standardWidth - glyphWidth) / 2f;

			int packedColor = ARGB.colorFromFloat(a, red, green, blue);
			glyphs.add(new GlyphDraw(glyph, x, packedColor));

			if (section.renderCharsIndividually())
				x += standardWidth - (standardWidth - glyphWidth) / 2f;
			else
				x += glyphWidth;

			return true;
		}
	}

	private static GlyphSource fontGlyphSource() {
		return Minecraft.getInstance().font.provider.glyphs(FontDescription.DEFAULT);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (!state.isController)
			return;

		float scale = 1 / 32f;

		ms.pushPose();
		TransformStack.of(ms)
			.center()
			.rotateYDegrees(AngleHelper.horizontalAngle(state.facing))
			.uncenter()
			.translate(0, 0, -3 / 16f);

		ms.translate(0, 1, 1);
		ms.scale(scale, scale, scale);
		ms.scale(1, -1, 1);
		ms.translate(0, 0, 1 / 2f);

		GlyphSource glyphSource = fontGlyphSource();

		for (LineDraw line : state.lines) {
			ms.pushPose();

			for (GlyphDraw glyphDraw : line.glyphs()) {
				BakedGlyph bakedglyph = glyphSource.getGlyph(glyphDraw.codepoint());
				TextRenderable.Styled renderable = bakedglyph.createGlyph(glyphDraw.x(), 0, glyphDraw.color(), 0,
					Style.EMPTY, 0, 0);
				if (renderable == null)
					continue;
				submitGlyph(ms, collector, renderable, state.lightCoords);
			}

			ms.popPose();
			ms.translate(0, 16, 0);
		}

		ms.popPose();
	}

	/** Every glyph/effect is its own deferred draw - see {@code StandardBogeyRenderer} for why. */
	private static void submitGlyph(PoseStack ms, SubmitNodeCollector collector, TextRenderable renderable,
		int light) {
		collector.submitCustomGeometry(ms, renderable.renderType(Font.DisplayMode.NORMAL),
			(pose, vertexConsumer) -> renderable.render(pose.pose(), vertexConsumer, light, false));
	}

	@Override
	protected SuperByteBuffer getRotatedModel(State state) {
		return CachedBuffers.partialFacingVertical(AllPartialModels.SHAFTLESS_COGWHEEL, state.renderedBlockState,
			state.renderedBlockState.getValue(FlapDisplayBlock.HORIZONTAL_FACING));
	}

	/**
	 * Was {@code shouldRenderOffScreen(FlapDisplayBlockEntity be) { return be.isController; }} - a
	 * per-instance answer the modern, parameterless {@code shouldRenderOffScreen()} cannot express
	 * (it's a per-renderer-class constant now). {@code true} is the conservative direction: only the
	 * controller actually draws text past the block's own bounds ({@link #submitSafe} already returns
	 * early for the rest), so this costs a culling check on non-controller instances, never makes a
	 * controller's text disappear.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

}
