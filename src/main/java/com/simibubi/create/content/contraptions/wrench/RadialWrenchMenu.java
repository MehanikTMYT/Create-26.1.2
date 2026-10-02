package com.simibubi.create.content.contraptions.wrench;

import com.simibubi.create.foundation.gui.LegacyTextColor;
import com.simibubi.create.foundation.gui.render.RadialPointerRenderState;
import org.joml.Matrix3x2f;
import net.createmod.catnip.api.client.gui.texture.CatnipGuiTextures;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllKeys;
import com.simibubi.create.Create;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.HorizontalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.transmission.sequencer.SequencedGearshiftBlock;
import com.simibubi.create.content.redstone.DirectedDirectionalBlock;
import com.simibubi.create.foundation.gui.AllIcons;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import com.simibubi.create.foundation.gui.AbstractSimiWindowScreen;
import net.createmod.catnip.api.client.gui.UIRenderHelper;
import net.createmod.catnip.api.client.gui.element.GuiGameElement;
import net.createmod.catnip.api.client.gui.element.RenderElement;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.platform.CatnipServices;
import net.createmod.catnip.api.registry.RegisteredObjectsHelper;
import net.createmod.catnip.api.theme.Color;
import net.createmod.ponder.impl.client.gui.element.PonderGuiTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.joml.Matrix3x2fStack;
import com.simibubi.create.foundation.networking.CreateNetwork;

public class RadialWrenchMenu extends AbstractSimiWindowScreen {

	public static final Map<Property<?>, String> VALID_PROPERTIES = new HashMap<>();

	static {
		registerRotationProperty(RotatedPillarKineticBlock.AXIS, "Axis");
		registerRotationProperty(DirectionalKineticBlock.FACING, "Facing");
		registerRotationProperty(HorizontalAxisKineticBlock.HORIZONTAL_AXIS, "Axis");
		registerRotationProperty(HorizontalKineticBlock.HORIZONTAL_FACING, "Facing");
		registerRotationProperty(HopperBlock.FACING, "Facing");
		registerRotationProperty(DirectedDirectionalBlock.TARGET, "Target");

		registerRotationProperty(SequencedGearshiftBlock.VERTICAL, "Vertical");
	}

	public static final Set<Identifier> BLOCK_BLACKLIST = new HashSet<>();

	static {
		registerBlacklistedBlock(AllBlocks.LARGE_WATER_WHEEL.getId());
		registerBlacklistedBlock(AllBlocks.WATER_WHEEL_STRUCTURAL.getId());
	}

	public static void registerRotationProperty(Property<?> property, String label) {
		if (VALID_PROPERTIES.containsKey(property))
			return;

		VALID_PROPERTIES.put(property, label);
	}

	public static void registerBlacklistedBlock(Identifier location) {
		if (BLOCK_BLACKLIST.contains(location))
			return;

		BLOCK_BLACKLIST.add(location);
	}

	private final BlockState state;
	private final BlockPos pos;
	@Nullable
	private final BlockEntity blockEntity;
	private final Level level;
	private final NonVisualizationLevel nonVisualizationLevel;
	private final List<Map.Entry<Property<?>, String>> propertiesForState;
	private final int innerRadius = 50;
	private final int outerRadius = 110;

	private int selectedPropertyIndex = 0;
	private List<BlockState> allStates = List.of();
	private String propertyLabel = "";
	private int ticksOpen;
	private int selectedStateIndex = 0;

	private final RenderElement iconScroll = RenderElement.of(CatnipGuiTextures.ICON_SCROLL);
	private final RenderElement iconUp = RenderElement.of(AllIcons.I_PRIORITY_HIGH);
	private final RenderElement iconDown = RenderElement.of(AllIcons.I_PRIORITY_LOW);

	public static Optional<RadialWrenchMenu> tryCreateFor(BlockState state, BlockPos pos, Level level) {
		if (BLOCK_BLACKLIST.contains(RegisteredObjectsHelper.getKeyOrThrow(state.getBlock())))
			return Optional.empty();

		var propertiesForState = VALID_PROPERTIES.entrySet().stream().filter(entry -> state.hasProperty(entry.getKey())).toList();

		if (propertiesForState.isEmpty())
			return Optional.empty();

		return Optional.of(new RadialWrenchMenu(state, pos, level, propertiesForState));
	}

	private RadialWrenchMenu(BlockState state, BlockPos pos, Level level, List<Map.Entry<Property<?>, String>> properties) {
		this.state = state;
		this.pos = pos;
		this.level = level;
		this.nonVisualizationLevel = new NonVisualizationLevel(level);
		this.blockEntity = level.getBlockEntity(pos);
		this.propertiesForState = properties;

		initForSelectedProperty();
	}

