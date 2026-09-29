package com.simibubi.create.foundation.item;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.network.chat.Component;

/**
 * PORT(26.1): {@code Item#appendHoverText} now receives a {@code Consumer<Component>} instead of the tooltip list.
 * Create's tooltip code builds lines through list-based helpers ({@code LangBuilder#addTo}, shared
 * {@code appendXTooltip(stack, list)} methods), so overrides wrap the consumer in this list view: every line added
 * is forwarded immediately, in order, and remains readable for code that inspects what it already added.
 * Removal and replacement are not supported - the platform has no way to take a line back.
 */
public final class TooltipLines {

	private TooltipLines() {
	}

	public static List<Component> forwarding(Consumer<Component> sink) {
		return new AbstractList<>() {
			private final List<Component> added = new ArrayList<>();

			@Override
			public Component get(int index) {
				return added.get(index);
			}

			@Override
			public int size() {
				return added.size();
			}

			@Override
			public void add(int index, Component line) {
				if (index != added.size())
					throw new UnsupportedOperationException("Tooltip lines can only be appended");
				added.add(line);
				sink.accept(line);
			}
		};
	}
}
