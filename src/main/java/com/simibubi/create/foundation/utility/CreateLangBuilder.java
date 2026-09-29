package com.simibubi.create.foundation.utility;

import java.util.List;

import com.google.common.base.Strings;

import net.createmod.catnip.api.lang.LangBuilder;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

/**
 * Create's {@link LangBuilder}, restoring the goggle-tooltip line helpers.
 *
 * <p>PORT(26.1): Catnip's 26.1 {@code LangBuilder} dropped {@code forGoggles}, because it referenced the client
 * font from a common class. Create's goggle overlay is its only user, so the helper lives here instead, with the
 * 1.21.1 Catnip implementation unchanged. Every fluent method is overridden covariantly so that
 * {@code CreateLang.translate(...).style(...).forGoggles(tooltip)} chains keep compiling as they did upstream.
 * {@code forGoggles} must only be called on the client (it reads the font), exactly as before.
 */
public class CreateLangBuilder extends LangBuilder {

	/** Space width in vanilla's default font. */
	public static final float DEFAULT_SPACE_WIDTH = 4.0F;

	private final String namespace;

	public CreateLangBuilder(String namespace) {
		super(namespace);
		this.namespace = namespace;
	}

	public void forGoggles(List<? super MutableComponent> tooltip) {
		forGoggles(tooltip, 0);
	}

	public void forGoggles(List<? super MutableComponent> tooltip, int indents) {
		tooltip.add(new LangBuilder(namespace)
			.text(Strings.repeat(" ", getIndents(Minecraft.getInstance().font, 4 + indents)))
			.add(this)
			.component());
	}

	static int getIndents(Font font, int defaultIndents) {
		int spaceWidth = font.width(" ");
		if (DEFAULT_SPACE_WIDTH == spaceWidth)
			return defaultIndents;
		return Mth.ceil(DEFAULT_SPACE_WIDTH * defaultIndents / spaceWidth);
	}

	// ---- covariant fluent overrides ---------------------------------------------------------------------

	@Override
	public CreateLangBuilder space() {
		super.space();
		return this;
	}

	@Override
	public CreateLangBuilder newLine() {
		super.newLine();
		return this;
	}

	@Override
	public CreateLangBuilder translate(String langKey, Object... args) {
		super.translate(langKey, args);
		return this;
	}

	@Override
	public CreateLangBuilder text(String literalText) {
		super.text(literalText);
		return this;
	}

	@Override
	public CreateLangBuilder text(ChatFormatting format, String literalText) {
		super.text(format, literalText);
		return this;
	}

	@Override
	public CreateLangBuilder text(int color, String literalText) {
		super.text(color, literalText);
		return this;
	}

	@Override
	public CreateLangBuilder add(LangBuilder otherBuilder) {
		super.add(otherBuilder);
		return this;
	}

	@Override
	public CreateLangBuilder add(MutableComponent customComponent) {
		super.add(customComponent);
		return this;
	}

	@Override
	public CreateLangBuilder add(Component component) {
		super.add(component);
		return this;
	}

	@Override
	public CreateLangBuilder style(ChatFormatting format) {
		super.style(format);
		return this;
	}

	@Override
	public CreateLangBuilder color(int color) {
		super.color(color);
		return this;
	}

	@Override
	public CreateLangBuilder color(Color color) {
		super.color(color);
		return this;
	}
}