	private void initForSelectedProperty() {
		Map.Entry<Property<?>, String> entry = propertiesForState.get(selectedPropertyIndex);

		allStates = new ArrayList<>();
		//allStates.add(state);
		cycleAllPropertyValues(state, entry.getKey(), allStates);

		propertyLabel = entry.getValue();
	}

	private void cycleAllPropertyValues(BlockState state, Property<?> property, List<BlockState> states) {
		Optional<? extends Comparable<?>> first = property.getPossibleValues().stream().findFirst();
		if (first.isEmpty())
			return;

		int offset = 0;
		int safety = 100;
		while (safety-- > 0) {
			if (state.getValue(property).equals(first.get())) {
				offset = 99 - safety;
				break;
			}

			state = state.cycle(property);
		}

		safety = 100;
		while (safety-- > 0) {
			if (states.contains(state))
				break;

			states.add(state);

			state = state.cycle(property);
		}

		offset = Mth.clamp(offset, 0, states.size() - 1);
		selectedStateIndex = (offset == 0) ? 0 : (states.size() - offset);
	}

	@Override
	public void tick() {
		ticksOpen++;
		if (!level.getBlockState(pos).is(state.getBlock()))
			Minecraft.getInstance().setScreen(null);
		super.tick();
	}

	@Override
	protected void renderWindow(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		int x = this.width / 2;
		int y = this.height / 2;

		Matrix3x2fStack ms = graphics.pose();

		ms.pushMatrix();
		ms.translate(x, y);



		int mouseOffsetX = mouseX - this.width / 2;
		int mouseOffsetY = mouseY - this.height / 2;

		if (Mth.length(mouseOffsetX, mouseOffsetY) > innerRadius - 5) {
			double theta = Mth.atan2(mouseOffsetX, mouseOffsetY);

			float sectorSize = 360f / allStates.size();

			selectedStateIndex = (int) Math.floor(
				((-AngleHelper.deg(Mth.atan2(mouseOffsetX, mouseOffsetY)) + 180 + sectorSize / 2) % 360)
					/ sectorSize
			);

			renderDirectionIndicator(graphics, theta);
		}

		renderRadialSectors(graphics);

		UIRenderHelper.streak(graphics, 0, 0, 0, 32, 65, Color.BLACK.setAlpha(0.8f));
		UIRenderHelper.streak(graphics, 180, 0, 0, 32, 65, Color.BLACK.setAlpha(0.8f));

		if (selectedPropertyIndex > 0) {
			iconScroll.at(-14, -46).submit(graphics);
			iconUp.at(-1, -46).submit(graphics);
			graphics.centeredText(font, propertiesForState.get(selectedPropertyIndex - 1).getValue(), 0, -30, LegacyTextColor.adjust(UIRenderHelper.COLOR_TEXT.getFirst().getRGB()));
		}

		if (selectedPropertyIndex < propertiesForState.size() - 1) {
			iconScroll.at(-14, 30).submit(graphics);
			iconDown.at(-1, 30).submit(graphics);
			graphics.centeredText(font, propertiesForState.get(selectedPropertyIndex + 1).getValue(), 0, 22, LegacyTextColor.adjust(UIRenderHelper.COLOR_TEXT.getFirst().getRGB()));
		}

		graphics.centeredText(font, "Currently", 0, -13, LegacyTextColor.adjust(UIRenderHelper.COLOR_TEXT.getFirst().getRGB()));
		graphics.centeredText(font, "Changing:", 0, -3, LegacyTextColor.adjust(UIRenderHelper.COLOR_TEXT.getFirst().getRGB()));
		graphics.centeredText(font, propertyLabel, 0, 7, LegacyTextColor.adjust(UIRenderHelper.COLOR_TEXT.getFirst().getRGB()));

		ms.popMatrix();

	}

	private void renderRadialSectors(GuiGraphicsExtractor graphics) {
		int sectors = allStates.size();
		if (sectors < 2)
			return;

		Matrix3x2fStack poseStack = graphics.pose();
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null)
			return;

		float sectorAngle = 360f / sectors;
		int sectorWidth = outerRadius - innerRadius;

		poseStack.pushMatrix();

