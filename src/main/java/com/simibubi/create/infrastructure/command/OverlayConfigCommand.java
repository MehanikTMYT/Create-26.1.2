package com.simibubi.create.infrastructure.command;

import com.simibubi.create.foundation.gui.CreateScreens;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.simibubi.create.content.equipment.goggles.GoggleConfigScreen;
import com.simibubi.create.infrastructure.config.AllConfigs;

import net.createmod.catnip.api.client.gui.ScreenOpener;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public class OverlayConfigCommand {
	public static ArgumentBuilder<CommandSourceStack, ?> register() {
		return Commands.literal("overlay")
			.requires(Commands.hasPermission(Commands.LEVEL_ALL))
			.then(Commands.literal("reset")
				.executes(ctx -> {
					AllConfigs.client().overlayOffsetX.set(0);
					AllConfigs.client().overlayOffsetY.set(0);

					ctx.getSource().sendSuccess(() -> Component.literal("Create Goggle Overlay has been reset to default position"), true);
					return Command.SINGLE_SUCCESS;
				})
			)
			.executes(ctx -> {
				CreateScreens.open(() -> new GoggleConfigScreen());
				return Command.SINGLE_SUCCESS;
			});

	}
}