		for (int i = 0; i < sectors; i++) {
			Color innerColor = Color.WHITE.setAlpha(0.05f);
			Color outerColor = Color.WHITE.setAlpha(0.3f);
			BlockState blockState = allStates.get(i);
			Property<?> property = propertiesForState.get(selectedPropertyIndex).getKey();

			poseStack.pushMatrix();

			if (i == selectedStateIndex) {
				innerColor.mixWith(new Color(0.8f, 0.8f, 0.2f, 0.2f), 0.5f);
				outerColor.mixWith(new Color(0.8f, 0.8f, 0.2f, 0.6f), 0.5f);

				UIRenderHelper.drawRadialSector(graphics, outerRadius + 2, outerRadius + 3, -(sectorAngle / 2 + 90), sectorAngle, outerColor, outerColor);
			}

			UIRenderHelper.drawRadialSector(graphics, innerRadius, outerRadius, -(sectorAngle / 2 + 90), sectorAngle, innerColor, outerColor);
			Color c = innerColor.copy().setAlpha(0.5f);
			UIRenderHelper.drawRadialSector(graphics, innerRadius - 3, innerRadius - 2, -(sectorAngle / 2 + 90), sectorAngle, c, c);

			poseStack.translate(0, -(sectorWidth / 2f + innerRadius));
			poseStack.rotate(-i * sectorAngle * Mth.DEG_TO_RAD);

			poseStack.translate(0, 0);

			try {
				withLevel(blockEntity, nonVisualizationLevel,
					() -> GuiGameElement.of(blockState, blockEntity)
						.rotateBlock(player.getXRot(), player.getYRot() + 180, 0f)
						.scale(24)
						.at(-12, 12)
						.submit(graphics)
				);
			} catch (Exception e) {
				Create.LOGGER.warn("Failed to render blockstate in RadialWrenchMenu", e);
				allStates.remove(i);
				selectedStateIndex = 0;
				return;
			}

			poseStack.translate(0, 0);

			if (i == selectedStateIndex) {
				graphics.centeredText(font, blockState.getValue(property).toString(), 0, 15, LegacyTextColor.adjust(UIRenderHelper.COLOR_TEXT.getFirst().getRGB()));
			}

			poseStack.popMatrix();

			poseStack.pushMatrix();

			poseStack.rotate(sectorAngle / 2 * Mth.DEG_TO_RAD);

			poseStack.translate(0, -innerRadius - 20);

			UIRenderHelper.angledGradient(graphics, -90, 0, 0, 0.5f, sectorWidth - 10, Color.WHITE.setAlpha(0.5f), Color.WHITE.setAlpha(0.15f));
			UIRenderHelper.angledGradient(graphics, 90, 0, 0, 0.5f, 25, Color.WHITE.setAlpha(0.5f), Color.WHITE.setAlpha(0.15f));
			poseStack.popMatrix();

			poseStack.rotate(sectorAngle * Mth.DEG_TO_RAD);
		}

		poseStack.popMatrix();

	}

	private void renderDirectionIndicator(GuiGraphicsExtractor graphics, double theta) {
		Matrix3x2fStack poseStack = graphics.pose();

		float r = 0.8f;
		float g = 0.8f;
		float b = 0.8f;

		poseStack.pushMatrix();
		// The old chain ended in translateZ(15); the GUI transform is 2D now and layering is by
		// stratum, so the depth offset has no counterpart and is dropped. Nothing was drawn
		// between this and the pointer that it needed to sort against.
		poseStack.rotate((float) -theta);
		poseStack.translate(0, innerRadius + 3);

		graphics.submitGuiElementRenderState(
			new RadialPointerRenderState(new Matrix3x2f(poseStack), r, g, b, 0.75f, 0.4f));

		poseStack.popMatrix();
	}

	private void submitChange() {
		BlockState selectedState = allStates.get(selectedStateIndex);
		if (selectedState != state) {
			CreateNetwork.sendToServer(new RadialWrenchMenuSubmitPacket(pos, selectedState));
		}

		onClose();
	}

	private void withLevel(@Nullable BlockEntity blockEntity, Level newLevel, Runnable action) {
		boolean hasBlockEntity = blockEntity != null;

		Level originalLevel = null;
		if (hasBlockEntity) {
			originalLevel = blockEntity.getLevel();
			blockEntity.setLevel(newLevel);
		}

		try {
			action.run();
		} finally {
			if (hasBlockEntity) {
				//noinspection DataFlowIssue
				blockEntity.setLevel(originalLevel);
			}
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
		Color color = BACKGROUND_COLOR
			.scaleAlpha(Math.min(1, (ticksOpen + AnimationTickHolder.getPartialTicks()) / 20f));

		guiGraphics.fillGradient(0, 0, this.width, this.height, color.getRGB(), color.getRGB());
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		InputConstants.Key mouseKey = InputConstants.getKey(event);
		if (AllKeys.ROTATE_MENU.getKeybind().isActiveAndMatches(mouseKey)) {
			submitChange();
			return true;
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			submitChange();
			return true;
		} else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			onClose();
			return true;
		}

		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (propertiesForState.size() < 2)
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);

		int indexDelta = (int) Math.round(Math.signum(-scrollY));

		int newIndex = selectedPropertyIndex + indexDelta;
		if (newIndex < 0)
			return false;

		if (newIndex >= propertiesForState.size())
			return false;

		selectedPropertyIndex = newIndex;
		initForSelectedProperty();

		return true;
	}

	@Override
	public void removed() {
		RadialWrenchHandler.COOLDOWN = 2;

		super.removed();
	}
}
